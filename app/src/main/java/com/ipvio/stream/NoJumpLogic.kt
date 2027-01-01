package com.ipvio.stream

/**
 * T-653: movies and episodes whose file cannot jump. Every jump and every "Resume" starts such a file at 0, so the player leaves it where it is
 * and keeps the saved place. Pure rules (no Android), covered by NoJumpLogicTest.
 */
object NoJumpLogic {
    /** The file ended although much of its announced length was missing: more than a minute and more than 5 %. */
    fun cutShort(lastMs: Long, durationMs: Long): Boolean = durationMs > 0L && durationMs - lastMs > maxOf(60_000L, durationMs / 20)

    private val KINDS = setOf("avi", "flv", "mkv", "mp4", "m4v", "mov", "mpg", "mpeg", "ts", "m2ts", "wmv", "asf", "webm", "3gp", "ogm")

    /** Line for Diagnostics; only a known file ending is named, never a part of the address. */
    fun line(url: String): String =
        "Jump: not possible in this file (" + (url.substringBefore('?').substringAfterLast('.', "").lowercase().takeIf { it in KINDS } ?: "other") + ")"
}

/** The place of a title that must not be lost. All calls on the main thread. */
class KeptPlace {
    private var url = ""
    private var ms = 0L
    private var end = -1L
    private var full = 0L
    private var item: Any? = null
    private var itemMs = 0L

    /** The place to keep for [u], which was opened to start at [startMs]. */
    fun of(u: String, startMs: Long): Long {
        if (u != url) { url = u; ms = startMs.coerceAtLeast(0L); end = -1L; full = 0L }
        return ms
    }

    /**
     * T-661: the length [ms] the player names for [i], the same object as long as it is the same opened file. A file that turns out to be incomplete gets
     * shorter; the length it announced stays what the place is measured by, so the title does not count as watched.
     */
    fun length(u: String, startMs: Long, i: Any, ms: Long) {
        if (i == item && ms in 1 until itemMs) { of(u, startMs); full = maxOf(full, itemMs) }
        item = i
        itemMs = ms
    }

    /** The length to store with the place. */
    fun fullOf(u: String, startMs: Long, durationMs: Long): Long { of(u, startMs); return maxOf(full, durationMs) }

    /** An incomplete file ended at [lastMs]. */
    fun endedAt(u: String, startMs: Long, lastMs: Long) { of(u, startMs); end = lastMs }

    /** T-727: the viewer tries an incomplete file again. */
    fun goesOn() { end = -1L }

    /** The position to store, or null: a file that cannot jump is before the place that is kept. */
    fun toSave(u: String, startMs: Long, positionMs: Long, canJump: Boolean): Long? {
        val kept = of(u, startMs)
        val p = if (end >= 0L) end else positionMs
        if (!canJump && p < kept) return null
        ms = p
        return p
    }

    /** Where another try or another source goes on. */
    fun goOnAt(u: String, startMs: Long, positionMs: Long, canJump: Boolean): Long =
        if (canJump) positionMs else maxOf(positionMs, of(u, startMs))
}
