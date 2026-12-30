package com.ipvio.stream

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.lang.ref.WeakReference

/**
 * T-671: Android side of [LiveRateMachine]: Live TV at 50 Hz by itself. Main thread only.
 * It uses the display mode of the window on every Android version: that is what Android's documentation names for a change that a TV can not do seamlessly.
 * What it knows about the display is kept in "ipvio_display", which belongs to this device and is not part of a backup.
 */
object LiveRate {
    private const val PREFS = "ipvio_display"
    private val h = Handler(Looper.getMainLooper())
    private val timers = HashMap<String, Runnable>()
    private var app: Context? = null
    private var act = WeakReference<Activity>(null)
    private var reported = false

    private val machine = LiveRateMachine(object : LiveRateMachine.Screen {
        private fun display() = act.get()?.window?.decorView?.display
        private fun prefs() = app!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        override fun current() = display()?.mode?.let { DisplayRate.dMode(it) }
        override fun modes() = display()?.supportedModes?.map { DisplayRate.dMode(it) } ?: emptyList()
        override fun ask(id: Int) { act.get()?.window?.let { DisplayRate.setMode(it, id) } }
        override fun load(): LiveRateMachine.Known = prefs().let {
            LiveRateMachine.Known(it.getInt("tv", 0), it.getBoolean("live50_ok", false), it.getInt("live50_bad", 0), it.getInt("live50_missed", 0),
                it.getBoolean("live50_trial", false), it.getBoolean("live50_europe", false))
        }
        override fun save(k: LiveRateMachine.Known) {
            prefs().edit().putInt("tv", k.tv).putBoolean("live50_ok", k.ok).putInt("live50_bad", k.bad).putInt("live50_missed", k.missed)
                .putBoolean("live50_trial", k.trial).putBoolean("live50_europe", k.europe).apply()
        }
        override fun note(line: String) = Diag.note(line)
        override fun later(key: String, ms: Long, run: () -> Unit) {
            cancel(key)
            val r = Runnable { timers.remove(key); runCatching(run) }
            timers[key] = r
            h.postDelayed(r, ms)
        }
        override fun cancel(key: String) { timers.remove(key)?.let { h.removeCallbacks(it) } }
    })

    /** Android 12 and newer: "Match content frame rate" is off in the system settings. */
    private fun systemNever(c: Context): Boolean = Build.VERSION.SDK_INT >= 31 && runCatching {
        c.getSystemService(DisplayManager::class.java).matchContentFrameRateUserPreference == DisplayManager.MATCH_CONTENT_FRAMERATE_NEVER
    }.getOrDefault(false)

    /** T-706: the same rule for movies. */
    internal fun allowed(a: Activity): Boolean = LiveRateLogic.allowed(FrameRateModeLogic.now(), MobilePrefs.isMobile(a), systemNever(a))

    private fun ready(a: Activity?): Boolean {
        if (a == null) return false
        app = a.applicationContext
        act = WeakReference(a)
        val never = systemNever(a)
        val ok = LiveRateLogic.allowed(FrameRateModeLogic.now(), MobilePrefs.isMobile(a), never)
        if (never && !reported) { reported = true; Diag.note("Live TV at 50 Hz: not used, frame rate changes are off in the system settings") }
        return ok
    }

    /** The player opens a title or changes to another one. */
    fun opened(a: Activity?, live: Boolean) { if (ready(a) || machine.ours) runCatching { machine.opened(live) } }

    /** The rate of the title that plays is known. */
    fun rate(a: Activity?, live: Boolean, fps: Float) { if (live && fps > 0f && ready(a)) runCatching { machine.rate(fps) } }

    /** The player screen closes. */
    fun closed() { runCatching { machine.closed() } }

    /** The app goes to the background, or another value of the setting was chosen. */
    fun stopped() { runCatching { machine.stopped() } }

    /** The setting was changed by hand; choosing "Automatic" also forgets earlier bad signs. */
    fun chosen(a: Activity?) { stopped(); if (ready(a)) runCatching { machine.forget() } }
}
