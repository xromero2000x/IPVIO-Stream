package com.ipvio.stream

import android.content.Context
import android.os.Handler
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.CryptoConfig
import androidx.media3.decoder.DecoderException
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.decoder.SimpleDecoder
import androidx.media3.decoder.VideoDecoderOutputBuffer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.DecoderVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import java.util.PriorityQueue

/** T-692, T-695, T-696: shows the pictures that [AppPictureLogic] leaves to the decoder inside the app. Stands before the renderer of the device. */
@OptIn(UnstableApi::class)
class AppPictureRenderer(private val ctx: Context, joiningMs: Long, handler: Handler?, listener: VideoRendererEventListener?, private val device: MediaCodecSelector,
    private val load: AppPictureLoad = AppPictureLoad()) :
    DecoderVideoRenderer(joiningMs, handler, listener, 50) {
    private var decoder: AppPictureDecoder? = null
    private var screen: Any? = null
    private var relief = AppPictureLogic.Relief()
    private var kind = ""

    /** Pictures in a row that did not reach the screen, although there is one. */
    private var unseen = 0

    override fun getName(): String = "AppPictureRenderer"

    override fun supportsFormat(format: Format): Int {
        if (AppPictureLogic.kind(format.sampleMimeType) == null || AppPictureLogic.isSound(format.sampleMimeType)) return RendererCapabilities.create(C.FORMAT_UNSUPPORTED_TYPE)
        return when (DeviceDecoders.appAnswer(ctx, format, device, load.taken)) {
            AppPictureLogic.Answer.NO -> RendererCapabilities.create(C.FORMAT_UNSUPPORTED_SUBTYPE)
            AppPictureLogic.Answer.YES -> RendererCapabilities.create(C.FORMAT_HANDLED, RendererCapabilities.ADAPTIVE_NOT_SEAMLESS, RendererCapabilities.TUNNELING_NOT_SUPPORTED)
            AppPictureLogic.Answer.TRY -> RendererCapabilities.create(C.FORMAT_EXCEEDS_CAPABILITIES, RendererCapabilities.ADAPTIVE_NOT_SEAMLESS, RendererCapabilities.TUNNELING_NOT_SUPPORTED)
        }
    }

    override fun createDecoder(format: Format, cryptoConfig: CryptoConfig?): AppPictureDecoder {
        kind = load.steps.kind(format.sampleMimeType, NoPictureLogic.tenBit(format.codecs, format.colorInfo?.lumaBitdepth ?: 0), format.width, format.height, format.frameRate)
        relief = load.steps.relief(kind)
        val (free, low) = Mem.free(ctx)
        return AppPictureDecoder(format, AppPictureLogic.ahead(format.width, format.height, free, low)).also {
            decoder = it; load.began()
            // T-700: this kind was too heavy before: lighter from the first picture, and the page looks for a smaller version at once
            if (relief.step != AppPictureLogic.Step.ALL) { it.relieve(relief.use); load.tell(relief.step) }
        }
    }

    /** The old screen is given back before anything else uses it: only one decoder can hold it. */
    override fun handleMessage(messageType: Int, message: Any?) {
        if (messageType == Renderer.MSG_SET_VIDEO_OUTPUT && message !== screen) { decoder?.leaveScreen(); screen = message }
        super.handleMessage(messageType, message)
    }

    override fun setDecoderOutputMode(outputMode: Int) {}

    override fun renderOutputBufferToSurface(outputBuffer: VideoDecoderOutputBuffer, surface: Surface) {
        val r = try { decoder?.draw(outputBuffer, surface) ?: AppCodec.NOTHING } finally { outputBuffer.release() }
        unseen = if (r == AppCodec.NOTHING) unseen + 1 else 0
        if (r < 0 || unseen > MAX_UNSEEN) { AppCodec.broke(); throw DecoderException("The app decoder cannot draw") }
    }

    override fun onProcessedOutputBuffer(presentationTimeUs: Long) {
        super.onProcessedOutputBuffer(presentationTimeUs)
        val before = relief.step
        if (!relief.look(decoderCounters.renderedOutputBufferCount, decoderCounters.droppedBufferCount)) return
        decoder?.relieve(relief.use)
        load.steps.keep(kind, relief)
        if (relief.step > before) load.tell(relief.step)
    }

    override fun releaseDecoder() { super.releaseDecoder(); if (decoder != null) load.ended(); decoder = null; unseen = 0 }

    private companion object { const val MAX_UNSEEN = 50 }
}

/** Empty places that [SimpleDecoder] fills itself. */
@Suppress("UNCHECKED_CAST")
internal inline fun <reified T> room(n: Int): Array<T> = arrayOfNulls<T>(n) as Array<T>

