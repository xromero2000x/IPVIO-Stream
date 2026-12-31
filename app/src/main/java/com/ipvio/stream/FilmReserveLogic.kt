package com.ipvio.stream

/**
 * T-721: rules of the reserve a movie or an episode loads ahead on the storage ([FilmReserve]) and of how much of it is waited for. Pure logic
 * (no Android), covered by FilmReserveLogicTest. The numbers were compared in `docs/testing/movie-ahead.py`, see
 * `docs/audit/movie-stops-2026-12-30.md`.
 */
object FilmReserveLogic {
    private const val MB = 1024L * 1024
    /** The film lies in pieces of this size, so the part already played can be given up. */
    const val PIECE = 16 * MB
    /** T-725: 2 GB, about 35 minutes at 8 Mbit/s and 70 at 4; more hardly helps (`docs/testing/movie-ahead-size.py`). */
    const val MAX = 128 * PIECE
    /** From this size on the reserve takes at most half of what is free: most TVs have 4 to 5 GB left, and other apps need some of it. */
    const val HALF_FROM = 38 * PIECE   // 608 MB
    /** Less than this is not worth the storage: the film then loads into the memory alone. */
    const val MIN = 4 * PIECE
    /** Stays free on the device, as with the live buffer. */
    const val FREE = TapLogic.RESERVE
    /** Kept behind the place that is read, for a jump back: an eighth of [limit], so that a small reserve lies ahead (T-725). */
    fun back(limit: Long): Long = (limit / 8).coerceIn(PIECE / 2, 8 * PIECE)
    /** T-725: a reserve that switched itself off is tried again after this time, when the player opens a connection; so often per title. */
    const val AGAIN_MS = 60_000L
    const val AGAIN = 5

    /** A reader with less than this ahead gets the connection at once. */
    const val LOW = MB
    /** A second place of the file (sound far from the picture, an index at the end) gets this much before the connection goes back. */
    const val SIDE = 8 * MB
    /** So much of a place that is read by turns is loaded before the connection leaves it, also when the other one is empty. */
    const val PART = 2 * MB

    /** From this reserve on the film loads at [speed], so that the decoder keeps its time on a weak processor. */
    const val CALM_MS = 60_000L
    const val PACE = 4
    /** T-726: a film that needs little loads at this speed (32 Mbit/s, in bytes per ms) all the same, so that its reserve is there sooner. */
    const val LIGHT = 4_000.0
    /** From this size on the loading slows down before the reserve is full instead of resting ([speed]); a smaller one needs all of its room. */
    private const val STEADY_FROM = 16 * PIECE

    /**
     * T-726: bytes per ms with a good reserve. [need] = what the film needs, [ahead] = bytes loaded, [limit] = room for the reserve, 0 = not known. Near the end of
     * the room it falls to the speed of the film itself: a connection nobody reads from is closed by many servers, and each new one can be refused.
     */
    fun speed(need: Double, ahead: Long, limit: Long): Double {
        val fast = maxOf(need * PACE, LIGHT)
        if (limit < STEADY_FROM) return fast
        val spare = limit - back(limit) - 2 * PIECE - ahead
        return minOf(fast, need * (1.0 + spare.toDouble() / PIECE).coerceAtLeast(0.25))
    }

    /** Pauses before the next attempt while the reserve plays; after the last one it goes on with the longest. */
    private val PAUSES = longArrayOf(0L, 1_000L, 2_000L, 4_000L, 8_000L, 15_000L)
    fun pauseMs(tries: Int): Long = PAUSES[tries.coerceIn(0, PAUSES.size - 1)]

    /** Bytes the reserve may take when it holds [held] and [usable] bytes are free besides; 0 = none. */
    fun limit(held: Long, usable: Long): Long {
        val all = held + usable
        val room = minOf(MAX, all - FREE, maxOf(HALF_FROM, all / 2))
        return if (room < MIN) 0L else room / PIECE * PIECE
    }

    // ---------------------------------------------------------------- how much is waited for

    const val START_MS = 15_000L
    const val START_SLOW_MS = 60_000L
    /** The line brings this many times what the film needs: the short start is enough. */
    const val GOOD = 1.5
    /** Less than this: the film cannot play to its end without a stop. */
    const val SLOW = 0.95
    const val JUMP_MS = 5_000L
    /** After this wait the film starts with [START_MS] as well. */
    const val PATIENCE_MS = 75_000L
    /** Longest wait of a viewer who chose to load ahead (the player ends a wait of ten minutes with an error). */
    const val CHOSEN_MS = 9 * 60_000L

