package com.ipvio.stream

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * T-646: whether data still arrives while a movie, an episode or a catch-up show loads. Before, the stall watchdog looked only at
 * the clock: after 30 seconds it dropped a connection that was still bringing data, and everything received since a jump was lost.
 * A server that ignores the wanted place and sends the file from its start (HTTP 200 instead of 206) could then never get there.
 * Pure logic (no Android), covered by StallDataLogicTest.
 */
object StallDataLogic {
    /** Less than this between two looks (5 seconds) counts as a dead line, so a trickle cannot hold the player for ever. */
    const val MIN_BYTES = 32L * 1024

    /** Part of the way to the target that has arrived, 0 to 99: at 100 the picture follows. */
    fun percent(got: Long, toSkip: Long): Int = if (toSkip <= 0L) 0 else (got.coerceAtLeast(0L) * 100.0 / toSkip).toInt().coerceIn(0, 99)

    /** Line for the diagnostics after a jump; no address, no title. */
    fun jumpLine(code: Int, fromStart: Boolean, bytes: Long, ms: Long): String =
        "Jump: HTTP $code" + (if (fromStart) " (the server sends the file from the start)" else "") +
            ", ${bytes.coerceAtLeast(0L) / 1000} KB, picture after ${ms.coerceAtLeast(0L) / 1000} s"
}

/** Compares the received bytes with those of the last look. Asked at every tick of the watchdog, also while the picture runs. */
class DataWatch {
    private var seen = -1L

    fun arrived(total: Long): Boolean = (seen >= 0L && total - seen >= StallDataLogic.MIN_BYTES).also { seen = total }
}

/**
 * What the connections of one player have brought. Written by the loading threads, read by the screen. A connection is known by its
 * data source object ([source]); several can be open at a time (subtitles, index of a file).
 */
class TransferCount {
    private class Skip(val source: Any, val toSkip: Long) { val got = AtomicLong() }

    private val bytes = AtomicLong()
    private val opened = AtomicInteger()
    @Volatile private var skip: Skip? = null

    val total: Long get() = bytes.get()
    val opens: Int get() = opened.get()
    /** Answer to the last request, 0 = none yet; [fromStart]: it asked for a place in the file and the server ignored that. */
    @Volatile var code = 0
        private set
    @Volatile var fromStart = false
        private set

    fun open(source: Any, httpCode: Int, position: Long) {
        opened.incrementAndGet()
        if (skip?.source === source) skip = null
        code = httpCode
        fromStart = position > 0L && httpCode == 200
        if (fromStart) skip = Skip(source, position)
    }

    fun add(source: Any, n: Int) {
        bytes.addAndGet(n.toLong())
        skip?.takeIf { it.source === source }?.got?.addAndGet(n.toLong())
    }

    fun close(source: Any) { if (skip?.source === source) skip = null }

    /** While a server that cannot jump sends the part before the target: how far it is (0 to 99), otherwise null. */
    fun skipPercent(): Int? = skip?.takeIf { it.got.get() < it.toSkip }?.let { StallDataLogic.percent(it.got.get(), it.toSkip) }
}
