package com.ipvio.stream

import com.ipvio.stream.FrameRateModeLogic.DMode
import com.ipvio.stream.FrameRateModeLogic.Mode
import com.ipvio.stream.LiveRateMachine.Known
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-671: Live TV at 50 Hz by itself, with a display and a clock made for the test. */
class LiveRateLogicTest {
    private val full = listOf(60f, 59.94f, 50f, 30f, 25f, 24f)

    /** [follows] = the device does what the window asks for. */
    private class Box(rates: List<Float>, val follows: Boolean = true, var disk: Known = Known(), system: Int = 1) : LiveRateMachine.Screen {
        var list = rates.mapIndexed { i, r -> DMode(i + 1, 1920, 1080, r) }
        private val home = list[system - 1]
        var cur = home; var clock = 0L; var black = 0; val notes = ArrayList<String>()
        private val jobs = LinkedHashMap<String, Pair<Long, () -> Unit>>()
        override fun current() = cur
        override fun modes() = list
        override fun ask(id: Int) { if (!follows) return; val m = if (id == 0) home else list.first { it.id == id }; if (m != cur) { black++; cur = m } }
        override fun load() = disk
        override fun save(k: Known) { disk = k }
        override fun note(line: String) { notes.add(line) }
        override fun later(key: String, ms: Long, run: () -> Unit) { jobs.remove(key); jobs[key] = clock + ms to run }
        override fun cancel(key: String) { jobs.remove(key) }
        fun pass(ms: Long) {
            val end = clock + ms
            while (true) { val j = jobs.entries.filter { it.value.first <= end }.minByOrNull { it.value.first } ?: break; clock = j.value.first; jobs.remove(j.key); j.value.second() }
            clock = end
        }
        var m = LiveRateMachine(this)
        fun restart() { jobs.clear(); cur = home; m = LiveRateMachine(this) }
        /** Opens or zaps to a channel; its rate is known after half a second. */
        fun watch(fps: Float, ms: Long) { m.opened(true); pass(500); if (fps > 0f) m.rate(fps); pass(ms - 500) }
        val hz get() = cur.refresh
    }

    private fun good(rates: List<Float> = full) = Box(rates).also { it.watch(50f, 25_000); it.watch(50f, 300_000); it.m.stopped(); it.black = 0; assertTrue(it.disk.ok) }

    /** A display on which a channel has been watched: the next one brings the first change. */
    private fun seen() = Box(full).also { it.watch(50f, 25_000); assertEquals(0, it.black) }

    @Test fun thePictureNeverGoesBlackWhileAChannelIsWatched() {
        val r = java.util.Random(5)
        for (first in listOf(Box(full), good())) repeat(300) {
            first.m.opened(true)
            val before = first.black
            first.pass(500); first.m.rate(listOf(25f, 50f, 60f, 29.97f, 24f)[r.nextInt(5)]); first.pass(listOf(2_000L, 12_000L, 40_000L, 400_000L)[r.nextInt(4)])
            assertEquals(before, first.black)
            if (r.nextInt(4) == 0) first.m.closed()
        }
    }

    @Test fun theFirstChangeComesWithTheNextChannelAfterOneThatWasWatched() {
        val b = Box(full)
        b.watch(50f, 10_000); b.m.opened(true); assertEquals("too short", 60f, b.hz)
        b.watch(50f, 3_600_000); assertEquals("not while it is watched", 60f, b.hz)
        b.m.opened(true); assertEquals(50f, b.hz)
        assertFalse(b.disk.ok); assertTrue(b.disk.trial)
        b.pass(180_000); assertTrue(b.disk.ok); assertFalse(b.disk.trial)
        b.m.closed(); assertEquals("stays in the menus", 50f, b.hz)
    }

    @Test fun lookingThroughChannelsIsNoBadSign() {
        val b = Box(full)
        repeat(20) { b.watch(if (it % 2 == 0) 25f else 50f, 8_000); b.m.closed(); b.pass(3_000) }
        assertEquals(0, b.disk.bad); assertEquals(0, b.black)
    }

