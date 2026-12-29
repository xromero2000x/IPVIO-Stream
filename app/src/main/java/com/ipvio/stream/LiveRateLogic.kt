package com.ipvio.stream

import com.ipvio.stream.FrameRateModeLogic.DMode

/**
 * T-671: Live TV at 50 Hz by itself ("Match frame rate: Automatic"). Pure logic without Android, covered by LiveRateLogicTest; [LiveRate] is its Android side.
 *
 * European channels send 25 or 50 pictures a second, most boxes run at 60 Hz: moving pictures judder. When the display offers 50 Hz in the size it shows
 * now, the app takes it for Live TV when a channel opens, once, and keeps it between channels and in the menus. Films and series get the usual mode back.
 *
 * The app can not see whether a TV stays black after the change. So the first change is a trial: it comes with the next channel after one that has been watched for a while, and
 * leaving the player within [LiveRateLogic.SUSPECT_MS] counts as a bad sign. Two bad signs in a row end it for this display for good; a viewer who stays
 * longer has seen a picture, and the count starts again.
 */
class LiveRateMachine(private val s: Screen) {
    /** What the machine needs from the device. */
    interface Screen {
        fun current(): DMode?
        fun modes(): List<DMode>
        /** The mode the window asks for, 0 = none. */
        fun ask(id: Int)
        fun load(): Known
        fun save(k: Known)
        fun note(line: String)
        /** Runs [run] in [ms]; a later call with the same [key] replaces it. */
        fun later(key: String, ms: Long, run: () -> Unit)
        fun cancel(key: String)
    }

    /**
     * What is known about the display [tv] ([LiveRateLogic.tv]): [ok] = 50 Hz was watched for a while, [bad] = trials in a row that ended badly, [missed] = requests
     * the device did not follow, [trial] = a trial has just begun (still set at the next start: the app ended in it), [europe] = the last channel that was watched had 25 or 50 pictures.
     */
    data class Known(val tv: Int = 0, val ok: Boolean = false, val bad: Int = 0, val missed: Int = 0, val trial: Boolean = false, val europe: Boolean = false)

    private var known: Known? = null
    /** The first change is not confirmed yet ([SURE]); [Known.trial] is only set in its first [LiveRateLogic.SUSPECT_MS]. */
    private var trying = false

    /** The app asked for 50 Hz and has not given it back. */
    var ours = false
        private set

    private fun put(k: Known) { if (k != known) { known = k; s.save(k) } }

    /** The knowledge about the display that is there now; another TV or another box setting starts anew. */
    private fun known(modes: List<DMode>): Known {
        val tv = LiveRateLogic.tv(modes)
        val first = known == null
        var k = known ?: s.load()
        if (k.tv != tv) k = Known(tv)
        else if (first && k.trial) {   // the app was ended during a trial: the viewer may have pulled the plug
            k = k.copy(trial = false, bad = k.bad + 1)
            s.note(LiveRateLogic.badLine(k.bad))
        }
        put(k)
        return k
    }

    /** The 50 Hz mode to change to, or null: not offered, not needed, or given up for this display. */
    private fun target(): Int? {
        if (ours) return null
        val cur = s.current() ?: return null
        val modes = s.modes()
        val k = known(modes)
        if (k.bad >= LiveRateLogic.TRIES || k.missed >= LiveRateLogic.TRIES) return null
        return LiveRateLogic.fifty(cur, modes)
    }

    /**
     * Another title begins to load. [live] = a channel or its catch-up. T-679: the only moment at which a channel changes the display, so the picture
     * never goes black while somebody watches. The channels before decide ([Known.europe]).
     */
    fun opened(live: Boolean) {
        s.cancel(SETTLE); s.cancel(BACK)
        if (!live) { closed(); leave("film or series"); return }
        if (ours) {
            if (!known!!.europe) { endTrial(left = false); leave("channel with 30 or 60 pictures") }
            return
        }
        val id = target() ?: return
        if (!known!!.europe) return
        if (known!!.ok) go(id) else startTrial(id)
    }

    /** The channel that plays has [fps] pictures a second: remembered for the next one that opens. */
    fun rate(fps: Float) {
        s.cancel(SETTLE); s.cancel(BACK)
        when (LiveRateLogic.family(fps)) {
            // On a new display only a channel that was really watched counts, so that looking through channels is no trial
            LiveRateLogic.Family.EUROPE -> if (known(s.modes()).ok || ours) europe(true) else s.later(SETTLE, LiveRateLogic.SETTLE_MS) { europe(true) }
            // Zapping past a 60 Hz channel changes nothing; staying on it does
            LiveRateLogic.Family.AMERICA -> s.later(BACK, LiveRateLogic.BACK_MS) { europe(false) }
            LiveRateLogic.Family.OTHER -> {}
        }
    }

    private fun europe(on: Boolean) = put(known(s.modes()).copy(europe = on))

    private fun startTrial(id: Int) {
        trying = true
        put(known!!.copy(trial = true))
        go(id)
        s.later(SEEN, LiveRateLogic.SUSPECT_MS) { put(known!!.copy(trial = false, bad = 0)) }
        s.later(SURE, LiveRateLogic.SURE_MS) {
            trying = false
            put(known!!.copy(ok = true))
            s.note("Live TV at 50 Hz: watched for a while, stays on for this display")
        }
    }

