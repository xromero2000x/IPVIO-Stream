package com.ipvio.stream

/**
 * T-690: the picture of a movie or an episode stutters while the sound goes on: many pictures come too late and are dropped. It happens when
 * the clock of the sound output (often 5.1) begins wrongly, or when the device was busy at the start. The stream is opened anew once per title.
 * Only then [SlowPicture] looks for a smaller version; above Full HD a picture of stills is its matter at once. A picture that stands is
 * [FrozenPicture]. Pure logic, no Android.
 */
class UnevenPicture(private val memory: Memory = Memory.app) {
    /** What is known until the app is closed: how many titles went on stuttering after they were opened anew. */
    class Memory {
        var inVain = 0
        companion object { val app = Memory() }
    }

    enum class Verdict { NONE, RESTART, IN_VAIN }

    private var title = ""
    private var restarts = 0
    private var told = false
    private var at = 0L
    private var pos = 0L
    private var shown = 0
    private var dropped = 0
    private var bad = 0

    /** A stream opens. Another version of the same [newTitle] is not a new title. */
    fun opened(newTitle: String) {
        if (newTitle != title) { restarts = 0; told = false }
        title = newTitle
        reset()
    }

    fun reset() { at = 0L; bad = 0 }

    /**
     * One look; the pictures count since the decoder was made. [playing] is false while the picture must not be judged. [WINDOWS] uneven
     * windows in a row are a stutter; a jump, a new decoder or a pause begins anew. [large] = more than Full HD.
     */
    fun look(nowMs: Long, posMs: Long, shownPictures: Int, droppedPictures: Int, playing: Boolean, large: Boolean = false): Verdict {
        if (!playing || told) { reset(); return Verdict.NONE }
        val t = nowMs - at
        val moved = posMs - pos
        if (at == 0L || shownPictures < shown || droppedPictures < dropped || moved < t * 7 / 10 - SLACK_MS || moved > t * 13 / 10 + SLACK_MS) {
            bad = 0; begin(nowMs, posMs, shownPictures, droppedPictures)
            return Verdict.NONE
        }
        if (t < WINDOW_MS) return Verdict.NONE
        val uneven = uneven(shownPictures - shown, droppedPictures - dropped, t, large)
        begin(nowMs, posMs, shownPictures, droppedPictures)
        bad = if (uneven) bad + 1 else 0
        if (bad < WINDOWS) return Verdict.NONE
        bad = 0
        if (restarts > 0) { told = true; memory.inVain++; return Verdict.IN_VAIN }
        if (memory.inVain >= GIVE_UP) { told = true; return Verdict.NONE }
        restarts++
        return Verdict.RESTART
    }

    private fun begin(nowMs: Long, posMs: Long, s: Int, d: Int) { at = nowMs; pos = posMs; shown = s; dropped = d }

    companion object {
        /** Pause between two looks: the one of [FrozenPictureLogic]. */
        const val WINDOW_MS = 5_500L
        const val WINDOWS = 2
        private const val SLACK_MS = 500L
        /** After this many titles in vain the device is simply too weak: no more interruptions until the app is closed. */
        const val GIVE_UP = 2

        /** At least a fifth of the pictures dropped; a [large] picture only when it shows more than the stills [SlowPicture] takes care of. */
        fun uneven(shown: Int, dropped: Int, ms: Long, large: Boolean = false): Boolean =
            dropped * 5 >= shown + dropped && dropped * 1000L >= 3 * ms && shown > 0 && (!large || shown * 1000L > 8 * ms)

        /** Line for Diagnostics, without a name or an address. */
        fun line(v: Verdict): String =
            "Picture: many pictures dropped while the sound goes on, " + if (v == Verdict.RESTART) "opened anew" else "also after opening anew"
    }
}
