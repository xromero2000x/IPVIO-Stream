package com.ipvio.stream

/**
 * T-647: what the loading sign of a movie or an episode shows: whether data arrives, and how far it is where that is known.
 * T-652: no megabytes, speeds or counted seconds; a percentage only while it is real and moves, else the circle turns.
 * Before, it was a circle without a word, and on a weak device the circle did not even turn, so a slow start looked like a crash.
 * Pure rules (no Android), covered by LoadSignLogicTest.
 */
object LoadSignLogic {
    /** Why the player waits: the first start of a title, a jump, or a buffer that ran empty. */
    enum class Wait { START, JUMP, REFILL }

    /** No byte for this long: the sign says that the server takes long. */
    const val SILENT_MS = 5_000L
    /** T-652: data arrives but the percentage stands still for this long: the circle turns again instead of looking stuck. */
    const val STUCK_MS = 8_000L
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
}

/** One look at a wait; equal looks draw nothing anew. [percent] is null while the circle turns. */
data class LoadLook(val phase: Phase, val percent: Int? = null, val silentS: Int = 0) {
    /** T-652: PREPARING = data arrives, but nothing says yet how far it is. */
    /** T-648: REFUSED and PAUSE count down in [silentS]. */
    enum class Phase { CONNECTING, PREPARING, RECEIVING, FROM_START, SILENT, REFUSED, PAUSE }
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
    /** When the percentage last grew. */
    private var movedAt = 0L

    /** A new wait begins (title opened, jump, empty buffer) or a new connection starts over: the percentage may begin at 0 again. */
    fun begin(kind: LoadSignLogic.Wait, now: Long, total: Long) {
        wait = kind; base = total; last = total; lastAt = now; best = 0; skipped = false; movedAt = now
    }

    /** [total] = bytes received by the player so far, [skip] = [TransferCount.skipPercent], [fill] = [LoadSignLogic.fill], [gate] = [ConnectionGate.waiting]. */
    fun look(now: Long, total: Long, skip: Int?, fill: Int?, gate: GateWait? = null): LoadLook {
        if (gate != null) {   // T-648: a wait on purpose is no silence of the line
            last = total; lastAt = now; movedAt = now
            return LoadLook(if (gate.refused) LoadLook.Phase.REFUSED else LoadLook.Phase.PAUSE, silentS = gate.seconds)
        }
        if (total != last) {
            if (now - lastAt >= LoadSignLogic.SILENT_MS) movedAt = now   // after a silence the place reached is shown again
            last = total; lastAt = now
        }
        if (skip != null) skipped = true
        val p = when {
            skip != null -> skip * LoadSignLogic.SKIP_SHARE / 100
            fill == null -> null
            skipped -> LoadSignLogic.SKIP_SHARE + fill * (99 - LoadSignLogic.SKIP_SHARE) / 99
            else -> fill
        }
        if (p != null && p > best) { best = p; movedAt = now }
        if (now - lastAt >= LoadSignLogic.SILENT_MS) return LoadLook(LoadLook.Phase.SILENT)
        if (total <= base) return LoadLook(LoadLook.Phase.CONNECTING)
        val shown = best.takeIf { it > 0 }   // never "0 %"
        return when {
            skip != null -> LoadLook(LoadLook.Phase.FROM_START, shown)   // a long way: one percent may take its time
            shown == null -> LoadLook(LoadLook.Phase.PREPARING)
            else -> LoadLook(LoadLook.Phase.RECEIVING, shown.takeIf { now - movedAt < LoadSignLogic.STUCK_MS })
        }
    }
}
