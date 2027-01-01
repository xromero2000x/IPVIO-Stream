package com.ipvio.stream

import kotlin.math.abs

/**
 * T-727: a movie or an episode whose file is damaged or ends too early, and a provider that is away for minutes. Pure rules (no Android, no Media3),
 * covered by FilmTroubleLogicTest.
 */
object FilmTroubleLogic {
    /** [DAMAGED] = the file cannot be read here; [SHORT] = the server has nothing (more) here. */
    enum class Fault { NONE, DAMAGED, SHORT }

    /** [code] = error code of Media3, [status] = HTTP answer or 0, [reader] = the reader of the file format failed, not the connection. */
    fun fault(code: Int, status: Int, reader: Boolean): Fault = when {
        status == 416 || code == READ_POSITION_OUT_OF_RANGE -> Fault.SHORT
        code == CONTAINER_MALFORMED -> Fault.DAMAGED
        code == IO_UNSPECIFIED && reader -> Fault.DAMAGED
        else -> Fault.NONE
    }

    /**
     * Whether a title that had played is asked for again by itself after the last attempt; [asked] = how often that happened already.
     * [CONTAINER_UNSUPPORTED]: the server sends something else now, often an error page; no place of the film is skipped for that.
     */
    fun asksOn(code: Int, status: Int, fault: Fault, asked: Int): Boolean = asked < LATER_TRIES && fault == Fault.NONE && (code in 2000..2999 || code == CONTAINER_UNSUPPORTED) &&
        !isPermanentHttp(status) && !LiveRecoverLogic.connectionLimit(status)

    /** The file ended although a good part of it is missing. A length that is only a little wrong counts as the end, as before. */
    fun missing(lastMs: Long, fullMs: Long): Boolean = NoJumpLogic.cutShort(lastMs, fullMs) && lastMs < fullMs * 85 / 100

    const val LATER_MS = 30_000L
    /** 15 minutes. */
    const val LATER_TRIES = 30
    private const val IO_UNSPECIFIED = 2000
    private const val READ_POSITION_OUT_OF_RANGE = 2008
    private const val CONTAINER_MALFORMED = 3001
    private const val CONTAINER_UNSUPPORTED = 3003
}

/** Leads past a damaged place. One object per player page, main thread only. */
class DamagedPlace {
    private var title = ""
    private var at = -1L
    private var times = 0
    private var step = 0
    private var target = -1L
    /** Where the trouble began: the place to keep when nothing helps. */
    var from = -1L
        private set
    private var endedAt = -1L

    fun reset() { at = -1L; times = 0; step = 0; target = -1L; from = -1L; endedAt = -1L }
    private fun of(t: String) { if (t != title) { reset(); title = t } }

    /** The file [t] failed at [posMs]: where to go on; [AGAIN] = the same place once more, [LOST] = nothing helps. */
    fun next(t: String, posMs: Long, fullMs: Long, fault: FilmTroubleLogic.Fault): Long {
        of(t)
        val landed = target >= 0L && abs(posMs - target) < NEAR_MS
        if (!landed) {
            if (at < 0L || abs(posMs - at) >= NEAR_MS) { reset(); at = posMs }
            if (++times < 2) return AGAIN
            from = posMs
        }
        if (landed && fault == FilmTroubleLogic.Fault.SHORT) return LOST
        val to = from + (STEPS.getOrNull(step++) ?: return LOST)
        if (fullMs > 0L && to > fullMs - LAST_MS) return LOST
        target = to
        return to
    }

    /** The file [t] ended at [posMs] with a good part missing: true = open that place once more. */
    fun reopens(t: String, posMs: Long): Boolean {
        of(t)
        if (endedAt >= 0L && abs(posMs - endedAt) < NEAR_MS) return false
        endedAt = posMs
        return true
    }

    companion object {
        const val AGAIN = -1L
        const val LOST = -2L
        private const val NEAR_MS = 3_000L
        private const val LAST_MS = 5_000L
        /** From the damaged place on. */
        val STEPS = listOf(10_000L, 30_000L, 60_000L)
    }
}
