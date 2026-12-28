package com.ipvio.stream

/**
 * T-647: what the loading sign of a movie or an episode shows: whether data arrives, how much, and how far it is where that is known.
 * Before, it was a circle without a word, and on a weak device the circle did not even turn, so a slow start looked like a crash.
 * Pure rules (no Android), covered by LoadSignLogicTest.
 */
object LoadSignLogic {
    /** Why the player waits: the first start of a title, a jump, or a buffer that ran empty. */
    enum class Wait { START, JUMP, REFILL }

    /** No byte for this long: the sign says so and counts the seconds. */
    const val SILENT_MS = 5_000L
    /** The speed is an average over about this time. */
    const val SPEED_MS = 3_000L
    /** A server that sends the file from the start: this part of the circle is the way to the target, the rest is the buffer. */
    const val SKIP_SHARE = 95

    /** Time between two looks: once a second on a weak device, twice on a strong one. */
    fun paceMs(weak: Boolean): Long = if (weak) 1_000L else 500L

    /**
     * How far the buffer is that playback waits for, 0 to 99; null while nothing of it is there. Playback starts when [aheadMs] reaches [needMs]
     * or when the memory for it is full ([held] of [cap] bytes), which comes first with a high bitrate and a small buffer.
     */
    fun fill(aheadMs: Long, needMs: Long, held: Long, cap: Long): Int? {
        if (aheadMs <= 0L || needMs <= 0L) return null
        val time = aheadMs * 100.0 / needMs
        val memory = if (cap > 0L) held.coerceAtLeast(0L) * 100.0 / cap else 0.0
        return maxOf(time, memory).toInt().coerceIn(0, 99)
    }

    /** Received bytes in tenths of a megabyte. On a weak device whole megabytes from 1 MB on, so the text changes less often. */
    fun tenths(bytes: Long, weak: Boolean): Long {
        val t = if (bytes in 1L until 100_000L) 1L else bytes.coerceAtLeast(0L) / 100_000L   // something has arrived: never "0.0"
        return if (weak && t >= 10L) t / 10L * 10L else t
    }

    /** "3.4" or "12": tenths only where there are any, with the decimal sign of the language. */
    fun number(tenths: Long, separator: Char): String =
        if (tenths % 10L == 0L && tenths > 0L) "${tenths / 10L}" else "${tenths / 10L}$separator${tenths % 10L}"
}

/** One look at a wait; equal looks draw nothing anew. [speedTenths] is null when it is not shown (weak device, or below 0.1 MB/s). */
data class LoadLook(val phase: Phase, val percent: Int? = null, val tenths: Long = 0L, val speedTenths: Long? = null, val silentS: Int = 0) {
    /** T-648: REFUSED and PAUSE count down in [silentS]. */
    enum class Phase { CONNECTING, RECEIVING, FROM_START, SILENT, REFUSED, PAUSE }
}

/** Follows one wait of the player. All calls on the main thread. */
class LoadSign {
    var wait = LoadSignLogic.Wait.START
        private set
    private var base = 0L
    private var last = 0L
    private var lastAt = 0L
    private var best = 0
    private var skipped = false
    private val samples = ArrayDeque<Pair<Long, Long>>()

    /** A new wait begins (title opened, jump, empty buffer) or a new connection starts over: the percentage may begin at 0 again. */
    fun begin(kind: LoadSignLogic.Wait, now: Long, total: Long) {
        wait = kind; base = total; last = total; lastAt = now; best = 0; skipped = false
        samples.clear()
    }

    /** [total] = bytes received by the player so far, [skip] = [TransferCount.skipPercent], [fill] = [LoadSignLogic.fill], [gate] = [ConnectionGate.waiting]. */
    fun look(now: Long, total: Long, skip: Int?, fill: Int?, weak: Boolean, gate: GateWait? = null): LoadLook {
        if (gate != null) {   // T-648: a wait on purpose is no silence of the line
            last = total; lastAt = now; samples.clear()
            return LoadLook(if (gate.refused) LoadLook.Phase.REFUSED else LoadLook.Phase.PAUSE, silentS = gate.seconds)
        }
        if (total != last) { last = total; lastAt = now }
        samples.addLast(now to total)
        while (samples.size > 2 && now - samples[1].first >= LoadSignLogic.SPEED_MS) samples.removeFirst()
        if (skip != null) skipped = true
        val p = when {
            skip != null -> skip * LoadSignLogic.SKIP_SHARE / 100
            fill == null -> null
            skipped -> LoadSignLogic.SKIP_SHARE + fill * (99 - LoadSignLogic.SKIP_SHARE) / 99
            else -> fill
        }
        if (p != null && p > best) best = p
        val silent = now - lastAt
        if (silent >= LoadSignLogic.SILENT_MS) return LoadLook(LoadLook.Phase.SILENT, silentS = (silent / 1000L).toInt())
        val got = total - base
        if (got <= 0L) return LoadLook(LoadLook.Phase.CONNECTING)
        val (t0, b0) = samples.first()
        val speed = if (weak || now <= t0) null else ((total - b0) * 1000L / (now - t0) / 100_000L).takeIf { it > 0L }
        return LoadLook(
            if (skip != null) LoadLook.Phase.FROM_START else LoadLook.Phase.RECEIVING,
            if (p != null || best > 0) best else null, LoadSignLogic.tenths(got, weak), speed
        )
    }
}
