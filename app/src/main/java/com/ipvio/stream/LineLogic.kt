package com.ipvio.stream

/**
 * T-678: the line (home line, Wi-Fi and provider together) is too slow for a version. Pure logic (no Android, no Media3), covered by LineLogicTest.
 * One sign only: the seconds that are loaded ahead. The rules were compared in `docs/testing/line-signals.py`, see `docs/audit/slow-line-2026-12-29.md`.
 */
object LineLogic {
    /** Setting "Internet connection". */
    const val AUTO = 0
    const val SLOW = 1
    const val FAST = 2

    /** The limit of [SLOW]: at most HD. */
    private const val SLOW_LIMIT = 2

    /** Pause between two looks. */
    const val LOOK_MS = 1_000L

    /** The reserve runs out below this ... */
    const val LOW_MS = 1_500L

    /** ... after it was filled up to here. */
    const val FILLED_MS = 2_500L

    /** The time that is looked back at: three parts of this length. */
    const val PART_MS = 10_000L
    const val PARTS = 3

    /** Less than this much of what is played arrives: too slow. */
    const val TOO_LITTLE = 0.95

    /** A part in which hardly anything arrived is a gap in the line, not a slow line. */
    const val NOTHING = 0.05
    const val GAP_MS = 3_000L

    /** A movie that arrives this many times faster than it plays also fits in the next larger version. */
    const val PLENTY = 2.6

    /** This many times within this time without a steady lack counts too. */
    const val COUNT = 3
    const val WINDOW_MS = 10 * 60_000L

    /** T-720: a channel: this many stops the viewer sees within [LIVE_WINDOW_MS], or [LIVE_STEADY] of them while data keeps arriving too slowly. */
    const val LIVE_STOPS = 3
    const val LIVE_STEADY = 2
    const val LIVE_WINDOW_MS = 2 * 60_000L

    /** Longest pause in days before a larger version is tried again. */
    const val MAX_PAUSE = 8

    /** Days since 1970 before this one: the box does not know the date yet (1 Jan 2024). */
    private const val FIRST_DAY = 19_723L

    fun clamp(v: Int): Int = v.coerceIn(AUTO, FAST)

    /** The largest rank of [QualityLogic] the line carries, 0 = no limit. */
    fun limit(setting: Int, cap: Int): Int = when (setting) {
        FAST -> 0
        SLOW -> if (cap in 1 until SLOW_LIMIT) cap else SLOW_LIMIT
        else -> cap.coerceIn(0, 3)
    }

    /** Previews, trailers that start by themselves and large pictures are left out from here on. */
    fun slow(limit: Int): Boolean = limit in 1..SLOW_LIMIT

    /** Limit for movies and episodes: [cap] = limit without the line. "Always the highest" is the viewer's word. */
    fun movieCap(pref: Int, cap: Int, limit: Int): Int = if (limit == 0 || pref == QualityLogic.HIGHEST) cap else minOf(cap, limit)

    /** The same for the ranks of live channels ([LiveVersionLogic]). */
    fun liveCap(pref: Int, cap: Int, limit: Int): Int = if (limit == 0 || pref == QualityLogic.HIGHEST) cap else minOf(cap, liveRank(limit))

    private fun liveRank(limit: Int): Int = when (limit) { 1 -> 2; 2 -> LiveVersionLogic.HD; 3 -> LiveVersionLogic.FULL_HD; else -> LiveVersionLogic.NO_LIMIT }

    /** Rank of a live version as a rank of [QualityLogic]. */
    fun ofLive(rank: Int): Int = when { rank >= 7 -> 4; rank >= LiveVersionLogic.FULL_HD -> 3; rank == LiveVersionLogic.HD -> 2; else -> 1 }

    /** The channel rows of the player with the versions that fit [limit]: only rows above it change, their order stays. */
    fun refit(rows: List<Item>, all: List<Item>, limit: Int): List<Item> {
        fun large(i: Item) = LiveBundleLogic.rank(i.title, i.quality) > limit
        if (rows.none { large(it) }) return rows
        val fits = HashMap<String, Item>()
        for (v in LiveBundleLogic.bundle(all, limit).variants.values) { val row = LiveVersionLogic.pick(v, limit); for (i in v) fits[i.id] = row }
        return rows.map { if (large(it)) fits[it.id] ?: it else it }.distinctBy { it.id }
    }

