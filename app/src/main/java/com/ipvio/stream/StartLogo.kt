package com.ipvio.stream

import android.app.Activity
import android.graphics.drawable.AnimatedVectorDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView

/**
 * T-743: the IPVIO logo at a cold start. The window background (`StartTheme`) shows it from the first moment; this layer takes over at the same
 * place, lets it move once for [PULSE_MS] and fades out, while the page is built underneath. It never takes the cursor; the first key or touch
 * ends it. The movement is an animated vector, which the system draws on its own thread, so a busy start does not make it stutter.
 */
class StartLogo private constructor(private val layer: FrameLayout) {
    private var ended = false
    private val fade = Runnable { fadeOut() }

    private fun start(logo: AnimatedVectorDrawable) {
        if (ended) return
        logo.start()
        layer.postDelayed(fade, PULSE_MS)
    }

    private fun fadeOut() {
        if (ended) return
        ended = true
        layer.animate().alpha(0f).setDuration(FADE_MS).withLayer().withEndAction(::remove).start()
    }

    /** Away at once: the viewer acts. */
    fun end() {
        if (layer.parent == null) return
        ended = true
        layer.removeCallbacks(fade)
        layer.animate().cancel()
        remove()
    }

    private fun remove() {
        // Not from within a drawing or key pass of the parent
        layer.visibility = View.GONE
        layer.post { (layer.parent as? ViewGroup)?.removeView(layer) }
    }

    companion object {
        const val PULSE_MS = 550L
        const val FADE_MS = 200L
        private var shown = false

        /** Once per process, when [wanted] and movement is allowed. Call after `setContent`. Null = no logo layer. */
        fun show(a: Activity, wanted: Boolean): StartLogo? {
            val first = !shown
            shown = true
            if (!StartLogoLogic.plays(wanted && first, Look.motionChoice, Boomer.enabled, systemScale(a))) return null
            val logo = a.getDrawable(R.drawable.start_logo_anim) as? AnimatedVectorDrawable ?: return null
            val layer = FrameLayout(a).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                isFocusable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            }
            val size = a.resources.getDimensionPixelSize(R.dimen.start_logo)
            layer.addView(ImageView(a).apply { setImageDrawable(logo) }, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
            val s = StartLogo(layer)
            @Suppress("ClickableViewAccessibility")
            layer.setOnTouchListener { _, _ -> s.end(); false }
            a.addContentView(layer, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            // The time counts from the first frame on the screen
            layer.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    layer.viewTreeObserver.removeOnPreDrawListener(this)
                    layer.post { s.start(logo) }
                    return true
                }
            })
            return s
        }

        private fun systemScale(a: Activity): Float =
            runCatching { Settings.Global.getFloat(a.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f)
    }
}

/** T-743: whether the logo moves at the start. Pure logic. */
object StartLogoLogic {
    /** [motion] = the viewer's choice in Settings (0 = off). The small movement also runs on a weak device. Simple Mode opens without it. */
    fun plays(wanted: Boolean, motion: Int, simple: Boolean, systemScale: Float): Boolean = wanted && motion != 0 && !simple && systemScale > 0f
}