    /** Milliseconds of film to load before the first picture; [margin] = arriving / needed, null = not known yet. */
    fun startMs(margin: Double?): Long = when {
        margin == null || margin >= GOOD -> START_MS
        margin <= 1.0 -> START_SLOW_MS
        else -> (START_SLOW_MS - (START_SLOW_MS - START_MS) * (margin - 1.0) / (GOOD - 1.0)).toLong()
    }

    /** After the [stop]th stop (1 = the first): longer each time, so that one long wait replaces many short ones. */
    fun refillMs(stop: Int, margin: Double?): Long {
        val base = if (margin != null && margin < GOOD) 30_000L else START_MS
        return base shl (stop - 1).coerceIn(0, 2)
    }

    /** Film time that has to be ahead so that the rest of [restMs] plays without a stop at [margin]; a tenth is added. 0 = it does anyway. */
    fun wholeMs(margin: Double, restMs: Long): Long = if (margin >= 1.0) 0L else minOf(restMs, (restMs * (1.0 - margin) * 1.1).toLong())

    /** Whole minutes until [needMs] are ahead, at least one. */
    fun minutes(needMs: Long, aheadMs: Long, margin: Double): Int =
        if (margin <= 0.0) 0 else (((needMs - aheadMs).coerceAtLeast(0L) / margin) / 60_000.0).let { Math.ceil(it).toInt().coerceIn(1, (CHOSEN_MS / 60_000L).toInt()) }

    /** Line for Diagnostics, without a name or an address. */
    fun line(needMbit: Double, gotMbit: Double?, bestMs: Long, opens: Int, hidden: Int, stops: Int, writeMs: Long = 0L, readMs: Long = 0L): String {
        fun n(v: Double) = String.format(java.util.Locale.US, "%.1f", v)
        return "Reserve: movie needs " + (if (needMbit > 0) n(needMbit) else "?") + " Mbit/s, " + (gotMbit?.let { n(it) } ?: "?") + " arrived, up to " +
            bestMs / 1000 + " s ahead, " + opens + " connections, " + hidden + " drops hidden, " + stops + " stops" +
            if (writeMs > 0L || readMs > 0L) ", storage: longest write $writeMs ms, read $readMs ms" else ""
    }
}

/** How fast the film arrives over the last [SPAN_MS] in which the app wanted data; a pause of the line counts, a full reserve does not. */
class ArrivalRate {
    private class Part(var ms: Long, var bytes: Long)
    private val parts = ArrayDeque<Part>()

    fun clear() = parts.clear()

    fun add(ms: Long, bytes: Long) {
        val p = parts.lastOrNull()?.takeIf { it.ms < PART_MS } ?: Part(0L, 0L).also { parts.addLast(it) }
        p.ms += ms.coerceAtLeast(0L); p.bytes += bytes
        while (parts.size > 1 && knownMs - parts.first().ms >= SPAN_MS) parts.removeFirst()
    }

    val knownMs: Long get() = parts.sumOf { it.ms }

    /** Bytes per millisecond, null = too early to say. */
    fun rate(): Double? = knownMs.let { ms -> if (ms < FIRST_MS) null else parts.sumOf { it.bytes }.toDouble() / ms }

    /** The same over the last seconds: a server that took long to answer and is fast now is not a slow one. */
    fun recent(): Double? {
        var ms = 0L; var bytes = 0L
        for (p in parts.asReversed()) { ms += p.ms; bytes += p.bytes; if (ms >= RECENT_MS) return bytes.toDouble() / ms }
        return null
    }

    companion object {
        const val SPAN_MS = 30_000L
        private const val PART_MS = 1_000L
        const val FIRST_MS = 1_500L
        private const val RECENT_MS = 5_000L
    }
}

/** T-725: what the technical info says about the reserve. [ON]: it loads or is full; [SPACE], [STORAGE]: off, and why; [SETTING]: switched off by the viewer. */
enum class ReserveLook { NONE, ON, SPACE, STORAGE, SETTING }

/** What the viewer chose when the server is too slow for the film. */
enum class SlowChoice { NONE, NOW, AHEAD }

/**
 * Decides when a film that waits may play: film time in the memory and on the storage together. Asked by the playback thread, read by the screen.
 * [state] = the reserve now, [clock] = milliseconds since the start of the device.
 */
class FilmPatience(private val state: () -> State, private val clock: () -> Long) {
    /** [stored] bytes behind those in the memory, of [total]; [arriving] = bytes per ms, [recent] = in the last seconds; [atEnd] = all of the rest is loaded; [full] = no more fits. */
    data class State(val active: Boolean, val stored: Long = 0L, val total: Long = -1L, val arriving: Double? = null, val knownMs: Long = 0L, val atEnd: Boolean = false, val full: Boolean = false, val recent: Double? = null)