    @Test fun aBlackTvIsGivenUpAfterTwoTries() {
        val b = seen()
        repeat(2) { b.watch(50f, 20_000); assertEquals(50f, b.hz); b.m.closed(); assertEquals("the picture is back at once", 60f, b.hz) }
        assertEquals(2, b.disk.bad); b.black = 0
        repeat(5) { b.watch(50f, 100_000); b.m.closed(); b.restart() }
        assertEquals(0, b.black)
    }

    @Test fun pullingThePlugDuringTheTryIsABadSign() {
        val b = seen(); b.watch(50f, 20_000); assertTrue(b.disk.trial)
        b.restart(); b.watch(50f, 1_000); assertEquals(1, b.disk.bad)
        b.pass(25_000); b.restart(); b.watch(50f, 60_000)
        assertEquals(2, b.disk.bad); assertEquals(60f, b.hz)
    }

    @Test fun leavingAfterHalfAMinuteIsNoBadSignButTheTryIsRepeated() {
        val b = seen()
        repeat(5) { b.watch(50f, 55_000); assertEquals(50f, b.hz); b.m.closed(); assertEquals(60f, b.hz) }
        assertEquals(0, b.disk.bad); assertFalse(b.disk.ok)
    }

    @Test fun onlyTwoBadSignsInARowCount() {
        val b = seen()
        repeat(4) {
            b.watch(50f, 20_000); b.m.closed(); assertEquals(1, b.disk.bad)
            b.watch(50f, 55_000); b.m.closed(); assertEquals("a picture was seen", 0, b.disk.bad)
        }
        b.watch(50f, 20_000); b.m.closed(); b.watch(50f, 20_000); b.m.closed(); assertEquals(2, b.disk.bad)
        b.watch(50f, 60_000); assertEquals(60f, b.hz)
    }

    @Test fun switchingTheTvOffLaterInTheTryIsNoBadSign() {
        val b = seen(); b.watch(50f, 60_000); b.restart(); b.watch(50f, 30_000)
        assertEquals(0, b.disk.bad); assertEquals(50f, b.hz)
    }

    @Test fun zappingToA60HzChannelDuringTheTryIsNoBadSign() {
        val b = seen(); b.watch(50f, 5_000); assertEquals(50f, b.hz)
        b.watch(60f, 10_000); assertEquals(50f, b.hz); b.m.opened(true); assertEquals(60f, b.hz); assertEquals(0, b.disk.bad); assertFalse(b.disk.trial)
        b.m.closed(); assertEquals(0, b.disk.bad)
    }

    @Test fun zappingDuringTheTryDoesNotEndIt() {
        val b = seen(); b.watch(50f, 30_000)
        repeat(20) { b.watch(25f, 10_000) }
        assertTrue(b.disk.ok); assertEquals(1, b.black)
    }

    @Test fun oneBlackPictureInTheEveningWhateverIsZapped() {
        val b = good()
        for (f in listOf(25f, 50f, 25f, 0f, 50f, 25f, 24f, 50f)) b.watch(f, 20_000)
        repeat(10) { b.m.closed(); b.pass(4_000); b.watch(if (it % 2 == 0) 25f else 50f, 20_000) }
        assertEquals(1, b.black); assertEquals(50f, b.hz)
        b.m.closed(); b.m.stopped(); assertEquals(2, b.black); assertEquals(60f, b.hz)
    }

    @Test fun laterTheChangeComesWhileTheChannelLoads() {
        val b = good(); b.restart()
        b.m.opened(true); assertEquals(50f, b.hz)
    }

    @Test fun filmsAndSeriesGetTheUsualMode() {
        val b = good(); b.watch(50f, 60_000); b.m.closed()
        b.m.opened(false); assertEquals(60f, b.hz)
        b.pass(60_000); assertEquals(2, b.black)
        val fresh = seen(); fresh.watch(50f, 30_000); fresh.m.opened(false); assertEquals(60f, fresh.hz); assertFalse(fresh.disk.trial)
    }

