package com.ipvio.stream

/**
 * T-157 (#209): the full player releases its decoder when the app stays in the background for a while (pure, no Android).
 *
 * A paused player keeps its hardware decoder and buffers. On a TV with 2 GB RAM the window buffers needed on return can then
 * no longer be allocated (log: "ion ... Out of memory") and the window stays black. After [DELAY_MS] in the background the
 * player is stopped (playlist and position stay); on return it is prepared again. A quick app switch never reaches the delay.
 */
object BackgroundReleaseLogic {
    /** Time in the background before the decoder is released. Returning earlier cancels the release. */
    const val DELAY_MS = 8_000L

    /** T-623: time in the background before the live buffer is released. Returning earlier keeps what can be rewound. */
    const val BUFFER_DELAY_MS = 5 * 60_000L

    /** T-623: at the end of that time. [released] makes sure the player is stopped and opens the channel again on return. */
    fun shouldReleaseBuffer(stopped: Boolean, released: Boolean): Boolean = stopped && released

    /** T-623: with the buffer given up, nothing that happens in the background (network back, a late retry) may start it again. */
    fun mayReconnect(bufferReleased: Boolean, foreground: Boolean): Boolean = !bufferReleased || foreground

    fun bufferReleasedNote(): String = "Player: live buffer released after ${BUFFER_DELAY_MS / 60_000} min in the background"

    /** At the end of the delay: release only if the app is still stopped, not released yet, and something is loaded. */
    fun shouldRelease(stopped: Boolean, released: Boolean, mediaItemCount: Int): Boolean =
        stopped && !released && mediaItemCount > 0

    /**
     * T-704: how long the app was away. The timers above stand still while the device sleeps deeply, so a TV in standby may never have reached them.
     * [stoppedAt] = when the app left the screen (0 = it did not) on the clock that counts sleep, [slept] = sleep since playback was paused.
     */
    fun awayMs(stoppedAt: Long, now: Long, slept: Long): Long = maxOf(if (stoppedAt > 0L) now - stoppedAt else 0L, slept, 0L)

    /** T-704: back after [awayMs] with the player still open: its connection and decoder are too old, the title is opened again. */
    fun overdue(released: Boolean, mediaItemCount: Int, awayMs: Long): Boolean = !released && mediaItemCount > 0 && awayMs >= DELAY_MS

    fun lateNote(awayMs: Long): String = "Player: back after ${awayMs / 1000} s of standby, opened again"

    enum class Resume { NONE, PREPARE, RECONNECT_LIVE }

    /** What to do when the activity is resumed. Live without archive reconnects like after a network error. */
    fun onResume(released: Boolean, live: Boolean, archive: Boolean): Resume = when {
        !released -> Resume.NONE
        live && !archive -> Resume.RECONNECT_LIVE
        else -> Resume.PREPARE
    }

    /** Diagnostics lines (Settings > Diagnostics), text only. */
    fun releasedNote(): String = "Player: decoder released after ${DELAY_MS / 1000} s in the background"

    fun resumeNote(r: Resume): String = when (r) {
        Resume.NONE -> "Player: back from the background"
        Resume.PREPARE -> "Player: back from the background, prepared again"
        Resume.RECONNECT_LIVE -> "Player: back from the background, live channel reconnected"
    }
}

/** T-704: the times of leaving for [BackgroundReleaseLogic.awayMs]. [elapsed] counts the sleep of the device, [awake] does not. Main thread only. */
class AwayClock(private val elapsed: () -> Long, private val awake: () -> Long) {
    private var stoppedAt = 0L
    private var gap = -1L
    fun paused() { gap = elapsed() - awake() }
    fun stopped() { stoppedAt = elapsed() }
    /** Back in front: the time away; the next stay away starts from zero. */
    fun back(): Long {
        val away = BackgroundReleaseLogic.awayMs(stoppedAt, elapsed(), if (gap >= 0L) elapsed() - awake() - gap else 0L)
        stoppedAt = 0L; gap = -1L
        return away
    }
}
