package com.ipvio.stream

/**
 * T-706: movies and episodes at the rate of the film ("Match frame rate: Automatic"). Pure logic without Android, covered by FilmRateLogicTest; [FilmRate] is
 * its Android side. The counterpart for channels is [LiveRateMachine].
 *
 * A film has 24 pictures a second. At 60 Hz they stand two and three pictures long in turn, so slow movements of the camera judder. When the display offers a
 * fitting mode in the size it shows now, the app takes it while the title loads and waits with the start until the picture is back. Once a title plays the display
 * is left alone. The usual mode comes back when the player closes.
 *
 * The app can not see whether a TV stays black. So the first change is a trial, as for channels: leaving the player within [LiveRateLogic.SUSPECT_MS] is a bad
 * sign, two in a row end it for this display.
 */
class FilmRateMachine(private val s: Screen) {
    /** What the machine needs from the device. */
    interface Screen {
        fun current(): FrameRateModeLogic.DMode?
        fun modes(): List<FrameRateModeLogic.DMode>
        /** The mode the window asks for, 0 = none. */
        fun ask(id: Int)
        /** true = the title waits with its start, false = it may start. */
        fun hold(on: Boolean)
        fun load(): Known
        fun save(k: Known)
        fun note(line: String)
        /** Runs [run] in [ms]; a later call with the same [key] replaces it. */
        fun later(key: String, ms: Long, run: () -> Unit)
        fun cancel(key: String)
    }

    /** What is known about the display [tv]; the fields mean the same as in [LiveRateMachine.Known]. */
    data class Known(val tv: Int = 0, val ok: Boolean = false, val bad: Int = 0, val missed: Int = 0, val trial: Boolean = false)

    private var known: Known? = null
    private var trying = false
    /** The display is changing, the title waits. */
    private var moving = false
    /** The rate of the title is known. */
    private var told = false
    /** The rate the display was asked for, 0 = none; [again] = the one to ask for when the app is in front again. */
    private var asked = 0f
    private var again = 0f

    val ours: Boolean get() = asked > 0f

    private fun put(k: Known) { if (k != known) { known = k; s.save(k) } }

    private fun known(modes: List<FrameRateModeLogic.DMode>): Known {
        val tv = LiveRateLogic.tv(modes)
        val first = known == null
        var k = known ?: s.load()
        if (k.tv != tv) k = Known(tv)
        else if (first && k.trial) {   // the app was ended during a trial: the viewer may have pulled the plug
            k = k.copy(trial = false, bad = k.bad + 1)
            s.note(FilmRateLogic.badLine(k.bad))
        }
        put(k)
        return k
    }

    /** A movie or an episode begins to load. The mode of the title before stays until the rate of this one is known. */
    fun opened() { told = false; again = 0f }

    /** The title has [fps] pictures a second. [started] = it plays already, then nothing is changed any more. */
    fun tell(fps: Float, started: Boolean) {
        if (told) { if (!moving) s.hold(false); return }
        told = true
        val cur = s.current()
        val want = FilmRateLogic.want(fps)
        if (started || cur == null) { s.hold(false); return }
        if (want <= 0f) { if (ours) giveBack("a title with another rate") else s.hold(false); return }
        if (FilmRateLogic.fits(cur.refresh, want)) { s.hold(false); return }
        val modes = s.modes()
        val k = known(modes)
        val id = if (k.bad >= LiveRateLogic.TRIES || k.missed >= LiveRateLogic.TRIES) null else FilmRateLogic.pick(cur, modes, want)
        if (id == null) { if (ours) giveBack("a title with another rate") else s.hold(false); return }
        go(id, want)
    }

    /** The title plays: without a rate until now, a mode taken for the title before does not fit for certain. */
    fun playing() { if (ours && !told) { told = true; leave("rate not known") } }

    private fun go(id: Int, want: Float) {
        asked = want
        moving = true
        val cur = s.current()
        s.note("Film rate: ${FilmRateLogic.number(want)} pictures a second, display at ${LiveRateLogic.hz(cur)}, offers ${LiveRateLogic.offers(cur, s.modes())} Hz, asked for a fitting mode" +
            if (known!!.ok || trying) "" else ", first try")
        s.hold(true)
        s.ask(id)
        follow(0L)
    }

    /** Waits for the display, then a moment longer for the picture of the TV. */
    private fun follow(waited: Long): Unit = s.later(FOLLOW, FilmRateLogic.LOOK_MS) {
        val now = waited + FilmRateLogic.LOOK_MS
        val cur = s.current()
        if (cur != null && FilmRateLogic.fits(cur.refresh, asked)) {
            s.note("Film rate: display at ${LiveRateLogic.hz(cur)}")
            val k = known!!
            if (k.ok || trying) put(k.copy(missed = 0)) else startTrial()
            free()
        } else if (now < FilmRateLogic.FOLLOW_MS) follow(now)
        else {
            moving = false
            put(known!!.copy(missed = known!!.missed + 1))
            endTrial(left = false)
            leave("the device did not follow")
            s.hold(false)
        }
    }

    private fun free() = s.later(FREE, FilmRateLogic.PICTURE_MS) { moving = false; s.hold(false) }

    private fun giveBack(why: String) { moving = true; s.hold(true); endTrial(left = false); leave(why); free() }

