package com.ipvio.stream

import com.ipvio.stream.FilmRateMachine.Known
import com.ipvio.stream.FrameRateModeLogic.DMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-706: movies at the rate of the film, with a display and a clock made for the test. */
class FilmRateLogicTest {
    private val full = listOf(60f, 50f, 24f)

    private class Box(rates: List<Float>, val follows: Boolean = true, var disk: Known = Known()) : FilmRateMachine.Screen {
        val list = rates.mapIndexed { i, r -> DMode(i + 1, 1920, 1080, r) }
        var cur = list[0]; var clock = 0L; var black = 0; var held = false; var blackWhilePlaying = 0
        private val jobs = LinkedHashMap<String, Pair<Long, () -> Unit>>()
        override fun current() = cur
        override fun modes() = list
        override fun ask(id: Int) {
            if (!follows) return
            val m = if (id == 0) list[0] else list.first { it.id == id }
            if (m != cur) { black++; if (playing) blackWhilePlaying++; cur = m }
        }
        override fun hold(on: Boolean) { held = on }
        override fun load() = disk
        override fun save(k: Known) { disk = k }
        override fun note(line: String) {}
        override fun later(key: String, ms: Long, run: () -> Unit) { jobs.remove(key); jobs[key] = clock + ms to run }
        override fun cancel(key: String) { jobs.remove(key) }
        fun pass(ms: Long) {
            val end = clock + ms
            while (true) { val j = jobs.entries.filter { it.value.first <= end }.minByOrNull { it.value.first } ?: break; clock = j.value.first; jobs.remove(j.key); j.value.second() }
            clock = end
        }
        var playing = false
        var m = FilmRateMachine(this)
        /** Loads a title, waits as long as the machine wants, watches it for [ms]; the wait in ms comes back. */
        fun watch(fps: Float, ms: Long): Long {
            playing = false; m.opened(); pass(400); if (fps > 0f) m.tell(fps, false)
            val t = clock; while (held && clock - t < 10_000) pass(50)
            val waited = clock - t
            playing = true; m.playing(); pass(ms); return waited
        }
        fun close() { playing = false; m.closed() }
        val hz get() = cur.refresh
    }

    @Test fun aFilmGetsItsRateBeforeItStarts() {
        val b = Box(full)
        val waited = b.watch(23.976f, 200_000)
        assertEquals(24f, b.hz); assertEquals(1, b.black); assertEquals(0, b.blackWhilePlaying)
        assertTrue("waited $waited", waited in 500..2_000)
        assertTrue(b.disk.ok)
        b.close(); assertEquals(60f, b.hz)
    }

    @Test fun episodesInARowChangeNothing() {
        val b = Box(full)
        repeat(5) { b.watch(24f, 300_000) }
        assertEquals(1, b.black); assertEquals(0, b.blackWhilePlaying)
    }

    @Test fun aTitleWith25PicturesGets50Hz() { val b = Box(full); b.watch(25f, 60_000); assertEquals(50f, b.hz) }

    @Test fun theExactModeWinsAndAMultipleWillDo() {
        assertEquals(23.976f, Box(listOf(60f, 24f, 23.976f)).also { it.watch(24f, 1_000) }.hz)
        assertEquals(120f, Box(listOf(60f, 120f)).also { it.watch(24f, 1_000) }.hz)
    }

    @Test fun withoutAFittingModeNothingHappensAndNothingWaits() {
        for ((rates, fps) in listOf(listOf(60f) to 24f, listOf(60f, 50f) to 24f, full to 30f, full to 60f, full to 0f, listOf(50f, 24f) to 25f, listOf(24f, 60f) to 24f)) {
            val b = Box(rates)
            assertEquals(0L, b.watch(fps, 200_000)); b.close()
            assertEquals(0, b.black)
        }
    }

    @Test fun nothingChangesOnceTheTitlePlays() {
        val b = Box(full); b.m.opened(); b.pass(400); b.playing = true; b.m.playing(); b.m.tell(24f, true); b.pass(10_000)
        assertEquals(0, b.black); assertFalse(b.held)
    }