    private fun go(id: Int) {
        ours = true
        s.note("Live TV at 50 Hz: display at ${LiveRateLogic.hz(s.current())}, offers ${LiveRateLogic.offers(s.current(), s.modes())} Hz, asked for 50" + if (known!!.trial) ", first try" else "")
        s.ask(id)
        s.later(CHECK, LiveRateLogic.CHECK_MS) {
            val cur = s.current()
            if (cur != null && FrameRateModeLogic.multiple(cur.refresh, LiveRateLogic.RATE) > 0) {
                if (known!!.missed > 0) put(known!!.copy(missed = 0))
                s.note("Live TV at 50 Hz: display at ${LiveRateLogic.hz(cur)}")
            } else {
                trying = false; s.cancel(SEEN); s.cancel(SURE)
                put(known!!.copy(missed = known!!.missed + 1, trial = false))
                leave("the device did not follow")
            }
        }
    }

    /** The trial ends before it was long enough. [left] = the viewer left the player; zapping on to a channel with another rate is no bad sign. */
    private fun endTrial(left: Boolean) {
        if (!trying) return
        trying = false; s.cancel(SEEN); s.cancel(SURE)
        val k = known ?: return
        val bad = k.trial && left
        put(k.copy(trial = false, bad = if (bad) k.bad + 1 else k.bad))
        if (bad) s.note(LiveRateLogic.badLine(known!!.bad))
        leave("first try ended")
    }

    /** The player closes: 50 Hz stays for the menus and the next channel, but not in a trial. */
    fun closed() { s.cancel(SETTLE); s.cancel(BACK); endTrial(left = true) }

    /** The app goes to the background, or the setting was changed. */
    fun stopped() { closed(); leave("app left") }

    private fun leave(why: String) {
        s.cancel(CHECK)
        if (!ours) return
        ours = false
        s.ask(0)
        s.note("Live TV at 50 Hz: given back ($why)")
    }

    /** "Automatic" was chosen in the settings: bad signs of the past do not count any more. */
    fun forget() { known = null; s.save(Known()) }

    private companion object {
        const val SETTLE = "settle"; const val BACK = "back"; const val SEEN = "seen"; const val SURE = "sure"; const val CHECK = "check"
    }
}

object LiveRateLogic {
    const val RATE = 50f
    /** Bad signs in a row, and requests without an effect, after which the app stops asking. */
    const val TRIES = 2
    /** A channel must have been watched this long before the next one may bring the first change, so that looking through channels is no trial. */
    const val SETTLE_MS = 20_000L
    /** Leaving the player within this time after the first change is a bad sign; staying longer clears the bad signs before. */
    const val SUSPECT_MS = 30_000L
    /** Watched this long after the first change: the picture is there. */
    const val SURE_MS = 180_000L
    /** A channel with 30 or 60 pictures watched this long: the next one that opens gets the usual mode. */
    const val BACK_MS = 5_000L
    /** The device must have followed by then. */
    const val CHECK_MS = 4_000L

    enum class Family { EUROPE, AMERICA, OTHER }

    fun family(fps: Float): Family = when (FrameRateProbeLogic.snap(fps.toDouble())) {
        25f, 50f -> Family.EUROPE
        29.97f, 30f, 59.94f, 60f -> Family.AMERICA
        else -> Family.OTHER   // 23.976 and 24 fit neither 50 nor 60 Hz
    }

    /** The 50 Hz mode of the size shown now, or null when there is none or the display fits already (50 or 100 Hz). */
    fun fifty(current: DMode, modes: List<DMode>): Int? =
        if (FrameRateModeLogic.multiple(current.refresh, RATE) > 0) null
        else modes.firstOrNull { it.width == current.width && it.height == current.height && FrameRateModeLogic.multiple(it.refresh, RATE) == 1 }?.id

    /** A number for the set of modes the device and its TV offer together. */
    fun tv(modes: List<DMode>): Int =
        modes.map { "${it.width}x${it.height}@${Math.round(it.refresh * 100)}" }.distinct().sorted().joinToString().hashCode()

    /** "Automatic" on a TV or box; [systemNever] = the viewer switched the change off in the system settings (Android 12 and newer). */
    fun allowed(mode: FrameRateModeLogic.Mode, mobile: Boolean, systemNever: Boolean): Boolean =
        mode == FrameRateModeLogic.Mode.AUTO && !mobile && !systemNever

    fun hz(m: DMode?): String = m?.let { "${it.width}x${it.height}@${number(it.refresh)}" } ?: "?"

    fun offers(current: DMode?, modes: List<DMode>): String =
        modes.filter { current != null && it.width == current.width && it.height == current.height }.map { it.refresh }.sorted().map { number(it) }.distinct().joinToString(" ")

    private fun number(f: Float) = String.format(java.util.Locale.US, "%.2f", f).trimEnd('0').trimEnd('.')

    fun badLine(bad: Int): String =
        "Live TV at 50 Hz: left soon after the change ($bad of $TRIES)" + if (bad >= TRIES) ", stays off for this display" else ""
}
