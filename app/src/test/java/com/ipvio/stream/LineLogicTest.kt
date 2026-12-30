package com.ipvio.stream

import com.ipvio.stream.LineLogic.Memory
import com.ipvio.stream.ReserveWatch.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LineLogicTest {
    private val day = 20_816L

    /** A player that is fed [rate] (seconds of film per second) and holds at most [room] seconds. The verdicts with their second. */
    private fun play(seconds: Int, start: Double = 3.0, room: Double = 1e9, speed: Double = 1.0, live: Boolean = false, rate: (Int) -> Double): List<Pair<Int, Verdict>> {
        val w = ReserveWatch().apply { opened() }
        var ahead = start; var plays = true; var full = false
        val out = ArrayList<Pair<Int, Verdict>>()
        for (s in 0 until seconds) {
            if (ahead >= room) full = true else if (ahead < room / 2) full = false
            if (!full) ahead += rate(s) else Unit
            if (plays) { ahead -= speed; if (ahead <= 0) { ahead = 0.0; plays = false } } else if (ahead >= 4) plays = true
            val v = w.look(10_000L + s * 1_000L, (ahead * 1000).toLong(), plays, !full, speed.toFloat(), live)
            if (v != Verdict.NONE) out += s to v
        }
        return out
    }

    @Test fun aLineThatIsTooSlowIsNoticedOnce_beforeOrAtTheFirstStop() {
        val live = play(60) { 0.94 }
        assertEquals(listOf(Verdict.STEADY), live.map { it.second })
        val movie = play(120, start = 10.0) { 0.75 }
        assertEquals(Verdict.STEADY, movie.first().second)
        assertTrue("before it stops at 40 s: $movie", movie.first().first < 40)
    }

    @Test fun aStopSoonAfterTheStartCounts() {
        assertEquals(listOf(Verdict.STEADY), play(40, start = 5.0) { 0.8 }.map { it.second })
        assertTrue("too early to tell", play(12, start = 3.0) { 0.7 }.isEmpty())
    }

    @Test fun whatIsNoSlowLine() {
        assertTrue("a channel at its own speed", play(1_800) { 1.0 }.isEmpty())
        assertTrue("a channel with little loaded ahead", play(1_800, start = 0.8) { 1.0 }.isEmpty())
        assertTrue("a channel that comes in lumps of six seconds", play(1_800, start = 7.0) { if (it % 6 == 0) 6.0 else 0.0 }.isEmpty())
        assertTrue("short gaps", play(1_800) { val s = it % 200; if (s < 5) 0.0 else if (s < 15) 1.6 else 1.0 }.isEmpty())
        assertTrue("one long gap", play(600) { if (it in 100..140) 0.0 else 1.05 }.isEmpty())
        assertTrue("a movie that is full pauses loading", play(1_800, start = 1.0, room = 20.0) { 1.8 }.isEmpty())
    }

    @Test fun aLineThatFailsAgainAndAgainCountsAtTheThirdTimeWithinTenMinutes() {
        // 14 seconds of much less every two minutes
        val r = play(900, start = 8.0) { val s = it % 120; if (s < 14) 0.4 else 1.03 }
        assertEquals(Verdict.AGAIN, r.first().second)
        assertTrue("third time: $r", r.first().first in 240..280)
        assertTrue("every six minutes is not often", play(3_600, start = 8.0) { val s = it % 360; if (s < 14) 0.4 else 1.03 }.isEmpty())
    }

    // T-720

    @Test fun aChannelWhosePictureNeverStopsIsLeftAlone() {
        // two or three seconds of picture at a time and little loaded ahead: each of these changed the version within a minute before
        for (lump in 2..3) for (start in listOf(3.0, 3.4, 4.0)) {
            val feed: (Int) -> Double = { if (it % lump == 0) lump.toDouble() else 0.0 }
            assertTrue("lumps of $lump s, $start s ahead", play(3_600, start = start, live = true, rate = feed).isEmpty())
        }
        // eight seconds of half the data every three minutes: nobody sees it
        assertTrue(play(3_600, start = 6.0, live = true) { val s = it % 180; if (s < 8) 0.5 else if (s < 20) 1.4 else 1.0 }.isEmpty())
        assertTrue("slightly too slow, before the first stop", play(45, start = 4.0, live = true) { 0.94 }.isEmpty())
    }

    @Test fun aChannelThatStopsAgainAndAgainGetsHelp() {
        val slow = play(120, start = 4.0, live = true) { 0.7 }
        assertEquals("$slow", Verdict.STEADY, slow.first().second)
        assertTrue("not at the first stop, but at the second: $slow", slow.first().first in 20..60)
        // a line that jumps up and down: slow for 12 of 30 seconds, a stop each time
        val again = play(300, start = 4.0, live = true) { val s = it % 30; if (s < 12) 0.4 else 1.12 }
        assertTrue("$again", again.isNotEmpty() && again.first().first in 35..80)
    }

    @Test fun rareStopsAndGapsOfTheServerChangeNoChannel() {
        assertTrue("a stop every five minutes", play(3_600, start = 4.0, live = true) { val s = it % 300; if (s < 12) 0.4 else 1.1 }.isEmpty())
        assertTrue("nothing at all for eight seconds, three times in two minutes", play(600, start = 4.0, live = true) { val s = it % 40; if (s < 8) 0.0 else 1.25 }.isEmpty())
    }

    @Test fun aMovieThatLoadsMuchFasterShowsPlenty_alsoAtDoubleSpeed() {
        assertEquals(Verdict.PLENTY, play(400, start = 1.0, room = 30.0) { 8.0 }.first().second)
        assertTrue(play(600, start = 1.0, room = 30.0, speed = 2.0) { 4.0 }.isEmpty())
        assertEquals("too slow for double speed", Verdict.STEADY, play(120, start = 10.0, speed = 2.0) { 1.5 }.first().second)
    }

    @Test fun afterAJumpOrAPauseTheReserveHasToBeFilledAgain() {
        val w = ReserveWatch()
        for (i in 0..5) w.look(1_000L + i * 1_000, 5_000, true, true, 1f)
        w.restart()
        for (i in 6..40) assertEquals(Verdict.NONE, w.look(1_000L + i * 1_000, 500, true, true, 1f))
    }

    @Test fun theLimitNeedsASecondTitle() {
        val a = LineLogic.tooSlow(Memory(), 2, 1, day)
        assertEquals(0, a.cap)
        assertEquals("the same title says nothing new", 0, LineLogic.tooSlow(a, 2, 1, day).cap)
        assertEquals(2, LineLogic.tooSlow(a, 2, 2, day + 1).cap)
        assertEquals("two days later it starts anew", 0, LineLogic.tooSlow(a, 2, 2, day + 2).cap)
        val low = LineLogic.tooSlow(a, 1, 1, day)
        assertEquals("what both titles agree on", 2, LineLogic.tooSlow(low, 2, 2, day).cap)
        assertEquals(1, LineLogic.tooSlow(LineLogic.tooSlow(low, 2, 2, day), 1, 2, day).cap)
        assertEquals("nothing smaller than SD", Memory(), LineLogic.tooSlow(Memory(), 0, 1, day))
    }

    @Test fun aLargerVersionIsTriedTheNextDay_thenAfterLongerPauses() {
        var m = Memory(cap = 2, until = day + 1)
        assertEquals(m, LineLogic.daily(m, day))
        val pauses = ArrayList<Long>()
        var d = day + 1
        repeat(5) {
            m = LineLogic.daily(m, d)
            assertEquals(3, m.cap)
            m = LineLogic.tooSlow(m, 2, 7, d)   // one title is enough now
            assertEquals(2, m.cap)
            pauses += m.until - d
            d = m.until
        }
        assertEquals(listOf(2L, 4L, 8L, 8L, 8L), pauses)
    }

    @Test fun aBetterLineGetsItsQualityBack() {
        var m = Memory(cap = 1, until = day, pause = 8)
        for (i in 0..12) m = LineLogic.daily(m, day + i)
        assertEquals(0, m.cap)
        assertEquals(1, m.pause)
        assertEquals("a movie lifts it at once", 3, LineLogic.plenty(Memory(cap = 2, until = day + 8), 2).cap)
        assertEquals("a smaller one proves nothing", 2, LineLogic.plenty(Memory(cap = 2), 1).cap)
        assertEquals(0, LineLogic.plenty(Memory(), 3).cap)
    }

    @Test fun aWrongClockNeitherLiftsNorLocksTheLimit() {
        val m = Memory(cap = 2, until = day)
        assertEquals("1970", m, LineLogic.daily(m, 3))
        assertEquals("stored with a clock far ahead", 3, LineLogic.daily(Memory(cap = 2, until = day + 9_000), day).cap)
    }

    @Test fun theSetting() {
        assertEquals(listOf(0, 3, 2, 1), listOf(0, 3, 2, 1).map { LineLogic.limit(LineLogic.AUTO, it) })
        assertEquals(listOf(2, 2, 2, 1), listOf(0, 3, 2, 1).map { LineLogic.limit(LineLogic.SLOW, it) })
        assertEquals(listOf(0, 0), listOf(0, 1).map { LineLogic.limit(LineLogic.FAST, it) })
        assertEquals(listOf(false, true, true, false), (0..3).map { LineLogic.slow(it) })
        assertEquals(3, LineLogic.movieCap(QualityLogic.AUTO, 3, 0))
        assertEquals(2, LineLogic.movieCap(QualityLogic.AUTO, 3, 2))
        assertEquals("the highest by hand stays", 4, LineLogic.movieCap(QualityLogic.HIGHEST, 4, 2))
        assertEquals(LiveVersionLogic.HD, LineLogic.liveCap(QualityLogic.AUTO, LiveVersionLogic.FULL_HD, 2))
        assertEquals(LiveVersionLogic.NO_LIMIT, LineLogic.liveCap(QualityLogic.AUTO, LiveVersionLogic.NO_LIMIT, 0))
        assertEquals(listOf(4, 4, 3, 2, 1, 1), listOf(8, 7, 5, 4, 3, 2).map { LineLogic.ofLive(it) })
    }

    @Test fun upAndDownOpenTheVersionsThatFit() {
        fun ch(id: String, title: String) = Item(id = id, kind = Kind.LIVE, title = title, year = null, url = "http://x/$id", group = "FR", logo = null, lang = "FR")
        val all = listOf(ch("1", "FR: TF1 FHD"), ch("2", "FR: TF1 HD"), ch("3", "FR: M6 FHD"), ch("4", "FR: ARTE HD"), ch("5", "FR: ARTE SD"))
        val rows = listOf(all[0], all[2], all[3])
        assertEquals(listOf("2", "3", "4"), LineLogic.refit(rows, all, LiveVersionLogic.HD).map { it.id })
        assertTrue("nothing to change", LineLogic.refit(rows, all, LiveVersionLogic.FULL_HD) === rows)
        assertEquals(listOf("2", "3"), LineLogic.refit(listOf(all[0], all[1], all[2]), all, LiveVersionLogic.HD).map { it.id })
    }

    @Test fun textsAreTranslated_andDiagnosticsNamesNothing() {
        I18nCore.load(DictT678)
        for (t in listOf("Internetverbindung", LINE_HELP, LINE_LEARNED, LINE_TOO_SLOW)) for (l in 1..15) assertFalse("$l $t", I18nCore.translate(t, l) == t)
        I18nCore.load(DictT720)
        for (l in 1..15) assertFalse("$l", I18nCore.translate(LINE_SMALLER, l) == LINE_SMALLER)
        assertEquals("Line: data arrives slower than it is played (steady), rank 3 to 2", LineLogic.line(true, 3, 2))
        assertEquals("Line: data arrives slower than it is played (again and again), rank 3, no smaller version", LineLogic.line(false, 3, 0))
    }
}
