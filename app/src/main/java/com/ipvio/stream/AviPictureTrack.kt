package com.ipvio.stream

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.NalUnitUtil
import androidx.media3.container.ParsableNalUnitBitArray
import androidx.media3.extractor.TrackOutput

/**
 * T-660: the picture of an AVI on its way to the player. The data go through untouched and are not copied; only the start of each picture is looked at,
 * and its time waits until the next picture shows the order ([PictureOrder]). A picture that cannot be judged keeps its time.
 * [rename] = the format as the player gets to see it (T-662). [marksKeys] = the caller does not know which pictures are whole ones (T-661).
 */
@OptIn(UnstableApi::class)
class AviPictureTrack(
    private val out: TrackOutput,
    private val kind: AviSoundLogic.Picture,
    private val rename: (Format) -> Format = { it }
) : TrackOutput {
    var marksKeys = false
    private val head = ByteArray(HEAD)
    private var headSize = 0
    private var written = 0L
    /** Where the piece that is being read begins. */
    private var begin = 0L
    /** Latest time of a picture so far. */
    var lastUs = 0L
        private set
    private val order = PictureOrder { p, timeUs ->
        lastUs = maxOf(lastUs, timeUs)
        out.sampleMetadata(timeUs, p.flags, p.size, (written - p.start - p.size).toInt(), null)
    }

    // MPEG-4: the marks of all pictures in this piece, only looked for in packed files
    private var packed = false
    private var run = -1
    private val marks = ArrayList<Pair<Int, Int>>()

    // H.264
    private var sps: NalUnitUtil.SpsData? = null
    private var numbers: H264Order? = null

    /** After a jump: what still waits belongs to the place before. */
    fun jumped() { order.reset(); numbers?.jumped(); next() }

    /** The film is over: nothing more will show the order. */
    fun finish() = order.flush()

    override fun format(format: Format) = out.format(rename(format))
    override fun durationUs(durationUs: Long) = out.durationUs(durationUs)

    override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int =
        out.sampleData(DataReader { b, offset, n -> input.read(b, offset, n).also { if (it > 0) watch(b, offset, it) } }, length, allowEndOfInput, sampleDataPart)

    override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
        watch(data.data, data.position, length)
        out.sampleData(data, length, sampleDataPart)
    }

    private fun watch(b: ByteArray, offset: Int, n: Int) {
        val k = minOf(n, HEAD - headSize)
        if (k > 0) { System.arraycopy(b, offset, head, headSize, k); headSize += k }
        if (packed) for (i in 0 until n) {
            if (run == MARK) marks += (written + i - begin - 4).toInt() to Mpeg4Logic.kind(b[offset + i])
            run = (run shl 8) or (b[offset + i].toInt() and 255)
        }
        written += n
    }

    override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
        val whole = offset == 0 && cryptoData == null && written - size == begin
        if (!whole) {
            order.flush()
            out.sampleMetadata(timeUs, flags, size, offset, cryptoData)
        } else when (kind) {
            AviSoundLogic.Picture.MPEG4 -> mpeg4(timeUs, flags, size)
            AviSoundLogic.Picture.H264 -> h264(timeUs, flags, size)
            AviSoundLogic.Picture.MS -> order.asItIs(timeUs, picture(flags, size, headSize > 0 && Mpeg4Logic.kind(head[0]) == 0))
            AviSoundLogic.Picture.WMV -> order.asItIs(timeUs, picture(flags, size, false))
            AviSoundLogic.Picture.WHOLE -> order.asItIs(timeUs, picture(flags, size, true))
        }
        next()
    }

    private fun next() { begin = written; headSize = 0; run = -1; marks.clear() }

    private fun picture(flags: Int, size: Int, key: Boolean, rank: Int? = null, from: Int = 0) =
        PictureOrder.Picture(begin + from, size, if (marksKeys && key) flags or C.BUFFER_FLAG_KEY_FRAME else flags, rank)

    private fun mpeg4(timeUs: Long, flags: Int, size: Int) {
        if (!packed && Mpeg4Logic.packed(head, headSize)) packed = true
        val at = Mpeg4Logic.find(head, headSize, Mpeg4Logic.PICTURE)
        if (at < 0) { order.asItIs(timeUs, picture(flags, size, false)); return }
        val first = Mpeg4Logic.kind(head[at + 4])
        // The empty piece that belongs to a pair before it: only its time is used
        if (packed && size <= Mpeg4Logic.EMPTY && first != B && order.owed) { order.piece(timeUs, emptyList()); return }
        val more = marks.filter { it.first > at }
        val ends = more.map { it.first } + size
        val all = ArrayList<PictureOrder.Picture>()
        all += picture(flags, ends[0], first == 0, if (first == B) 0 else null)
        more.forEachIndexed { i, (from, k) ->
            all += picture(flags and C.BUFFER_FLAG_KEY_FRAME.inv(), ends[i + 1] - from, k == 0, if (k == B) 0 else null, from)
        }
        order.piece(timeUs, all)
    }

    private fun h264(timeUs: Long, flags: Int, size: Int) {
        var i = 0
        while (i + 4 < headSize) {
            if (head[i] != 0.toByte() || head[i + 1] != 0.toByte() || head[i + 2] != 1.toByte()) { i++; continue }
            val nal = i + 3
            when (head[nal].toInt() and 31) {
                7 -> {
                    var end = nal
                    while (end + 2 < headSize && !(head[end] == 0.toByte() && head[end + 1] == 0.toByte() && head[end + 2] in 0..1)) end++
                    val s = runCatching { NalUnitUtil.parseSpsNalUnit(head, nal, end) }.getOrNull()
                    if (s != null && (numbers == null || s.picOrderCntLsbLength != sps?.picOrderCntLsbLength)) numbers = H264Order(1 shl s.picOrderCntLsbLength)
                    sps = s
                }
                1, 5 -> {
                    val anew = head[nal].toInt() and 31 == 5
                    val s = sps
                    val rank = when (s?.picOrderCountType) {
                        2 -> null   // stored as shown
                        0 -> {
                            val number = runCatching { number(nal, s, anew) }.getOrNull() ?: break
                            numbers!!.rank(number, anew)
                        }
                        else -> break
                    }
                    order.piece(timeUs, listOf(picture(flags, size, anew, rank)))
                    return
                }
            }
            i = nal
        }
        order.asItIs(timeUs, picture(flags, size, false))
    }

    /** The number of the picture in the header of its first slice. */
    private fun number(nal: Int, s: NalUnitUtil.SpsData, anew: Boolean): Int {
        val d = ParsableNalUnitBitArray(head, nal + 1, headSize)
        repeat(3) { d.readUnsignedExpGolombCodedInt() }   // first block, kind, picture settings
        if (s.separateColorPlaneFlag) d.skipBits(2)
        d.skipBits(s.frameNumLength)
        if (!s.frameMbsOnlyFlag && d.readBit()) d.skipBit()   // half picture: which half
        if (anew) d.readUnsignedExpGolombCodedInt()
        return d.readBits(s.picOrderCntLsbLength)
    }

    private companion object {
        /** So much of a picture is looked at: headers and the encoder's text stand before the first picture mark. */
        const val HEAD = 4096
        const val MARK = 0x1B6
        const val B = 2
    }
}
