package com.ipvio.stream

import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.decoder.CryptoConfig
import androidx.media3.decoder.DecoderException
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.decoder.SimpleDecoder
import androidx.media3.decoder.SimpleDecoderOutputBuffer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DecoderAudioRenderer
import java.nio.ByteBuffer

/** T-692: WMA, the sound that belongs to WMV. Neither the devices nor the other decoder in the app ([SoftAudio]) know it. */
@OptIn(UnstableApi::class)
class AppSoundRenderer(handler: Handler?, listener: AudioRendererEventListener?, sink: AudioSink) : DecoderAudioRenderer<AppSoundDecoder>(handler, listener, sink) {
    override fun getName(): String = "AppSoundRenderer"

    override fun supportsFormatInternal(format: Format): Int = when {
        !AppPictureLogic.isSound(format.sampleMimeType) -> C.FORMAT_UNSUPPORTED_TYPE
        !AppCodec.available || !sinkSupportsFormat(Util.getPcmFormat(C.ENCODING_PCM_16BIT, format.channelCount, format.sampleRate)) -> C.FORMAT_UNSUPPORTED_SUBTYPE
        else -> C.FORMAT_HANDLED
    }

    override fun createDecoder(format: Format, cryptoConfig: CryptoConfig?) = AppSoundDecoder(format)
    override fun getOutputFormat(decoder: AppSoundDecoder): Format = Util.getPcmFormat(C.ENCODING_PCM_16BIT, decoder.channels, decoder.rate)
}

/** [AviSoundLogic.Wma] says what stands in the set-up data of the format. */
@OptIn(UnstableApi::class)
class AppSoundDecoder(private val format: Format) :
    SimpleDecoder<DecoderInputBuffer, SimpleDecoderOutputBuffer, DecoderException>(room(16), room(16)) {
    @Volatile var channels = format.channelCount; private set
    @Volatile var rate = format.sampleRate; private set
    private val out = IntArray(2)
    private val native: Long = AppCodec.open(AppPictureLogic.kind(format.sampleMimeType) ?: -1, format.initializationData[0], 1, channels, rate,
        ByteBuffer.wrap(format.initializationData[1]).int, format.averageBitrate)

    init { if (native == 0L) { super.release(); throw DecoderException("The app decoder cannot open the sound") } }

    override fun getName(): String = "app-wma"
    override fun createInputBuffer() = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_DIRECT, AppPictureDecoder.PADDING)
    override fun createOutputBuffer() = SimpleDecoderOutputBuffer(::releaseOutputBuffer)
    override fun createUnexpectedDecodeException(error: Throwable) = DecoderException("The app decoder failed", error)

    override fun decode(inputBuffer: DecoderInputBuffer, outputBuffer: SimpleDecoderOutputBuffer, reset: Boolean): DecoderException? {
        if (reset) AppCodec.flush(native)
        val data = inputBuffer.data ?: return DecoderException("No data")
        val n = AppCodec.sound(native, data, data.limit(), out)
        if (n == AppCodec.FAILED) return DecoderException("No memory for the sound")
        if (n <= 0) { outputBuffer.shouldBeSkipped = true; return null }   // damaged, or the decoder needs more first
        channels = out[0]; rate = out[1]
        val to = outputBuffer.init(inputBuffer.timeUs, n)
        AppCodec.takeSound(native, to)
        to.position(0); to.limit(n)
        return null
    }

    override fun release() { super.release(); AppCodec.close(native) }
}