    @Test fun theNextTitleWithAnotherRateGetsTheUsualModeWhileItLoads() {
        val b = Box(full); b.watch(24f, 300_000); b.watch(30f, 10_000)
        assertEquals(60f, b.hz); assertEquals(0, b.blackWhilePlaying); assertFalse(b.held)
    }

    @Test fun aTvThatStaysBlackIsLeftAloneAfterTwoTries() {
        val b = Box(full)
        repeat(2) { b.watch(24f, 10_000); b.close(); assertEquals(60f, b.hz) }
        b.black = 0; b.watch(24f, 10_000); assertEquals(0, b.black)
        b.m.forget(); b.watch(24f, 10_000); assertEquals(1, b.black)
    }

    @Test fun aPulledPlugInTheFirstTryCounts() {
        val b = Box(full); b.watch(24f, 5_000); assertTrue(b.disk.trial)
        val c = Box(full, disk = b.disk); c.watch(24f, 1_000)
        assertEquals(1, c.disk.bad)
    }

    @Test fun aDeviceThatDoesNotFollowIsAskedTwiceAndTheTitleStarts() {
        val b = Box(full, follows = false)
        repeat(2) { val w = b.watch(24f, 5_000); assertTrue("$w", w <= FilmRateLogic.FOLLOW_MS + 100); b.close() }
        assertEquals(2, b.disk.missed)
        assertEquals(0L, b.watch(24f, 5_000))
    }

    @Test fun otherAppsGetTheUsualModeAndTheTitleItsOwnAgain() {
        val b = Box(full); b.watch(24f, 300_000)
        b.playing = false; b.m.stopped(); assertEquals(60f, b.hz)
        b.m.back(); b.pass(3_000); assertEquals(24f, b.hz); assertFalse(b.held)
        b.m.stopped(); b.m.closed(); b.m.back(); assertEquals(60f, b.hz)
    }

    /** Times as an MKV file has them: whole milliseconds, in the order of the decoder. */
    private fun file(fps: Double, from: Double = 0.0): LongArray {
        val t = LongArray(28) { Math.round((from + it / fps) * 1000) * 1000 }
        val order = listOf(0) + (0..5).flatMap { g -> listOf(4, 2, 1, 3).map { g * 4 + it } }
        return LongArray(FilmRateLogic.PICTURES) { t[order[it]] }
    }

    @Test fun theRateIsReadFromTheFirstPictures() {
        for (from in listOf(0.0, 0.7, 3141.59)) for ((fps, want) in listOf(24000 / 1001.0 to 23.976f, 24.0 to 23.976f, 25.0 to 25f, 50.0 to 25f, 30000 / 1001.0 to 0f, 30.0 to 0f, 60.0 to 0f))
            assertEquals("$fps from $from", want, FilmRateLogic.want(FilmRateLogic.measure(file(fps, from))))
        assertEquals(0f, FilmRateLogic.measure(LongArray(10)))
        assertEquals(0f, FilmRateLogic.measure(LongArray(FilmRateLogic.PICTURES)))
    }

    @Test fun theWaitAlwaysEndsByItself() {
        var t = 1_000L; val s = FilmRateSwitch { t }; var told = 0f
        assertFalse(s.holding(0))
        s.onRate = { told = it }
        s.look(); s.found(24f); assertEquals(0f, told); assertFalse(s.holding(0))   // a channel: switched off
        s.on = true; assertTrue(s.holding(1_000_000)); assertFalse(s.holding(FilmRateLogic.LOOK_US))
        s.found(24f); assertEquals(24f, told); assertTrue(s.holding(9_000_000))
        t += FilmRateLogic.DECIDE_MS; assertFalse(s.holding(0))
        s.look(); assertTrue(s.holding(0)); t += FilmRateLogic.LOOK_MAX_MS; assertFalse(s.holding(0))
        s.hold(FilmRateLogic.HOLD_MAX_MS); assertTrue(s.holding(9_000_000)); s.hold(0); assertFalse(s.holding(0))
    }
}
