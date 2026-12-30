package com.ipvio.stream

/**
 * T-723: a channel plays a little slower until some seconds are ahead, so that a gap of the line or the server is not seen. A live server sends one second a second: what
 * plays at 97 % keeps three hundredths of it. Asked once a second and when the picture comes. Pure logic, covered by QuietReserveTest. Main thread only.
 *
 * The speed changes as rarely as possible (each change is a seam in the sound): down with the first picture, up when the reserve is there, and down again only
 * when it has gone below [LOW_MS].
 */
class QuietReserve {
    private var building = false
    private var begun = false
    private var since = 0L
    private var restUntil = 0L
    private var low = 0
    private var filled = 0
    private var stood = 0
    private var fault = false

    /** Another channel. */
    fun restart() { building = false; begun = false; restUntil = 0L; low = 0; filled = 0; stood = 0; fault = false }

    /** The channel stopped, or got a new connection behind the picture: from now on more is kept. */
    fun fault() { fault = true }

    val goalMs: Long get() = if (fault) GOAL_FAULT_MS else GOAL_MS

    /** The speed for the next second. [aheadMs] = loaded and not yet played; [loading] = false when the player has all it may hold (little memory, 4K). */
    fun speed(nowMs: Long, aheadMs: Long, loading: Boolean): Float {
        low = if (aheadMs < LOW_MS) low + 1 else 0
        filled = if (aheadMs >= goalMs) filled + 1 else 0
        stood = if (!loading) stood + 1 else 0
        if (building) {
            if (filled >= LOOKS || stood >= LOOKS) building = false
            else if (nowMs - since > MAX_MS) { building = false; restUntil = nowMs + REST_MS }   // it does not grow: not for the whole evening
        } else if (nowMs >= restUntil && (if (begun) low >= LOOKS else aheadMs < goalMs - 500L) && loading) { building = true; since = nowMs }
        begun = true
        return if (building) SLOW else 1f
    }

    companion object {
        const val SLOW = 0.97f
        const val GOAL_MS = 6_000L
        const val GOAL_FAULT_MS = 8_000L
        const val LOW_MS = 3_000L
        /** Servers send in portions: one look says little. */
        const val LOOKS = 2
        const val MAX_MS = 5 * 60_000L
        const val REST_MS = 10 * 60_000L

        /** The speed is the quiet one: the picture is timed, and the TV asked, as at the usual speed (a TV that changes its rate goes black for a moment). */
        fun quiet(speed: Float) = speed == SLOW

        fun line(slow: Boolean, aheadMs: Long) = (if (slow) "Live: building a reserve at 97 %%, %.1f s ahead" else "Live: usual speed, %.1f s ahead").format(java.util.Locale.ROOT, aheadMs / 1000.0)
    }
}
