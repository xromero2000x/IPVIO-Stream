package com.ipvio.stream

import com.ipvio.stream.DownloadSpaceLogic.Stop
import com.ipvio.stream.DownloadSpaceLogic.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-703: a download never fills the storage. */
class DownloadSpaceLogicTest {
    private val gb = 1024L * 1024 * 1024
    private fun ask(size: Double, free: Double, reserved: Double = 0.0, card: Boolean = false) =
        DownloadSpaceLogic.room(listOf((size * gb).toLong()), 1, (free * gb).toLong(), (reserved * gb).toLong(), card)

    @Test fun theAnswerDependsOnWhatStaysFree() {
        assertEquals(Verdict.FITS, ask(1.8, 5.2).verdict)
        assertEquals(Verdict.TIGHT, ask(3.0, 4.2).verdict)
        assertEquals(Verdict.TOO_BIG, ask(6.0, 4.0).verdict)
        assertEquals(Verdict.TOO_BIG, ask(3.5, 4.0).verdict)   // it would fit, but nothing would be left for the app
        assertEquals(gb, ask(3.0, 4.0).left)
        assertEquals(Verdict.TIGHT, ask(3.0, 4.0).verdict)
    }

    @Test fun waitingDownloadsCount() {
        assertEquals(Verdict.FITS, ask(2.0, 5.0).verdict)
        val r = ask(2.0, 5.0, reserved = 2.5)
        assertEquals(Verdict.TOO_BIG, r.verdict); assertTrue(r.waiting)
    }

    @Test fun aCardMayBeFilledFurther() {
        assertEquals(Verdict.FITS, ask(3.5, 4.0, card = true).verdict)
        assertEquals(Verdict.TOO_BIG, ask(4.0, 4.0, card = true).verdict)
    }

    @Test fun anUnknownSizeIsSaidAndNeedsTheReserve() {
        assertEquals(Verdict.UNKNOWN, DownloadSpaceLogic.room(emptyList(), 1, 4 * gb, 0, false).verdict)
        assertEquals(Verdict.TOO_BIG, DownloadSpaceLogic.room(emptyList(), 1, gb / 2, 0, false).verdict)
        assertEquals(0L, DownloadSpaceLogic.size(5_000, "video/mp4"))
        assertEquals(0L, DownloadSpaceLogic.size(5 * gb, "text/html; charset=utf-8"))
        assertEquals(0L, DownloadSpaceLogic.size(-1, null))
        assertEquals(5 * gb, DownloadSpaceLogic.size(5 * gb, null))
    }

    @Test fun aSeasonIsEstimatedFromThreeEpisodes() {
        assertEquals(listOf(0, 5, 9), DownloadSpaceLogic.toAsk(10))
        assertEquals(listOf(0, 1), DownloadSpaceLogic.toAsk(2))
        val r = DownloadSpaceLogic.room(listOf(gb, 2 * gb, 3 * gb), 10, 40 * gb, 0, false)
        assertEquals(20 * gb, r.need); assertEquals(2 * gb, r.each); assertTrue(r.estimated)
        val all = DownloadSpaceLogic.room(listOf(gb, 2 * gb), 2, 40 * gb, 0, false)
        assertEquals(3 * gb, all.need); assertFalse(all.estimated)
    }

    @Test fun whileItLoadsTheReserveIsGuarded() {
        assertEquals(Stop.NO, DownloadSpaceLogic.stop(4 * gb, 3 * gb, 0, false))
        assertEquals(Stop.TOO_BIG, DownloadSpaceLogic.stop(4 * gb, 6 * gb, 0, false))
        assertEquals(Stop.NO, DownloadSpaceLogic.stop(gb, 6 * gb, 6 * gb, false))
        // let in with exactly the reserve, then the pictures of the app take 200 MB
        assertEquals(Stop.NO, DownloadSpaceLogic.stop(2 * gb - 200 * 1024 * 1024, 3 * gb, 2 * gb, false))
        assertEquals(Stop.NO, DownloadSpaceLogic.stop(gb, -1, 5 * gb, false))
        assertEquals(Stop.FULL, DownloadSpaceLogic.stop(gb - 1, -1, 5 * gb, false))
        assertEquals(Stop.NO, DownloadSpaceLogic.stop(0, -1, 0, false))
        assertEquals(Stop.NO, DownloadSpaceLogic.stop(gb / 2, -1, 0, card = true))
    }

    @Test fun whatIsStillToCome() {
        assertEquals(2 * gb, DownloadSpaceLogic.rest(3 * gb, 0, gb))
        assertEquals(gb, DownloadSpaceLogic.rest(-1, 2 * gb, gb))
        assertEquals(0L, DownloadSpaceLogic.rest(-1, 0, gb))
    }
}