    /** Line for Diagnostics, without a name or an address. */
    fun line(steady: Boolean, from: Int, to: Int): String =
        "Line: data arrives slower than it is played (" + (if (steady) "steady" else "again and again") + "), rank " + from + (if (to > 0) " to $to" else ", no smaller version")

    /** What the app has learned about the line of this device. Days since 1970; [cap] as in [limit]. */
    data class Memory(
        val cap: Int = 0,
        /** From this day on a larger version is tried again. */
        val until: Long = 0L,
        val pause: Int = 1,
        /** The day on which a larger version was tried, 0 = none. */
        val tried: Long = 0L,
        /** The title that was too slow before: its day, the rank that was left for it, and its key. */
        val seenDay: Long = 0L, val seenRank: Int = 0, val seenKey: Int = 0
    )

    private fun of(cap: Int) = if (cap == 0) 4 else cap

    /** Before a title opens: on a new day the next larger version may be tried. */
    fun daily(m: Memory, today: Long): Memory {
        if (today < FIRST_DAY) return m
        var r = m
        if (r.tried in 1 until today) r = r.copy(tried = 0L, pause = 1)   // it went well
        // a day far ahead was stored with a wrong clock
        if (r.cap in 1..3 && (today >= r.until || r.until - today > MAX_PAUSE))
            r = r.copy(cap = if (r.cap == 3) 0 else r.cap + 1, until = today + r.pause, tried = today)
        return r
    }

    /**
     * The line was too slow for a title, [rank] (1 to 3) is what is left. A single title may have a slow server of its own, so the limit for the
     * others needs a second title on the same or the next day; not when a larger version was only tried today.
     */
    fun tooSlow(m: Memory, rank: Int, key: Int, today: Long): Memory {
        if (rank !in 1..3 || today < FIRST_DAY) return m
        if (rank >= of(m.cap)) return m
        if (m.tried == today) {
            val pause = minOf(m.pause * 2, MAX_PAUSE)
            return m.copy(cap = rank, until = today + pause, pause = pause, tried = 0L)
        }
        val fresh = m.seenRank in 1..3 && today - m.seenDay in 0..1
        val keep = fresh && (if (m.seenKey == key) rank >= m.seenRank else rank > m.seenRank)
        val r = if (keep) m else m.copy(seenDay = today, seenRank = rank, seenKey = key)
        if (!fresh || m.seenKey == key) return r
        val agreed = maxOf(rank, m.seenRank)
        return if (agreed >= of(m.cap)) r else r.copy(cap = agreed, until = today + 1, pause = 1, tried = 0L)
    }

    /** A movie of [rank] arrived much faster than it plays: the next title may be larger. */
    fun plenty(m: Memory, rank: Int): Memory = if (m.cap !in 1..3 || rank < m.cap) m else m.copy(cap = if (m.cap == 3) 0 else m.cap + 1, pause = 1, seenRank = 0)
}

/** The seconds loaded ahead, looked at once a second. One per player page, main thread only; times of the clock since boot. */
class ReserveWatch {
    enum class Verdict { NONE, STEADY, AGAIN, PLENTY }

    private class Look(val ms: Long, val arrivedMs: Long, val dueMs: Long)

    private val looks = ArrayDeque<Look>()
    private var at = 0L
    private var ahead = 0L
    private var filled = false
    private var ran = false
    private val times = ArrayList<Long>()

    /** Another title or another version: nothing is known. */
    fun opened() { times.clear(); restart() }

    /** A jump, a pause or a new connection: the reserve has to be filled again first. */
    fun restart() { looks.clear(); at = 0L; filled = false; ran = false }

