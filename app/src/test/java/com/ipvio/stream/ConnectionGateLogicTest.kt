package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** T-648: refused connections and repeated jumps in movies and episodes. */
class ConnectionGateLogicTest {
    private val url = "http://host.example:80/movie/u/p/1.mp4"

    /** Opens the header and the film, plays until [until] and closes for a jump. */
    private fun playing(until: Long = 60_000L) = ConnectionGate().apply { title("a", url); opened(0); closed(until) }

    @Test
    fun aTitleThatNeverAnsweredIsReportedAtOnce() {
        val g = ConnectionGate(); g.title("a", url)
        for (code in listOf(401, 403, 429, 458, 509)) assertFalse(g.retry(code, 0))
        assertFalse(g.exhausted); assertEquals(0L, g.pauseMs(0))
    }

    @Test
    fun aRefusalWhilePlayingIsWaitedOut() {
        val g = playing(); var now = 60_000L
        for (wait in listOf(3_000L, 5_000L, 8_000L, 12_000L, 30_000L)) {
            assertTrue(g.retry(403, now)); assertEquals(wait, g.pauseMs(now))
            assertEquals(GateWait((wait / 1000).toInt(), true), g.waiting(now)); now += wait
            assertNull(g.waiting(now)); g.waited()
        }
        assertFalse(g.exhausted); assertFalse(g.retry(403, now)); assertTrue(g.exhausted)
        assertFalse("no second round behind it", g.retry(403, now))
        g.title("a", url)   // "Try again"
        assertFalse(g.exhausted); assertTrue(g.retry(403, now))
    }

    @Test
    fun otherErrorsAreNotTouched() {
        val g = playing()
        for (code in listOf(400, 404, 410, 416, 500, 503)) assertFalse(g.retry(code, 60_000))
    }

    @Test
    fun thePauseThatHelpedIsKept() {
        val g = playing()
        g.retry(403, 60_000); assertEquals(3_000L, g.opened(63_000)); g.ready()
        assertEquals(0L, g.opened(63_000)); g.closed(100_000)
        assertEquals(3_000L, g.pauseMs(100_000)); assertEquals(GateWait(3, false), g.waiting(100_000))
        assertEquals(1_000L, g.pauseMs(102_000)); assertEquals(0L, g.pauseMs(110_000))
        g.title("b", "http://host.example:80/series/u/p/2.mkv"); assertEquals("next episode", 3_000L, g.pauseMs(100_000))
        g.title("c", "http://other.example/movie/u/p/3.mkv"); assertEquals("other provider", 0L, g.pauseMs(100_000))
    }

    @Test
    fun theLearnedPauseHasALimit() {
        val g = playing(); g.retry(403, 60_000); assertEquals(30_000L, g.opened(200_000))
    }

    @Test
    fun aJumpDuringThePauseKeepsTheRestOfIt() {
        val g = playing(); g.retry(403, 60_000); g.pauseMs(60_000); g.waited()
        assertEquals(1_000L, g.pauseMs(62_000))
        g.ready(); assertEquals("a picture from the buffer changes nothing", 1_000L, g.pauseMs(62_000))
    }

    @Test
    fun refusalsHoursApartDoNotAddUp() {
        val g = playing(); var now = 60_000L
        repeat(20) { assertTrue(g.retry(429, now)); now += 3_000; g.opened(now); now += 600_000; g.closed(now) }
    }

    @Test
    fun onlyTheFileOfTheTitleIsCovered() {
        val g = ConnectionGate(); assertFalse(g.covers(url)); g.title("a", url)
        assertTrue(g.covers(url)); assertTrue("backup server", g.covers("https://backup.example/movie/u/p/1.mp4"))
        assertFalse(g.covers("http://host.example:80/movie/u/p/1.srt"))
        g.title(null, url); assertFalse("Live TV", g.covers(url))
    }

    /** T-724: the server refused once; later it only closes connections that rest. */
    @Test
    fun aConnectionThatEndsByItself_isReplacedAtOnce_aJumpStillWaits() {
        val g = ConnectionGate(); g.title("m", "http://h/movie/1.mp4"); g.opened(0); g.closed(10_000)
        assertTrue(g.retry(458, 10_000)); assertEquals(12_000L, g.opened(22_000))
        g.closed(60_000, byItself = true); assertEquals(0L, g.pauseMs(60_000))
        assertTrue("refused after all", g.retry(458, 60_100)); assertEquals(3_000L, g.pauseMs(60_100)); g.opened(63_100)
        g.closed(90_000); assertEquals("the viewer jumped", 12_000L, g.pauseMs(90_000))
    }

    @Test
    fun aDeadServerEndsAfterAMinuteOverAllJumps() {
        val q = QuietLimit(); q.alive(0)
        assertFalse("one wait keeps the old rule", q.over(500_000))
        for (t in 5_000L until 60_000L step 5_000L) { q.jump(t, false); assertFalse(q.over(t)) }
        assertTrue(q.over(60_000))
        q.jump(70_000, true); assertFalse(q.over(99_000)); assertTrue(q.over(100_000))
        q.alive(100_000); assertFalse(q.over(200_000))
    }

    @Test
    fun theLoadingSignCountsDown() {
        val s = LoadSign(); s.begin(LoadSignLogic.Wait.JUMP, 0, 0)
        assertEquals(LoadLook(LoadLook.Phase.REFUSED, silentS = 8), s.look(9_000, 0, null, null, GateWait(8, true)))
        assertEquals(LoadLook(LoadLook.Phase.PAUSE, silentS = 3), s.look(12_000, 0, null, null, GateWait(3, false)))
        assertEquals("the pause is no silence", LoadLook.Phase.CONNECTING, s.look(15_000, 0, null, null).phase)
    }

    @Before
    fun load() = Lang.registerDictionaries()

    @Test
    fun theTextsExistInEveryLanguage() {
        for (key in listOf(GATE_REFUSED, GATE_PAUSE)) for (code in I18nCore.CODES - "de") {
            val t = I18nCore.translate(key, I18nCore.CODES.indexOf(code))
            assertTrue("$code $key", t != key && t.contains("%1"))
        }
    }
}
