package com.ipvio.stream

/**
 * T-680: how long the player waits for the next press before it jumps in a movie, an episode or catch-up. Every jump outside of
 * what is already loaded costs a connection to the provider, so presses that belong together become one jump. OK jumps at once.
 */
object SeekSettleLogic {
    /** The place is already loaded: no connection, nothing to save. */
    const val LOADED_MS = 450L
    /** One press: hardly later than before. */
    const val FIRST_MS = 700L
    /** The viewer is on the way to a place, or the jump before still loads. */
    const val SERIES_MS = 1_100L
    /** After the last press OK confirms the place instead of pausing. */
    const val CONFIRM_MS = SERIES_MS + 1_050L

    fun waitMs(presses: Int, targetMs: Long, posMs: Long, bufferedMs: Long, loading: Boolean): Long = when {
        targetMs in posMs..bufferedMs && !loading -> LOADED_MS
        presses > 1 || loading -> SERIES_MS
        else -> FIRST_MS
    }
}
