package com.ipvio.stream

import android.content.Context
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.VideoRendererEventListener

/**
 * Software audio decoder (FFmpeg): plays audio formats like AC3, E-AC3, DTS or TrueHD even when the device cannot
 * decode them itself – typical with Bluetooth headphones (AirPods), where there is no passthrough output to the receiver.
 * Stays as before if the library is missing or does not match the Media3 version: the test creates the
 * decoder once on trial before it is switched on and catches every error (no crash during playback).
 */
@OptIn(UnstableApi::class)
object SoftAudio {
    private var checked = false
    private var ok = false

    /** T-379d: the result of the FFmpeg check for the report, null while it was not made yet. */
    fun checkedResult(): Boolean? = if (checked) ok else null

    fun available(ctx: Context): Boolean {
        if (checked) return ok
        checked = true
        var reason: String? = null
        ok = try {
            val c = Class.forName("androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer")
                .getConstructor(Handler::class.java, AudioRendererEventListener::class.java, AudioSink::class.java)
            c.newInstance(null, null, DefaultAudioSink.Builder(ctx.applicationContext).build())
            true
        } catch (t: Throwable) {
            reason = AudioCheckLogic.reasonOf(t.javaClass.name, t.message)
            false
        }
        // T-379c: one report line, so the report shows whether the FFmpeg audio build loads with this Media3 version (TECH-DEBT 12).
        // The extra reads (native library, version) only go into the line; they do not change [ok].
        val native = if (ok) runCatching {
            Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary").getMethod("isAvailable").invoke(null) as Boolean
        }.getOrNull() else null
        val version = if (ok && native == true) runCatching {
            Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary").getMethod("getVersion").invoke(null) as? String
        }.getOrNull() else null
        Diag.note(AudioCheckLogic.ffmpegLine(ok, reason, native, version))
        return ok
    }

    private val decodes = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    /** T-655: whether the decoder inside the app can play this format. Only after [available] was asked (every player build does). */
    fun decodes(mime: String): Boolean = ok && decodes.getOrPut(mime) {
        runCatching { Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary").getMethod("supportsFormat", String::class.java).invoke(null, mime) as Boolean }.getOrDefault(false)
    }

    /** T-655: the decoders of the device, without the formats that are left to the app ([SoundRescue]). Video is never touched. */
    internal fun deviceDecoders(base: MediaCodecSelector, rescue: SoundRescue = SoundRescue.app, can: (String) -> Boolean = ::decodes) =
        MediaCodecSelector { mime, secure, tunneling ->
            if (MimeTypes.isAudio(mime) && rescue.blocksDevice(mime, can)) emptyList() else base.getDecoderInfos(mime, secure, tunneling)
        }

    internal fun output(sink: AudioSink, rescue: SoundRescue = SoundRescue.app): AudioSink = NoPassthroughSink(sink, rescue)

    /** [video] = the decoders to choose from; the main player gives its own ([VideoDecoderSwitch], T-677) and its [sound] (T-723). */
    fun factory(ctx: Context, video: MediaCodecSelector = MediaCodecSelector.DEFAULT, sound: LiveSound? = null): DefaultRenderersFactory {
        AudioLevel.init(ctx)
        PlaybackPrefs.init(ctx)
        val mode = PlaybackPrefs.soundMode   // T-379c: Automatic = as before
        SoundRescue.app.always = SoundModeLogic.blockPassthrough(mode)
        return LevelledRenderersFactory(ctx, (video as? VideoDecoderSwitch)?.app ?: AppPictureLoad(), sound)
            .setMediaCodecSelector(deviceDecoders(video))   // T-655
            .setExtensionRendererMode(
                when (SoundModeLogic.extension(mode, available(ctx))) {
                    SoundModeLogic.Ext.OFF -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
                    SoundModeLogic.Ext.ON -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                    SoundModeLogic.Ext.PREFER -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                }
            )
            .setEnableDecoderFallback(true)
    }

    /**
     * Same audio sink as Media3's default (DefaultRenderersFactory.buildAudioSink in 1.11.1), plus sound levelling
     * (T-028). The sink is shared by the platform and the FFmpeg audio renderer, so both decoders are covered.
     */
    private class LevelledRenderersFactory(ctx: Context, private val load: AppPictureLoad, private val sound: LiveSound?) : DefaultRenderersFactory(ctx) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioOutputPlaybackParams: Boolean
        ): AudioSink {
            val sink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                .setAudioProcessorChain(LiveSoundChain(sound))
                .build()
            return output(sink)
        }

        /** T-692: the decoder inside the app stands first; it only names what the device cannot be trusted with ([AppPictureLogic]). */
        override fun buildVideoRenderers(context: Context, extensionRendererMode: Int, mediaCodecSelector: MediaCodecSelector, enableDecoderFallback: Boolean,
            eventHandler: Handler, eventListener: VideoRendererEventListener, allowedVideoJoiningTimeMs: Long, out: ArrayList<Renderer>) {
            out.add(AppPictureRenderer(context, allowedVideoJoiningTimeMs, eventHandler, eventListener, mediaCodecSelector, load))
            super.buildVideoRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, allowedVideoJoiningTimeMs, out)
        }

        override fun buildAudioRenderers(context: Context, extensionRendererMode: Int, mediaCodecSelector: MediaCodecSelector, enableDecoderFallback: Boolean,
            audioSink: AudioSink, eventHandler: Handler, eventListener: AudioRendererEventListener, out: ArrayList<Renderer>) {
            super.buildAudioRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, audioSink, eventHandler, eventListener, out)
            out.add(AppSoundRenderer(eventHandler, eventListener, audioSink))
        }
    }

    /**
     * T-379c, "Always decode in the app", and T-655, a format whose sound failed: the sink says "unsupported" for it. The renderers then do not
     * pick the passthrough path and decode with a decoder (device or FFmpeg) instead; PCM, which the FFmpeg renderer asks for, is answered by the
     * real sink. Both questions are needed: the renderer of the device asks [supportsFormat], which the forwarding class sends past [getFormatSupport].
     */
    private class NoPassthroughSink(sink: AudioSink, private val rescue: SoundRescue) : ForwardingAudioSink(sink) {
        private fun blocked(format: Format) = rescue.blocksOutput(format.sampleMimeType, MimeTypes.AUDIO_RAW == format.sampleMimeType)
        override fun supportsFormat(format: Format): Boolean = !blocked(format) && super.supportsFormat(format)
        override fun getFormatSupport(format: Format): Int = if (blocked(format)) AudioSink.SINK_FORMAT_UNSUPPORTED else super.getFormatSupport(format)
    }
}
