package com.ipvio.stream

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * T-649: a playlist refresh nobody waits for rests while a title plays. Two kinds of steps:
 * - [requests] talks to the provider. When the player opens, its requests are ended ([stopRequests]), so no connection stays open beside
 *   the one of the title; after the player closed, the step runs again.
 * - [step] is a point of the reading and writing where nothing is lost by waiting. It blocks its thread until the player closes.
 *
 * Only while [on] is set (the refresh of the start or of coming back to the app); for every other load both do nothing. While it rests,
 * [onRest] is told, so that the load lock gives way to an action of the viewer. No Android imports, covered by JVM tests.
 */
class RefreshRest(
    private val playerOpen: () -> Boolean,
    /** The refresh was stopped (cancelled) by somebody. */
    private val ended: () -> Boolean,
    private val stopRequests: () -> Unit,
    private val onRest: (Boolean) -> Unit,
    private val scope: CoroutineScope,
    private val pollMs: Long = POLL_MS
) {
    @Volatile var on = false
        private set
    @Volatile private var asking = false

    /** The requests of this step were ended for the player: the load has to see that as a cancel, not as an error of the provider. */
    val stopped: Boolean get() = asking && cut
    @Volatile private var cut = false

    @Volatile var rests = 0
        private set
    @Volatile var restedMs = 0L
        private set

    /** A load begins; [quiet] = nobody waits for it. */
    fun begin(quiet: Boolean) { on = quiet; asking = false; cut = false; rests = 0; restedMs = 0L }

    fun end() { on = false; asking = false; cut = false }

    /** All data of the running [requests] step has arrived: from now on the player no longer ends it. */
    fun allReceived() { asking = false }

    /**
     * Runs [block], which asks the provider. Ended by the player: waits until it closes and runs [block] again. [again] = also when it came
     * back with a result, for steps that hide a failed request.
     */
    suspend fun <T> requests(again: Boolean = false, block: suspend () -> T): T {
        if (!on) return block()
        while (true) {
            awaitClosed()
            cut = false
            asking = true
            val watch = scope.launch {
                // Again and again: the step may try another way to the provider before it notices
                while (asking) {
                    if (playerOpen()) { cut = true; stopRequests() }
                    delay(pollMs)
                }
            }
            try {
                val r = block()
                if (!again || !cut) return r
            } catch (e: Exception) {
                if (!cut || ended()) throw e
            } finally {
                asking = false
                watch.cancel()
            }
        }
    }

    /** Between two steps of reading or writing. Throws a cancel when the refresh was stopped, or when the running requests must end. */
    fun step() {
        if (!on || !playerOpen()) return
        if (asking) { cut = true; throw CancellationException(ENDED) }
        rest { while (playerOpen() && !ended()) Thread.sleep(pollMs) }
    }

    /** T-689: waits here while a title plays; nothing is asked yet. */
    suspend fun pause() { if (on) awaitClosed() }

    private suspend fun awaitClosed() {
        if (!playerOpen()) return
        rest { while (playerOpen() && !ended()) delay(pollMs) }
    }

    private inline fun rest(wait: () -> Unit) {
        val t0 = System.nanoTime()
        rests++
        onRest(true)
        try {
            wait()
        } finally {
            restedMs += (System.nanoTime() - t0) / 1_000_000
        }
        if (ended()) throw CancellationException(ENDED)   // whoever stopped it takes the lock: it does not count as a load again
        onRest(false)
    }

    companion object {
        const val POLL_MS = 250L
        private const val ENDED = "abgebrochen"

        /** The player is on screen. Not while the app is in the background: the refresh might never end there. */
        fun playerOpen(playing: Boolean, foreground: Boolean): Boolean = playing && foreground

        /** T-689: from this age on the guide shown is loaded again also while a channel plays (it holds 36 h, so 12 h are left). */
        const val GUIDE_OLD_MS = 24 * 3_600_000L

        /**
         * T-689: the guide rests while a movie or an episode plays, and while a channel plays that has a guide not older than [GUIDE_OLD_MS].
         * Without one it goes on: whoever watches a channel may be waiting for it.
         */
        fun guideRests(playerOpen: Boolean, live: Boolean, guideShown: Boolean, ageMs: Long): Boolean =
            playerOpen && (!live || (guideShown && ageMs in 0 until GUIDE_OLD_MS))

        /** Nobody waits for this load: the silent refresh of the start, or the one of coming back to the app and of the hourly job. */
        fun quiet(silent: Boolean, scheduled: Boolean, listShown: Boolean): Boolean = silent || (scheduled && listShown)

        /** Diagnostics line at the end; null = nothing played. */
        fun line(rests: Int, restedMs: Long, what: String = "Refresh"): String? =
            if (rests == 0) null else "$what: rested $rests times while a title played, ${restedMs / 1000} s in total"
    }
}
