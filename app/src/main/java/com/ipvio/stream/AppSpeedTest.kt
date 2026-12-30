package com.ipvio.stream

import android.content.Context
import android.media.MediaCodecInfo.CodecProfileLevel
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import java.nio.ByteBuffer

/**
 * T-702: how fast the decoder inside the app is on this device, measured with two seconds of a real film in the heaviest format it takes: H.264 with 10 bit in
 * Full HD (assets/speedtest.bin). Decodes only, nothing is shown and nothing is stored. [run] blocks, so not on the main thread.
 */
object AppSpeedTest {
    enum class State { NONE, RUNNING, DONE, FAILED }
    var state by mutableStateOf(State.NONE); private set
    var perSecond by mutableStateOf(0f); private set

    /** On the main thread. False when a test is running already. */
    fun begin(): Boolean { if (state == State.RUNNING) return false; state = State.RUNNING; return true }

    /** After [begin]. [goesOn] false ends it early, without a result. */
    fun run(ctx: Context, goesOn: () -> Boolean) {
        val r = runCatching { measure(ctx, goesOn) }.getOrNull()
        if (r != null && r > 0f) Diag.note("App decoder: speed test " + "%.1f".format(java.util.Locale.US, r) + " pictures a second")
        val end = { if (r != null && r > 0f) perSecond = r; state = if (r == null) State.FAILED else if (r < 0f) State.NONE else State.DONE }
        // The screen reads both: written on its thread only
        if (Looper.myLooper() == Looper.getMainLooper()) end() else Handler(Looper.getMainLooper()).post { end() }
    }

    /** Null = it does not work here, below 0 = ended early. */
    private fun measure(ctx: Context, goesOn: () -> Boolean): Float? {
        if (!AppCodec.available) return null
        val clip = AppSpeedLogic.read(ctx.assets.open("speedtest.bin").use { it.readBytes() }) ?: return null
        val room = ByteBuffer.allocateDirect(clip.pieces.maxOf { it.size } + AppPictureDecoder.PADDING)
        val p = AppCodec.openBehind(clip.kind, clip.extra, AppPictureLogic.threads(AppPictureLogic.H264, Runtime.getRuntime().availableProcessors()), clip.width, clip.height, 0, 0)
        if (p == 0L) return null
        try {
            AppCodec.behind()   // the thread of the test only
            val out = LongArray(6)
            var pictures = 0; var from = 0L; var n = 0L
            while (true) {
                for (piece in clip.pieces) {
                    if (!goesOn()) return -1f
                    room.clear(); room.put(piece); room.flip()
                    if (AppCodec.send(p, room, piece.size, n++) != AppCodec.OK) return null
                    if (AppCodec.receive(p, out) != AppCodec.OK) { if (n > 2 * clip.pieces.size && pictures == 0) return null; continue }
                    AppCodec.free(out[0])
                    pictures++
                    val now = SystemClock.elapsedRealtime()
                    if (pictures == AppSpeedLogic.WARM_UP) from = now
                    if (from > 0L && now - from >= AppSpeedLogic.TEST_MS) return (pictures - AppSpeedLogic.WARM_UP) * 1000f / (now - from)
                }
            }
        } finally { AppCodec.close(p) }
    }
}

/** T-702 (T-691): what this device is made of and which pictures its own decoders name, for Settings > Diagnostics. [fill] asks once and blocks. */
@OptIn(UnstableApi::class)
object DeviceReport {
    @Volatile var chip = "…"; private set
    @Volatile var decoders = "…"; private set
    @Volatile private var filled = false

    @Synchronized fun fill() {
        if (filled) return
        chip = runCatching { chipLine() }.getOrDefault("?")
        decoders = runCatching { FORMATS.joinToString("\n") { (name, mime, profile) -> "$name: " + sizes(mime, profile) } }.getOrDefault("?")
        filled = true
    }

    private fun chipLine(): String {
        val soc = if (Build.VERSION.SDK_INT >= 31) listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL) else listOf(Build.HARDWARE, Build.BOARD)
        val mhz = runCatching { java.io.File("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq").readText().trim().toInt() / 1000 }.getOrNull()
        return listOfNotNull(Build.MANUFACTURER + " " + Build.MODEL, "Android " + Build.VERSION.RELEASE, soc.filter { it.isNotBlank() && it != "unknown" }.distinct().joinToString(" ").ifEmpty { null },
            "${Runtime.getRuntime().availableProcessors()} × " + (mhz?.let { "$it MHz" } ?: "CPU"), if (android.os.Process.is64Bit()) "64 bit" else "32 bit").joinToString(" · ")
    }

    /** As the app itself asks (DeviceDecoders): the level a file states is not looked at, for 10 bit the profile is. */
    private fun sizes(mime: String, profile: Int): String {
        val all = MediaCodecUtil.getDecoderInfos(mime, false, false).filter { d -> !d.softwareOnly && (profile == 0 || AppPictureLogic.deepProfile(mime, profile, d.profileLevels.map { it.profile })) }
        fun plays(w: Int, h: Int) = all.any { runCatching { it.isVideoSizeAndRateSupportedV21(w, h, 24.0) }.getOrDefault(false) }
        return AppSpeedLogic.sizes(plays(1280, 720), plays(1920, 1080), plays(3840, 2160))
    }

    private val FORMATS = listOf(
        Triple("H.264", MimeTypes.VIDEO_H264, 0),
        Triple("H.264 10 bit", MimeTypes.VIDEO_H264, CodecProfileLevel.AVCProfileHigh10),
        Triple("HEVC", MimeTypes.VIDEO_H265, 0),
        Triple("HEVC 10 bit", MimeTypes.VIDEO_H265, CodecProfileLevel.HEVCProfileMain10),
        Triple("VP9", MimeTypes.VIDEO_VP9, 0),
        Triple("AV1", MimeTypes.VIDEO_AV1, 0),
        Triple("MPEG-2", MimeTypes.VIDEO_MPEG2, 0),
        Triple("XviD, DivX", MimeTypes.VIDEO_MP4V, 0),
    )
}
