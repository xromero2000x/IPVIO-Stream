package com.ipvio.stream

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableBitArray
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Ac3Util
import androidx.media3.extractor.DtsUtil
import androidx.media3.extractor.MpegAudioUtil
import androidx.media3.extractor.TrackOutput
import java.io.EOFException

/**
 * T-656: the sound of an AVI on its way to the player. Older programs cut it by bytes, in the middle of a frame; a decoder that gets such pieces
 * stays silent or crackles, and without an index Media3 gives them wrong times. Here every sample is one whole frame, and after the first time of a
 * stretch the frames themselves give the time. When no frame shows up, everything goes through as it comes ([giveUp]), because the
 * player starts only when it knows the format.
 */
@OptIn(UnstableApi::class)
class AviSoundTrack(private val out: TrackOutput, private val kind: AviSoundLogic.Sound) : TrackOutput {
    private enum class Mode { SEARCH, FRAMES, RAW }
    private class Piece(val timeUs: Long, val flags: Int, val data: ByteArray)

    private var mode = Mode.SEARCH
    private var header: Format? = null
    private var chunk = ByteArray(8192)
    private var size = 0
    /** The pieces since the start, until it is clear how they go on. */
    private val waiting = ArrayList<Piece>()
    private var waitingBytes = 0
    private val frames = SoundFrames(HEAD) { b, at -> frameSize(b, at) }
    private var startUs = C.TIME_UNSET
    private var samples = 0L
    private var rate = 1

    /** After a jump: the next piece brings the time. */
    fun jumped() { frames.reset(); size = 0; startUs = C.TIME_UNSET; samples = 0L }

    /** No frame so far: the pieces go on as they are. */
    fun giveUp() {
        val f = header ?: return
        if (mode != Mode.SEARCH) return
        mode = Mode.RAW
        out.format(f)
        waiting.forEach { raw(it) }
        waiting.clear()
    }

    override fun format(format: Format) { header = format; if (mode == Mode.RAW) out.format(format) }

    override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int {
        room(length)
        val k = input.read(chunk, size, length)
        if (k == C.RESULT_END_OF_INPUT) { if (allowEndOfInput) return k; throw EOFException() }
        size += k
        return k
    }

    override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) { room(length); data.readBytes(chunk, size, length); size += length }

    override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
        val n = this.size
        this.size = 0
        if (mode == Mode.RAW) { raw(Piece(timeUs, flags, chunk.copyOf(n))); return }
        if (startUs == C.TIME_UNSET) { startUs = timeUs; samples = 0L }
        if (mode == Mode.SEARCH) { waiting += Piece(timeUs, flags, chunk.copyOf(n)); waitingBytes += n }
        frames.add(chunk, n) { b, at, len -> frame(b, at, len) }
        if (mode == Mode.SEARCH && waitingBytes > SEARCH_BYTES) giveUp()
    }

    private fun room(more: Int) { if (size + more > chunk.size) chunk = chunk.copyOf(maxOf(chunk.size * 2, size + more)) }

    private fun raw(p: Piece) {
        out.sampleData(ParsableByteArray(p.data), p.data.size)
        out.sampleMetadata(p.timeUs, p.flags, p.data.size, 0, null)
    }

    private fun frame(b: ByteArray, at: Int, len: Int) {
        val data = b.copyOfRange(at, at + len)
        val count: Int
        if (kind == AviSoundLogic.Sound.AC3) {
            count = Ac3Util.parseAc3SyncframeAudioSampleCount(java.nio.ByteBuffer.wrap(data))
            if (mode == Mode.SEARCH) Ac3Util.parseAc3SyncframeInfo(ParsableBitArray(data)).let { found(it.mimeType ?: MimeTypes.AUDIO_AC3, it.channelCount, it.sampleRate) }
        } else if (kind == AviSoundLogic.Sound.DTS) {
            count = DtsUtil.parseDtsAudioSampleCount(data)
            if (mode == Mode.SEARCH) DtsUtil.parseDtsFormat(data, null, null, 0, MimeTypes.VIDEO_AVI, null).let { found(MimeTypes.AUDIO_DTS, it.channelCount, it.sampleRate) }
        } else {
            val h = MpegAudioUtil.Header()
            h.setForHeaderData(int(data, 0))
            count = h.samplesPerFrame
            if (mode == Mode.SEARCH) found(h.mimeType ?: MimeTypes.AUDIO_MPEG, h.channels, h.sampleRate)
        }
        out.sampleData(ParsableByteArray(data), len)
        out.sampleMetadata(startUs + samples * C.MICROS_PER_SECOND / rate, C.BUFFER_FLAG_KEY_FRAME, len, 0, null)
        samples += count
    }

    private fun found(mime: String, channels: Int, sampleRate: Int) {
        mode = Mode.FRAMES
        waiting.clear()
        rate = sampleRate
        out.format((header?.buildUpon() ?: Format.Builder()).setSampleMimeType(mime).setChannelCount(channels).setSampleRate(sampleRate).setMaxInputSize(MAX_FRAME).build())
    }

    private fun int(b: ByteArray, i: Int): Int =
        ((b[i].toInt() and 255) shl 24) or ((b[i + 1].toInt() and 255) shl 16) or ((b[i + 2].toInt() and 255) shl 8) or (b[i + 3].toInt() and 255)

    private fun frameSize(b: ByteArray, at: Int): Int = when (kind) {
        AviSoundLogic.Sound.MPEG -> MpegAudioUtil.getFrameSize(int(b, at))
        AviSoundLogic.Sound.AC3 -> if (b[at] == 0x0B.toByte() && b[at + 1] == 0x77.toByte()) Ac3Util.parseAc3SyncframeSize(b.copyOfRange(at, at + HEAD)) else -1
        AviSoundLogic.Sound.DTS -> if (int(b, at) == DTS_MARK) DtsUtil.getDtsFrameSize(b.copyOfRange(at, at + HEAD)) else -1
    }

    private companion object {
        const val HEAD = 8
        /** A DTS frame can have up to 16 KB. */
        const val MAX_FRAME = 16 * 1024
        const val DTS_MARK = 0x7FFE8001
        const val SEARCH_BYTES = 128 * 1024
    }
}
