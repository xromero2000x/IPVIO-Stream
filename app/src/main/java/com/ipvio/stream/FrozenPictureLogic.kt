package com.ipvio.stream

/**
 * T-677: the picture stands while the sound goes on, because the decoder of the device hangs. Pure logic (no Android, no Media3).
 * The idea and the limits of the detection come from the original project (its `FrozenPictureLogic`); the steps are of this app.
 */
object FrozenPictureLogic {
    /** Pause between two looks. */
    const val LOOK_MS = 2_000L

    /** Nothing new for this long counts as standing ... */
    const val FROZEN_MS = 8_000L

    /** ... when playback time went on by at least this much meanwhile. */
    const val MOVED_MS = 4_000L

    /** Pictures a second that were shown before: a radio channel with a still never reaches them. */
    const val FLOW_FPS = 5

    /** A hang after this much time without one is the first again. */
    const val CALM_MS = 10 * 60_000L

    enum class Step { RESTART, LIGHTER, TELL }

    /** What to do at hang [n] (1 = first). [canReturn] = the title can be opened again at the same place (a channel always). */
    fun step(n: Int, canReturn: Boolean): Step = when {
        !canReturn || n > 2 -> Step.TELL
        n == 2 -> Step.LIGHTER
        else -> Step.RESTART
    }

    /** Whether the software decoder can follow this picture: H.264 only, on a [weak] device up to 1280x720. */
    fun softwareFits(mime: String?, width: Int, height: Int, weak: Boolean): Boolean =
        mime == "video/avc" && width > 0 && height > 0 && width.toLong() * height <= if (weak) 1280L * 720 else 1920L * 1088

    /** Line for Diagnostics, without a name or an address. */
    fun line(n: Int, what: String): String = "Picture: stands while the sound goes on (" + n + "), " + what
}

/** The state for one player page. Main thread only; times of the clock since boot. */
class FrozenPicture {
    private var title = ""
    private var hangs = 0
    private var hungAt = 0L
    private var flowed = false
    private var done = -1
    private var at = 0L
    private var stillAt = 0L
    private var stillPos = 0L

    /** A stream opens or opens anew. Another [newTitle] starts from the beginning, another version of the same one does not. */
    fun opened(newTitle: String) {
        if (newTitle != title) hangs = 0
        title = newTitle
        restarted()
    }

    /** The next decoder has to show moving pictures before it is watched. */
    fun restarted() { flowed = false; done = -1 }

    /**
     * One look. [finished] = pictures the decoder has shown, skipped or dropped so far (-1 = no decoder); [playing] is false while a
     * standing picture is normal. True = it stands; the count then starts anew.
     */
    fun look(nowMs: Long, posMs: Long, finished: Int, playing: Boolean): Boolean {
        if (!playing || finished < 0) { done = -1; return false }
        val before = done
        val since = nowMs - at
        done = finished
        at = nowMs
        if (before < 0 || finished != before || posMs < stillPos) {
            if (before in 0 until finished && since > 0 && (finished - before) * 1000L >= FrozenPictureLogic.FLOW_FPS * since) flowed = true
            else if (finished < before) flowed = false
            stillAt = nowMs; stillPos = posMs
            return false
        }
        if (!flowed || nowMs - stillAt < FrozenPictureLogic.FROZEN_MS || posMs - stillPos < FrozenPictureLogic.MOVED_MS) return false
        stillAt = nowMs; stillPos = posMs
        return true
    }

    /** Counts a hang of this title: 1 = the first. */
    fun count(nowMs: Long): Int {
        if (nowMs - hungAt >= FrozenPictureLogic.CALM_MS) hangs = 0
        hungAt = nowMs
        return ++hangs
    }
}
