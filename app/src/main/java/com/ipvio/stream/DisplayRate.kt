package com.ipvio.stream

import android.os.Build
import android.view.Surface
import android.view.Window
import java.lang.ref.WeakReference

/**
 * T-379f: asks the display for a frame rate in "Always" mode (the picture may go black for a moment). Rules: [FrameRateModeLogic].
 * Android 12 and newer: `Surface.setFrameRate(rate, FIXED_SOURCE, CHANGE_FRAME_RATE_ALWAYS)`. Android 6 to 11: the window's
 * `preferredDisplayModeId` from `Display.supportedModes` (same resolution only), set back to 0 (no preference) when the player closes.
 * Device behaviour (Fire TV's own "Match original frame rate", Google TV's system setting) is unverified.
 */
object DisplayRate {
    /** T-671: when a change of the display mode was last asked for ([android.os.SystemClock.elapsedRealtime]), 0 = never. */
    @Volatile private var askedAt = 0L

    /** T-671: the display may still be changing: a sound output that breaks or late pictures say nothing about the title or the device. */
    fun settling(): Boolean = askedAt != 0L && android.os.SystemClock.elapsedRealtime() - askedAt < SETTLING_MS

    private const val SETTLING_MS = 6_000L

    fun dMode(m: android.view.Display.Mode) = FrameRateModeLogic.DMode(m.modeId, m.physicalWidth, m.physicalHeight, m.refreshRate)

    /** The display mode the window asks for; 0 = the system chooses. */
    fun setMode(window: Window, id: Int) {
        val lp = window.attributes
        if (lp.preferredDisplayModeId == id) return
        askedAt = android.os.SystemClock.elapsedRealtime()
        lp.preferredDisplayModeId = id
        window.attributes = lp
    }

    /** The window whose preferred display mode this object changed (so [restore] only undoes its own change). */
    private var changed: WeakReference<Window>? = null

    /**
     * [fps] > 0: ask for it; <= 0: give a request back. [surface] may be null (then only Android 6 to 11 can act). Returns the report line,
     * or null when nothing was done.
     */
    fun apply(window: Window?, surface: Surface?, fps: Float): String? {
        val sdk = Build.VERSION.SDK_INT
        if (FrameRateModeLogic.usesSurfaceApi(sdk)) {
            if (surface == null || !surface.isValid) return null
            askedAt = android.os.SystemClock.elapsedRealtime()
            runCatching { surface.setFrameRate(fps.coerceAtLeast(0f), Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE, Surface.CHANGE_FRAME_RATE_ALWAYS) }
                .onFailure { return null }
            return FrameRateModeLogic.line(fps, "surface", null)
        }
        if (!FrameRateModeLogic.usesDisplayMode(sdk) || window == null) return null
        if (fps <= 0f) { restore(window); return FrameRateModeLogic.line(0f, "display mode", null) }
        val display = window.decorView.display ?: return null
        val cur = display.mode
        val modes = display.supportedModes.map { dMode(it) }
        val id = FrameRateModeLogic.pickMode(dMode(cur), modes, fps)
        if (id != null) {
            setMode(window, id)
            changed = WeakReference(window)
        }
        return FrameRateModeLogic.line(fps, "display mode", id)
    }

    /** Back to the system's choice of display mode (Android 6 to 11); nothing to do on Android 12 and newer (the request ends with the surface). */
    fun restore(window: Window?) {
        val w = window ?: return
        if (changed?.get() !== w) return
        runCatching { setMode(w, 0) }
        changed = null
    }
}
