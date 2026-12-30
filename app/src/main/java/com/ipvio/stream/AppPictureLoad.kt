package com.ipvio.stream

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.CodecSpecificDataUtil
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import java.util.concurrent.atomic.AtomicReference

/**
 * T-696, T-697: one per player, what the renderer of the app ([AppPictureRenderer]) and the player page tell each other: the page hands a stream over whose
 * decoder failed, the renderer says that a picture is too heavy.
 */
class AppPictureLoad {
    /** The decoder inside the app shows the picture right now. */
    @Volatile var running = false
    /** The stream the decoder of the device failed on. Written on the main thread, read on the playback thread. */
    @Volatile private var url: String? = null
    private val step = AtomicReference<AppPictureLogic.Step?>()

    /** T-700: shared by all players, so that the next title starts where the last one ended up. */
    val steps: AppPictureLogic.StepMemory get() = STEPS

    val taken: Boolean get() = url != null
    fun takeOver(forUrl: String) { url = forUrl }
    fun opens(newUrl: String?) { if (url != newUrl) url = null }

    fun began() { running = true; step.set(null) }
    fun ended() { running = false; step.set(null) }
    fun tell(s: AppPictureLogic.Step) = step.set(s)
    /** What was told since the last question, or null. */
    fun news(): AppPictureLogic.Step? = step.getAndSet(null)

    private companion object { val STEPS = AppPictureLogic.StepMemory() }
}

/** T-692, T-694: questions to the decoders of the device. Not on every frame: each one walks through the list of decoders. */
@OptIn(UnstableApi::class)
object DeviceDecoders {
    private fun depth(f: Format) = f.colorInfo?.lumaBitdepth ?: 0

    /** Whether the app decodes [f] itself; [taken] as in [AppPictureLogic.answer]. */
    fun appAnswer(ctx: Context, f: Format, device: MediaCodecSelector, taken: Boolean): AppPictureLogic.Answer {
        val a = AppPictureLogic.answer(f.sampleMimeType, f.codecs, depth(f), f.width, f.height, f.rotationDegrees != 0, f.cryptoType != C.CRYPTO_TYPE_NONE, taken) { can(ctx, f, device) }
        return if (a != AppPictureLogic.Answer.NO && AppCodec.available) a else AppPictureLogic.Answer.NO
    }

    private fun can(ctx: Context, f: Format, device: MediaCodecSelector): Boolean = runCatching {
        val all = MediaCodecUtil.getDecoderInfosSoftMatch(device, f, false, false)
        if (!NoPictureLogic.tenBit(f.codecs, depth(f))) return@runCatching all.isNotEmpty()
        // The level is not asked: many files state a higher one than they need
        val wanted = CodecSpecificDataUtil.getCodecProfileAndLevel(f)?.first
        all.any { d -> if (wanted == null) d.isFormatSupported(ctx, f) else AppPictureLogic.deepProfile(f.sampleMimeType, wanted, d.profileLevels.map { it.profile }) }
    }.getOrDefault(false)

    /** T-694: no decoder in hardware names a picture of this size (and speed, above 30 pictures a second). False also when nothing is known. */
    fun refuses(f: Format, device: MediaCodecSelector): Boolean = runCatching {
        val all = device.getDecoderInfos(f.sampleMimeType ?: return false, false, false)
        val rate = if (f.frameRate > 31f) f.frameRate.toDouble() else Format.NO_VALUE.toDouble()
        LargePictureLogic.refused(all.map { LargePictureLogic.Decoder(!it.softwareOnly, it.isVideoSizeAndRateSupportedV21(f.width, f.height, rate)) })
    }.getOrDefault(false)
}
