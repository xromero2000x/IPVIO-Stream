package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Test

/** T-680: presses that belong together are one jump. */
class SeekSettleLogicTest {
    /** Presses with [gap] ms between them, 10 s each, far outside of what is loaded: the number of jumps. */
    private fun jumps(presses: Int, gap: Long): Int {
        var n = 0; var made = 0
        for (i in 1..presses) {
            n++
            val wait = SeekSettleLogic.waitMs(n, 600_000L + i * 10_000L, 60_000L, 70_000L, made > 0)
            if (gap >= wait || i == presses) { made++; n = 0 }
        }
        return made
    }

    @Test fun pressesWithPausesAreOneJump() {
        assertEquals(1, jumps(20, 300)); assertEquals(1, jumps(20, 500)); assertEquals(1, jumps(20, 650))
        assertEquals("the first one goes alone, the rest is one", 2, jumps(20, 1_000))
        assertEquals("each one meant for itself", 5, jumps(5, 3_000))
    }

    @Test fun aSinglePressIsQuick() {
        assertEquals(SeekSettleLogic.FIRST_MS, SeekSettleLogic.waitMs(1, 90_000, 60_000, 70_000, false))
        assertEquals(SeekSettleLogic.FIRST_MS, SeekSettleLogic.waitMs(1, 50_000, 60_000, 70_000, false))
    }

    @Test fun whatIsLoadedNeedsNoWaiting() {
        assertEquals(SeekSettleLogic.LOADED_MS, SeekSettleLogic.waitMs(3, 69_000, 60_000, 70_000, false))
        assertEquals(SeekSettleLogic.SERIES_MS, SeekSettleLogic.waitMs(1, 69_000, 60_000, 70_000, true))
    }
}