/** One stream in the native decoder. Decodes on its own thread; [draw] and [leaveScreen] belong to the playback thread. */
@OptIn(UnstableApi::class)
class AppPictureDecoder(private val format: Format, ahead: Int = AppPictureLogic.AHEAD_LITTLE) :
    SimpleDecoder<DecoderInputBuffer, VideoDecoderOutputBuffer, DecoderException>(room(8), room(ahead)) {
    private val mime = format.sampleMimeType
    private val made = ArrayList<VideoDecoderOutputBuffer>()
    private val out = LongArray(6)
    private val times = if (AppPictureLogic.timesByOrder(mime)) PriorityQueue<Long>() else null
    private var bad = 0
    @Volatile private var light = 0
    private var lightNow = 0
    private var calmed = false
    private val native: Long = AppCodec.openBehind(AppPictureLogic.kind(mime) ?: -1, extra(format), AppPictureLogic.threads(mime, Runtime.getRuntime().availableProcessors()),
        maxOf(format.width, 0), maxOf(format.height, 0), 0, 0)

    init {
        if (native == 0L) { super.release(); throw DecoderException("The app decoder cannot open " + NoPictureLogic.format(mime)) }
        setInitialInputBufferSize(if (format.maxInputSize > 0) format.maxInputSize else 128 * 1024)
    }

    override fun getName(): String = "app-" + NoPictureLogic.format(mime)

    override fun createInputBuffer() = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_DIRECT, PADDING)
    // Called by the constructor of the base class, before the fields here exist: the list is filled in [decode]
    override fun createOutputBuffer() = VideoDecoderOutputBuffer(::releaseOutputBuffer)
    override fun createUnexpectedDecodeException(error: Throwable) = DecoderException("The app decoder failed", error)

    /** Less work from now on. No picture is left out where the times go by the order: they would no longer fit. */
    fun relieve(step: AppPictureLogic.Step) {
        light = minOf(step.ordinal, if (times == null) AppPictureLogic.Step.HALF.ordinal else AppPictureLogic.Step.PLAIN.ordinal)
        Diag.note("App decoder: " + NoPictureLogic.format(mime) + " ${format.width}x${format.height}, step " + step.name)
    }

    override fun decode(inputBuffer: DecoderInputBuffer, outputBuffer: VideoDecoderOutputBuffer, reset: Boolean): DecoderException? {
        if (!calmed) { calmed = true; AppCodec.behind() }
        if (reset) { AppCodec.flush(native); times?.clear(); bad = 0 }
        if (light != lightNow) { lightNow = light; AppCodec.light(native, light) }
        val data = inputBuffer.data ?: return DecoderException("No data")
        times?.add(inputBuffer.timeUs)
        val sent = AppCodec.send(native, data, data.limit(), inputBuffer.timeUs)
        if (sent == AppCodec.FAILED) return DecoderException("No memory for the picture")
        if (sent == AppCodec.BAD_DATA) times?.remove(inputBuffer.timeUs)
        val r = AppCodec.receive(native, out)
        if (r == AppCodec.FAILED) return DecoderException("No memory for the picture")
        // A damaged place is passed over; a film that is nothing else is none for this decoder
        bad = if (sent == AppCodec.BAD_DATA || r == AppCodec.BAD_DATA) bad + 1 else 0
        if (bad > MAX_BAD) return DecoderException("Nothing in the film can be decoded")
        if (r != AppCodec.OK) { outputBuffer.shouldBeSkipped = true; return null }
        val timeUs = times?.poll() ?: out[1]
        outputBuffer.init(timeUs, C.VIDEO_OUTPUT_MODE_SURFACE_YUV, null)
        outputBuffer.decoderPrivate = out[0]
        synchronized(made) { if (made.none { it === outputBuffer }) made += outputBuffer }
        outputBuffer.initForPrivateFrame(AppPictureLogic.shownWidth(out[2].toInt(), format.pixelWidthHeightRatio, out[4], out[5]), out[3].toInt())
        outputBuffer.format = format
        outputBuffer.shouldBeSkipped = !isAtLeastOutputStartTimeUs(timeUs)
        return null
    }

    fun draw(b: VideoDecoderOutputBuffer, surface: Surface): Int = if (b.decoderPrivate == 0L) AppCodec.NOTHING else AppCodec.draw(native, b.decoderPrivate, surface)
    fun leaveScreen() = AppCodec.leaveScreen(native)

    private fun free(b: VideoDecoderOutputBuffer) { val p = b.decoderPrivate; b.decoderPrivate = 0L; if (p != 0L) AppCodec.free(p) }

    override fun releaseOutputBuffer(outputBuffer: VideoDecoderOutputBuffer) { free(outputBuffer); super.releaseOutputBuffer(outputBuffer) }

    /** Waits for the decoding thread, then nothing uses the native side any more. The renderer keeps no buffer beyond this. */
    override fun release() {
        super.release()
        synchronized(made) { made.forEach(::free); made.clear() }
        AppCodec.close(native)
    }

    companion object {
        /** AV_INPUT_BUFFER_PADDING_SIZE */
        const val PADDING = 64
        private const val MAX_BAD = 100

        fun extra(f: Format): ByteArray? = f.initializationData.takeIf { it.isNotEmpty() }?.reduce { a, b -> a + b }
    }
}