    private fun startTrial() {
        trying = true
        put(known!!.copy(trial = true, missed = 0))
        s.later(SEEN, LiveRateLogic.SUSPECT_MS) { put(known!!.copy(trial = false, bad = 0)) }
        s.later(SURE, LiveRateLogic.SURE_MS) { trying = false; put(known!!.copy(ok = true)); s.note("Film rate: watched for a while, stays on for this display") }
    }

    /** [left] = the viewer left the player. */
    private fun endTrial(left: Boolean) {
        if (!trying) return
        trying = false; s.cancel(SEEN); s.cancel(SURE)
        val k = known ?: return
        val bad = k.trial && left
        put(k.copy(trial = false, bad = if (bad) k.bad + 1 else k.bad))
        if (bad) s.note(FilmRateLogic.badLine(known!!.bad))
    }

    /** The player closes, or a channel opens in it: the menus and channels have the usual mode. */
    fun closed() { again = 0f; end(left = true, why = "player closed") }

    /** The app goes to the background. */
    fun stopped() { val a = asked; end(left = true, why = "app left"); again = a }

    /** The app is in front again with the same title. */
    fun back() { val a = again; if (a > 0f) { again = 0f; told = false; tell(a, started = false) } }

    private fun end(left: Boolean, why: String) {
        s.cancel(FOLLOW); s.cancel(FREE)
        moving = false
        endTrial(left)
        leave(why)
        s.hold(false)
    }

    private fun leave(why: String) {
        if (!ours) return
        asked = 0f
        s.ask(0)
        s.note("Film rate: given back ($why)")
    }

    /** "Automatic" was chosen in the settings: bad signs of the past do not count any more. */
    fun forget() { known = null; s.save(Known()) }

    private companion object { const val FOLLOW = "follow"; const val FREE = "free"; const val SEEN = "seen"; const val SURE = "sure" }
}

object FilmRateLogic {
    /** Pictures of a title whose times are read, in the order of the file; the last [LATE] may still miss an earlier one. One second of a film. */
    const val PICTURES = 24
    const val LATE = 4

    /** The display is looked at this often, at most this long; then the TV gets this time to show a picture again. */
    const val LOOK_MS = 150L
    const val FOLLOW_MS = 3_000L
    const val PICTURE_MS = 800L

    /** Upper limit for the wait, should nobody end it. */
    const val HOLD_MAX_MS = 5_000L
    /** A title waits for the first second of pictures until so much is loaded, or for this long. */
    const val LOOK_US = 2_000_000L
    const val LOOK_MAX_MS = 10_000L
    /** The time the main thread has to decide after the rate was found. */
    const val DECIDE_MS = 700L

    /** The rate of a title from the [times] of its first pictures (microseconds, any order), 0 = not certain. */
    fun measure(times: LongArray): Float {
        if (times.size < PICTURES) return 0f
        return FrameRateProbeLogic.estimate(times.sortedArray().copyOf(times.size - LATE))
    }

    /** The rate a display is asked for, 0 = the usual mode does. Times in whole milliseconds do not tell 23.976 from 24; nearly all films have 23.976. */
    fun want(fps: Float): Float = when (FrameRateProbeLogic.snap(fps.toDouble())) {
        23.976f, 24f -> 23.976f
        25f, 50f -> 25f
        else -> 0f
    }

    /** A display at 120 Hz is a little too far from five times 23.976, but not from five times 24. */
    private fun kin(want: Float): List<Float> = if (want == 23.976f) listOf(23.976f, 24f) else listOf(want)

    fun fits(refresh: Float, want: Float): Boolean = kin(want).any { FrameRateModeLogic.multiple(refresh, it) > 0 }

    fun pick(current: FrameRateModeLogic.DMode, modes: List<FrameRateModeLogic.DMode>, want: Float): Int? =
        kin(want).firstNotNullOfOrNull { FrameRateModeLogic.pickMode(current, modes, it) }

    fun number(f: Float): String = String.format(java.util.Locale.US, "%.3f", f).trimEnd('0').trimEnd('.')

    fun badLine(bad: Int): String =
        "Film rate: left soon after the change ($bad of ${LiveRateLogic.TRIES})" + if (bad >= LiveRateLogic.TRIES) ", stays off for this display" else ""
}

/**
 * T-706: between the thread that reads the file, the player and the screen. [now] = a clock that only runs forward, in ms.
 * The player asks [holding] before it starts; the wait always ends by itself.
 */
class FilmRateSwitch(private val now: () -> Long) {
    /** A movie or an episode, and the display may be changed. Set before the title is opened. */
    @Volatile var on = false
    @Volatile private var until = 0L
    /** The rate is not found yet; ends at this time at the latest. */
    @Volatile private var lookUntil = 0L
    /** Told the rate, on the thread that reads the file. */
    @Volatile var onRate: ((Float) -> Unit)? = null

    /** [bufferedUs] = how much of the title is loaded. */
    fun holding(bufferedUs: Long): Boolean = now().let { t -> t < until || (on && t < lookUntil && bufferedUs < FilmRateLogic.LOOK_US) }
    /** A title is opened. */
    fun look() { until = 0L; lookUntil = now() + FilmRateLogic.LOOK_MAX_MS }
    fun hold(ms: Long) { until = if (ms <= 0L) 0L else now() + ms }

    fun found(fps: Float) {
        val tell = onRate
        if (!on || tell == null) return
        hold(FilmRateLogic.DECIDE_MS)
        lookUntil = 0L
        tell(fps)
    }
}
