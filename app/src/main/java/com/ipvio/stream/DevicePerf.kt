package com.ipvio.stream

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import coil.Coil
import coil.ImageLoader
import coil.memory.MemoryCache

/**
 * T-070: setting "Device performance" (Settings > General): Automatic, Weak device, Strong device. A device setting, the same
 * for every profile, stored in `ipvio_general` (key `device_perf`). What each choice switches: [DevicePerfLogic].
 * [profile] is Compose state, so the screens follow a change at once; the image cache is rebuilt with the new size.
 */
object DevicePerf {
    private const val PREFS = "ipvio_general"
    private const val KEY = "device_perf"

    var mode by mutableIntStateOf(DevicePerfLogic.AUTO)
        private set
    var profile by mutableStateOf(DevicePerfLogic.profile(DevicePerfLogic.AUTO, 1))
        private set
    private var tier = 1
    /** T-705: only slow cores, looked up once per start. */
    var slowCores = false
        private set
    private var looked = false

    /** No animations, background picture, slideshow bar, poster preview or focus shadow ("Weak device"). */
    val reduceVisuals: Boolean get() = profile.reduceVisuals

    fun init(c: Context) {
        tier = Mem.tier(c)
        if (!looked) { looked = true; slowCores = runCatching { lookAtCores(Mem.totalMb(c)) }.getOrDefault(false) }
        mode = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, DevicePerfLogic.AUTO).coerceIn(0, 2)
        profile = DevicePerfLogic.profile(mode, tier, slowCores)
    }

    /** T-705: a few small files of the system, once per start and only where the answer counts (more than 1.5, up to 2 GB). */
    private fun lookAtCores(mb: Long): Boolean {
        if (tier != 1 || mb !in 1..SlowCpuLogic.MAX_MB) return false
        val parts = SlowCpuLogic.parts(java.io.File("/proc/cpuinfo").readText())
        val khz = (0 until Runtime.getRuntime().availableProcessors()).maxOfOrNull { n ->
            runCatching { java.io.File("/sys/devices/system/cpu/cpu$n/cpufreq/cpuinfo_max_freq").readText().trim().toInt() }.getOrDefault(0)
        } ?: 0
        val slow = SlowCpuLogic.slow(mb, parts, khz)
        Diag.note("Device performance: $mb MB, cores ${parts.sorted().joinToString(" ").ifEmpty { "unknown" }}, ${if (khz > 0) "${khz / 1000} MHz" else "clock unknown"}" + if (slow) ", plain look" else "")
        return slow
    }

    fun set(c: Context, m: Int) {
        val v = m.coerceIn(0, 2)
        if (v == mode) return
        val was = mode
        mode = v
        profile = DevicePerfLogic.profile(v, tier, slowCores)
        c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY, v).apply()
        PlaybackPrefs.performanceChanged(c, was, v)   // T-651
        // New image cache size and decoder count; the old cache is emptied (images reload from the disk cache)
        val app = c.applicationContext
        runCatching {
            val old = Coil.imageLoader(app)
            Coil.setImageLoader(imageLoader(app))
            old.memoryCache?.clear()
        }
    }

    /** The app's image loader for the current [profile] (also used at start, see MainActivity). */
    fun imageLoader(c: Context): ImageLoader = ImageLoader.Builder(c)
        .memoryCache { MemoryCache.Builder(c).maxSizePercent(Mem.imageCachePercent(profile.imageTier)).build() }
        .allowRgb565(true)
        .bitmapFactoryMaxParallelism(profile.decoders)
        .crossfade(false)
        .build()
}