    @Test fun afterAChannelWith60PicturesTheNextOneGets60Hz() {
        val b = good(); b.watch(50f, 20_000)
        b.watch(59.94f, 3_000); b.watch(50f, 20_000); assertEquals("only passed by", 1, b.black)
        b.watch(60f, 20_000); assertEquals("not while it is watched", 1, b.black)
        b.m.closed(); b.m.opened(true); assertEquals(60f, b.hz)
        b.pass(500); b.m.rate(25f); b.pass(10_000); assertEquals(60f, b.hz)
        b.m.opened(true); assertEquals(50f, b.hz)
    }

    @Test fun nothingHappensWithout50HzOrWhenTheDisplayFits() {
        for (r in listOf(listOf(60f), listOf(60f, 59.94f, 24f), listOf(50f, 60f), listOf(100f, 50f))) {
            val b = Box(r); repeat(3) { b.watch(50f, 200_000); b.m.closed() }
            assertEquals(r.toString(), 0, b.black); assertFalse(b.m.ours)
        }
        // 50 Hz only in another size: a change of the size is slow and visible
        val b = Box(listOf(60f)); b.list = b.list + DMode(9, 1280, 720, 50f); b.watch(50f, 200_000); assertEquals(0, b.black)
    }

    @Test fun aDeviceThatDoesNotFollowIsAskedTwice() {
        val b = Box(full, follows = false)
        repeat(6) { b.watch(50f, 60_000); b.m.closed() }
        assertEquals(2, b.disk.missed); assertEquals(0, b.disk.bad); assertFalse(b.m.ours)
        assertEquals(2, b.notes.count { "asked for 50" in it }); assertEquals(2, b.notes.count { "did not follow" in it })
    }

    @Test fun anotherTvStartsAnew() {
        val b = Box(full, disk = Known(LiveRateLogic.tv(Box(listOf(60f, 50f)).list), bad = 2))
        b.watch(50f, 30_000); b.watch(50f, 30_000); assertEquals(50f, b.hz); assertEquals(0, b.disk.bad)
    }

    @Test fun choosingAutomaticAgainForgetsBadSigns() {
        val b = seen(); repeat(2) { b.watch(50f, 20_000); b.m.closed() }
        assertEquals(2, b.disk.bad); b.m.forget(); b.watch(50f, 30_000); b.watch(50f, 10_000); assertEquals(50f, b.hz)
    }

    @Test fun backgroundAndReturn() {
        val b = good(); b.watch(50f, 20_000); b.m.stopped(); assertEquals(60f, b.hz)
        b.m.opened(true); assertEquals(50f, b.hz)
    }

    @Test fun familiesAndModes() {
        assertEquals(LiveRateLogic.Family.EUROPE, LiveRateLogic.family(25f)); assertEquals(LiveRateLogic.Family.EUROPE, LiveRateLogic.family(50f))
        assertEquals(LiveRateLogic.Family.AMERICA, LiveRateLogic.family(29.97f)); assertEquals(LiveRateLogic.Family.OTHER, LiveRateLogic.family(23.976f))
        assertEquals(LiveRateLogic.Family.OTHER, LiveRateLogic.family(0f))
        assertNull(LiveRateLogic.fifty(DMode(1, 1920, 1080, 50f), emptyList()))
        assertEquals("1920x1080@59.94", LiveRateLogic.hz(DMode(1, 1920, 1080, 59.94f)))
    }

    @Test fun onlyOnTvsAndOnlyWhenTheSystemAllowsIt() {
        assertTrue(LiveRateLogic.allowed(Mode.AUTO, mobile = false, systemNever = false))
        assertFalse(LiveRateLogic.allowed(Mode.AUTO, mobile = true, systemNever = false))
        assertFalse(LiveRateLogic.allowed(Mode.AUTO, mobile = false, systemNever = true))
        for (m in listOf(Mode.OFF, Mode.SEAMLESS, Mode.ALWAYS)) assertFalse(LiveRateLogic.allowed(m, mobile = false, systemNever = false))
    }

    @Test fun helpTextIsTranslated() {
        I18nCore.load(DictT671)
        for (l in 1..15) assertTrue(I18nCore.translate(FPS_AUTO_HELP, l) != FPS_AUTO_HELP)
    }
}