    /**
     * One look. [aheadMs] = loaded and not yet played; [plays] = playback runs, otherwise it waits for data; [loading] = the player is asking for more
     * (false = it has enough); [speed] = playback speed. T-720: [live] = a channel. It is sent in real time, so little is loaded ahead although all is
     * well: only stops the viewer sees count there.
     */
    fun look(nowMs: Long, aheadMs: Long, plays: Boolean, loading: Boolean, speed: Float, live: Boolean = false): Verdict {
        val ms = nowMs - at
        val first = at == 0L || ms <= 0L || ms > 5 * LineLogic.LOOK_MS
        val before = ahead
        at = nowMs; ahead = aheadMs
        if (first) { looks.clear(); return Verdict.NONE }
        val due = (ms * speed).toLong()
        if (loading) {
            looks.addLast(Look(ms, (aheadMs - before + if (plays) due else 0L).coerceAtLeast(0L), due))
            if (looks.size > 60) looks.removeFirst()
        }
        val stopped = ran && !plays
        ran = plays
        val low = stopped || (filled && aheadMs < LineLogic.LOW_MS)
        if (plays && aheadMs >= LineLogic.FILLED_MS) filled = true
        val parts = parts()
        if (!low || !loading) return if (parts.size == LineLogic.PARTS && parts.all { it > LineLogic.PLENTY }) { looks.clear(); Verdict.PLENTY } else Verdict.NONE
        if (live) return if (stopped) liveStop(nowMs, parts) else Verdict.NONE
        val counts = filled || stopped
        filled = false
        // soon after the start only two parts are known; with a stop they are proof enough, so the first stop is not wasted
        val known = parts.size == LineLogic.PARTS || (stopped && parts.size == LineLogic.PARTS - 1)
        if (known && parts.all { it < LineLogic.TOO_LITTLE && it > LineLogic.NOTHING }) { times.clear(); looks.clear(); return Verdict.STEADY }
        if (!counts || gap()) return Verdict.NONE
        // the reserve that runs out and the stop that follows are one event
        if (times.lastOrNull()?.let { nowMs - it < LineLogic.PART_MS } == true) return Verdict.NONE
        times.removeAll { nowMs - it > LineLogic.WINDOW_MS }
        times.add(nowMs)
        if (times.size < LineLogic.COUNT) return Verdict.NONE
        times.clear()
        return Verdict.AGAIN
    }

    /** T-720: the picture of a channel has just stopped. A gap in which nothing arrives at all says nothing about the speed. */
    private fun liveStop(nowMs: Long, parts: List<Double>): Verdict {
        if (gap()) return Verdict.NONE
        times.removeAll { nowMs - it > LineLogic.WINDOW_MS }
        times.add(nowMs)
        val slow = parts.size >= LineLogic.PARTS - 1 && parts.all { it < LineLogic.TOO_LITTLE && it > LineLogic.NOTHING }
        val v = if (slow && times.size >= LineLogic.LIVE_STEADY) Verdict.STEADY
            else if (times.count { nowMs - it <= LineLogic.LIVE_WINDOW_MS } >= LineLogic.LIVE_STOPS) Verdict.AGAIN else Verdict.NONE
        if (v != Verdict.NONE) { times.clear(); looks.clear() }
        return v
    }

    /** How much of what is played arrived, in the last parts of the loading time, the latest first; fewer than three = not known yet. */
    private fun parts(): List<Double> {
        val out = ArrayList<Double>(LineLogic.PARTS)
        var ms = 0L; var arrived = 0L; var due = 0L
        for (l in looks.asReversed()) {
            ms += l.ms; arrived += l.arrivedMs; due += l.dueMs
            if (ms < LineLogic.PART_MS) continue
            out += if (due > 0) arrived.toDouble() / due else 1.0
            if (out.size == LineLogic.PARTS) return out
            ms = 0L; arrived = 0L; due = 0L
        }
        return out
    }

    /** Nothing at all arrived for a few seconds in the last part: a gap says nothing about the speed. */
    private fun gap(): Boolean {
        var none = 0L; var ms = 0L
        for (l in looks.asReversed()) {
            none = if (l.arrivedMs * 20 < l.dueMs) none + l.ms else 0L
            if (none >= LineLogic.GAP_MS) return true
            ms += l.ms
            if (ms >= LineLogic.PART_MS) return false
        }
        return false
    }
}