    @Volatile var choice = SlowChoice.NONE
    @Volatile var stops = 0
        private set
    @Volatile private var durationMs = 0L
    @Volatile private var positionMs = 0L
    @Volatile private var since = 0L
    private var stopAt = 0L

    /** Another title. */
    fun opened() { choice = SlowChoice.NONE; stops = 0; since = 0L; stopAt = 0L; durationMs = 0L; positionMs = 0L }

    fun place(positionMs: Long, durationMs: Long) { this.positionMs = positionMs; this.durationMs = durationMs }

    /** It plays: the next wait is a new one. */
    fun plays() { since = 0L }
    fun jumped() { since = 0L }

    /** The film waits because nothing was left; [at] tells the stops apart. */
    fun stopped(at: Long) { if (at != stopAt) { stopAt = at; stops++; if (choice == SlowChoice.AHEAD) choice = SlowChoice.NONE } }

    /** Bytes per ms the film needs, 0 = not known. */
    fun needs(s: State = state()): Double = if (s.total > 0L && durationMs > 0L) s.total.toDouble() / durationMs else 0.0

    fun margin(s: State = state()): Double? { val n = needs(s); return if (n > 0.0) s.arriving?.div(n) else null }

    /** Film time loaded: [bufferedMs] in the memory and what lies on the storage. */
    fun aheadMs(bufferedMs: Long, s: State = state()): Long { val n = needs(s); return bufferedMs + if (s.active && n > 0.0) (s.stored / n).toLong() else 0L }

    fun needMs(wait: LoadSignLogic.Wait, s: State = state()): Long {
        if (choice == SlowChoice.NOW) return if (wait == LoadSignLogic.Wait.REFILL) VodBufferLogic.AFTER_REBUFFER_US / 1000 else JUST_MS
        val m = margin(s)
        val usual = when (wait) {
            LoadSignLogic.Wait.START -> FilmReserveLogic.startMs(m)
            LoadSignLogic.Wait.JUMP -> FilmReserveLogic.JUMP_MS
            LoadSignLogic.Wait.REFILL -> FilmReserveLogic.refillMs(stops, m)
        }
        return if (choice == SlowChoice.AHEAD && m != null) maxOf(usual, FilmReserveLogic.wholeMs(m, durationMs - positionMs)) else usual
    }

    /** May it play? [bufferedMs] is playout time in the memory; [memoryFull] = no more fits there. */
    fun enough(wait: LoadSignLogic.Wait, bufferedMs: Long, memoryFull: Boolean): Boolean {
        val s = state()
        val now = clock()
        if (since == 0L) since = now
        val ahead = aheadMs(bufferedMs, s)
        if (s.atEnd && s.active) return true
        // Nothing more fits: with the storage only when that is full as well
        if (memoryFull && (!s.active || s.full)) return true
        if (ahead >= needMs(wait, s)) return true
        val waited = now - since
        return if (choice == SlowChoice.AHEAD) waited >= FilmReserveLogic.CHOSEN_MS else waited >= FilmReserveLogic.PATIENCE_MS && ahead >= FilmReserveLogic.START_MS
    }

    /** How far the wait is, 0 to 99; null = nothing is there yet. */
    fun percent(wait: LoadSignLogic.Wait, bufferedMs: Long, memoryShare: Double): Int? {
        val s = state()
        val ahead = aheadMs(bufferedMs, s)
        if (ahead <= 0L) return null
        val time = ahead * 100.0 / needMs(wait, s).coerceAtLeast(1L)
        return maxOf(time, if (s.active) 0.0 else memoryShare * 100).toInt().coerceIn(0, 99)
    }

    /** Minutes of loading after which the rest would play without a stop; null = the server is fast enough, or it is too early to say. */
    fun tooSlow(bufferedMs: Long): Int? {
        val s = state()
        val m = maxOf(margin(s) ?: return null, (s.recent ?: return null) / needs(s))
        if (!s.active || s.atEnd || s.knownMs < KNOWN_MS || m >= FilmReserveLogic.SLOW || m <= 0.0 || since == 0L || clock() - since < ASK_MS) return null
        val need = FilmReserveLogic.wholeMs(m, durationMs - positionMs)
        val ahead = aheadMs(bufferedMs, s)
        return if (ahead >= need) null else FilmReserveLogic.minutes(need, ahead, m)
    }

    companion object {
        private const val JUST_MS = 2_500L
        /** The arriving speed is believed after this long, and the question comes after this wait. */
        const val KNOWN_MS = 10_000L
        const val ASK_MS = 12_000L
    }
}
