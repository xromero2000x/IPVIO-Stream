package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-646: a movie whose data still arrives is not stuck; a server that cannot jump is recognised. */
class StallDataLogicTest {
    /** The watchdog of the player: a look every 5 seconds, [bytes] = received until that second. Returns the times of its reconnects. */
    private fun reconnects(untilS: Int, bytes: (Int) -> Long): List<Int> {
        val watch = DataWatch(); var since = -1; var tries = 0; val out = ArrayList<Int>()
        for (s in 0..untilS step 5) {
            val flowing = watch.arrived(bytes(s))
            if (since < 0 || flowing) { since = s; continue }
            if (PlayerRecoveryLogic.onStall(false, (s - since) * 1000L, tries, 2) == PlayerRecoveryLogic.Stall.RECONNECT) { tries++; since = s; out += s }
        }
        return out
    }

    @Test
    fun slowDataIsNeverCutOff() = assertEquals(emptyList<Int>(), reconnects(600) { it * 20_000L })

    @Test
    fun withoutDataTheReconnectsStayAsBefore() = assertEquals(listOf(35, 70), reconnects(600) { 0L })

    @Test
    fun aTrickleIsADeadLine() = assertEquals(listOf(35, 70), reconnects(600) { it * 100L })

    @Test
    fun theTimeStartsWhenTheDataStops() = assertEquals(135, reconnects(600) { minOf(it, 100) * 100_000L }.first())

    @Test
    fun theFirstLookAndALowerCountAreNoProgress() {
        val w = DataWatch()
        assertFalse(w.arrived(5_000_000L))
        assertFalse(w.arrived(0L))
        assertTrue(w.arrived(StallDataLogic.MIN_BYTES))
        assertFalse(w.arrived(StallDataLogic.MIN_BYTES * 2 - 1))
    }

    @Test
    fun aServerThatSendsFromTheStartShowsHowFarItIs() {
        val c = TransferCount(); val movie = Any()
        c.open(movie, 200, 1_000L)
        assertEquals(0, c.skipPercent())
        c.add(movie, 550)
        assertEquals(55, c.skipPercent())
        c.add(movie, 449)
        assertEquals(99, c.skipPercent())
        c.add(movie, 1)
        assertNull(c.skipPercent())
        assertTrue(c.fromStart)
        assertEquals(1_000L, c.total)
    }

    @Test
    fun aServerThatJumpsAndTheStartOfAFileShowNothing() {
        val c = TransferCount()
        c.open(Any(), 200, 0L)
        assertNull(c.skipPercent())
        assertEquals(200, c.code)
        assertFalse(c.fromStart)
        c.open(Any(), 206, 5_000L)
        assertNull(c.skipPercent())
        assertEquals(206, c.code)
        assertFalse(c.fromStart)
        assertEquals(2, c.opens)
    }

    @Test
    fun otherConnectionsDoNotCountForTheWay() {
        val c = TransferCount(); val movie = Any(); val subtitles = Any()
        c.open(movie, 200, 1_000L)
        c.open(subtitles, 200, 0L)
        c.add(subtitles, 500); c.close(subtitles)
        assertEquals(0, c.skipPercent())
        assertEquals(500L, c.total)
        c.close(movie)
        assertNull(c.skipPercent())
    }

    @Test
    fun percentStaysBetweenZeroAndNinetyNine() {
        assertEquals(0, StallDataLogic.percent(10, 0))
        assertEquals(0, StallDataLogic.percent(-5, 100))
        assertEquals(99, StallDataLogic.percent(200, 100))
        assertEquals(50, StallDataLogic.percent(20_000_000_000L, 40_000_000_000L))
    }

    @Test
    fun theDiagnosticsLineSaysWhatTheServerDid() {
        assertEquals("Jump: HTTP 206, 1500 KB, picture after 3 s", StallDataLogic.jumpLine(206, false, 1_500_000, 3_200))
        assertEquals("Jump: HTTP 200 (the server sends the file from the start), 54000 KB, picture after 55 s", StallDataLogic.jumpLine(200, true, 54_000_000, 55_000))
    }
}
