package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** T-721: how much of a movie is loaded ahead and waited for. */
class FilmReserveLogicTest {
    private val mb = 1024L * 1024
    private var state = FilmPatience.State(true)
    private var now = 100_000L
    private val p = FilmPatience({ state }, { now })
    private val start = LoadSignLogic.Wait.START
    private val refill = LoadSignLogic.Wait.REFILL

    /** A film of 100 minutes that needs 1,000 bytes per ms; [ahead] ms on the storage, arriving [margin] times as fast. */
    private fun film(ahead: Long, margin: Double?, known: Long = 20_000, recent: Double? = margin, end: Boolean = false, full: Boolean = false) {
        state = FilmPatience.State(true, ahead * 1_000, 6_000_000_000L, margin?.times(1_000), known, end, full, recent?.times(1_000)); p.place(0, 6_000_000)
    }

    @Test fun theReserveLeavesRoomOnTheDevice() {
        assertEquals("plenty of room", FilmReserveLogic.MAX, FilmReserveLogic.limit(0, 5_000 * mb))
        assertEquals("half of what is free", 1_504 * mb, FilmReserveLogic.limit(0, 3_010 * mb)); assertEquals("the same while it grows", 1_504 * mb, FilmReserveLogic.limit(1_000 * mb, 2_010 * mb))
        assertEquals("as before with 1 GB", 608 * mb, FilmReserveLogic.limit(0, 1_024 * mb))
        assertEquals(listOf(8L, 12L, 76L, 128L), listOf(64L, 96L, 608L, 2_048L).map { FilmReserveLogic.back(it * mb) / mb })
        assertEquals("a part", 96 * mb, FilmReserveLogic.limit(0, 500 * mb))
        assertEquals("what it holds counts as free", 96 * mb, FilmReserveLogic.limit(96 * mb, 404 * mb))
        assertEquals("too little", 0L, FilmReserveLogic.limit(0, 450 * mb)); assertEquals(0L, FilmReserveLogic.limit(0, 0))
    }

    @Test fun aSlowLineStartsWithMore() {
        assertEquals(15_000L, FilmReserveLogic.startMs(null)); assertEquals(15_000L, FilmReserveLogic.startMs(3.0)); assertEquals(15_000L, FilmReserveLogic.startMs(1.5))
        assertEquals(37_500L, FilmReserveLogic.startMs(1.25)); assertEquals(60_000L, FilmReserveLogic.startMs(0.7))
        assertEquals(listOf(15_000L, 30_000L, 60_000L, 60_000L), (1..4).map { FilmReserveLogic.refillMs(it, 3.0) })
        assertEquals(listOf(30_000L, 60_000L, 120_000L), (1..3).map { FilmReserveLogic.refillMs(it, 0.9) })
    }

    @Test fun theStartCountsMemoryAndStorage() {
        film(9_000, 5.0); assertFalse(p.enough(start, 5_000, false)); film(10_000, 5.0); assertTrue(p.enough(start, 5_000, false))
        film(30_000, 1.0); assertFalse("a tight line", p.enough(start, 5_000, false)); film(55_000, 1.0); assertTrue(p.enough(start, 5_000, false))
        film(0, 1.0, end = true); assertTrue("the end of the film is there", p.enough(start, 900, false))
    }

    @Test fun aFullMemoryEndsTheWaitOnlyWithoutTheStorage() {
        film(1_000, 5.0); assertFalse(p.enough(start, 6_000, true)); film(1_000, 5.0, full = true); assertTrue(p.enough(start, 6_000, true))
        state = FilmPatience.State(false); assertTrue(p.enough(start, 6_000, true)); assertFalse(p.enough(start, 6_000, false)); assertTrue(p.enough(start, 15_000, false))
    }

    @Test fun nobodyWaitsForEver() {
        film(15_000, 0.5); assertFalse(p.enough(start, 0, false)); now += FilmReserveLogic.PATIENCE_MS; assertTrue(p.enough(start, 0, false))
        p.plays(); assertFalse("the next wait has its own time", p.enough(start, 0, false))
    }

    @Test fun everyStopIsCountedOnce() {
        p.stopped(5); p.stopped(5); assertEquals(1, p.stops); p.stopped(9); assertEquals(2, p.stops)
        film(50_000, 0.9); assertFalse(p.enough(refill, 5_000, false)); p.opened(); assertEquals(0, p.stops)
    }

    @Test fun aSlowServerIsAskedAboutAfterAWhile() {
        film(5_000, 0.9); assertFalse(p.enough(start, 0, false)); assertNull("too early", p.tooSlow(0)); now += FilmPatience.ASK_MS
        assertEquals("594 s of film at 0.9, at most 9 minutes are offered", 9, p.tooSlow(0))
        film(5_000, 0.97); assertNull("nearly enough", p.tooSlow(0)); film(5_000, 0.9, known = 5_000); assertNull("not sure yet", p.tooSlow(0))
        film(5_000, 0.6, recent = 3.0); assertNull("it only took long to answer", p.tooSlow(0)); film(5_000, 0.6, recent = 0.9); assertEquals(9, p.tooSlow(0))
        film(5_000, null); assertNull(p.tooSlow(0)); film(660_000, 0.9); assertNull("enough is there", p.tooSlow(0))
    }

    @Test fun theChoiceOfTheViewerCounts() {
        film(20_000, 0.9); p.choice = SlowChoice.NOW; assertTrue(p.enough(start, 3_000, false)); assertFalse("a stop still loads 10 s", p.also { film(2_000, 0.9) }.enough(refill, 3_000, false))
        p.choice = SlowChoice.AHEAD; film(500_000, 0.9); assertFalse(p.enough(start, 3_000, false)); film(660_000, 0.9); assertTrue(p.enough(start, 3_000, false))
        p.plays(); film(100_000, 0.9); assertFalse(p.enough(start, 0, false)); now += FilmReserveLogic.PATIENCE_MS; assertFalse("chosen: longer", p.enough(start, 0, false))
        now += FilmReserveLogic.CHOSEN_MS; assertTrue(p.enough(start, 0, false))
    }

    @Test fun thePercentageIsReal() {
        film(0, 5.0); assertNull(p.percent(start, 0, 0.0)); film(5_000, 5.0); assertEquals(50, p.percent(start, 2_500, 0.9))
        state = FilmPatience.State(false); assertEquals("memory alone", 90, p.percent(start, 2_500, 0.9)); assertEquals(99, p.percent(start, 60_000, 0.0))
    }

    @Test fun theArrivingSpeedForgetsTheStart() {
        val r = ArrivalRate(); r.add(1_000, 100_000); assertNull(r.rate()); r.add(1_000, 100_000); assertEquals(100.0, r.rate()!!, 0.1)
        repeat(60) { r.add(1_000, 500_000) }; assertEquals(500.0, r.rate()!!, 0.1); assertEquals(500.0, r.recent()!!, 0.1); assertTrue(r.knownMs in 30_000L..31_000L)
        repeat(15) { r.add(1_000, 0) }; assertEquals("a gap counts", 250.0, r.rate()!!, 10.0)
        repeat(5) { r.add(1_000, 900_000) }; assertEquals("the last seconds alone", 900.0, r.recent()!!, 0.1); assertTrue(r.rate()!! < 500.0)
    }

    @Test fun theButtonsOfTheQuestion() {
        val c = PlayerRecoveryLogic.Choice.entries.associateBy { it.name }
        assertEquals(listOf(c["AHEAD"], c["NOW"], c["SOURCE"], c["DOWNLOAD"]), PlayerRecoveryLogic.slowChoices(2, true))
        assertEquals(listOf(c["AHEAD"], c["NOW"]), PlayerRecoveryLogic.slowChoices(1, false))
    }

    @Test fun theDiagnosticsLineNamesNothing() =
        assertEquals("Reserve: movie needs 8.0 Mbit/s, 24.5 arrived, up to 598 s ahead, 3 connections, 2 drops hidden, 0 stops", FilmReserveLogic.line(8.0, 24.5, 598_200, 3, 2, 0))

    @Test fun theTechnicalInfoShowsTheStorageToo() { assertEquals(TechText.secs(1_000), TechText.buffer(1_000, 0)); assertEquals(TechText.secs(1_000) + " + 245 s", TechText.buffer(1_000, 245_300)) }

    /** T-726 */
    @Test fun theLoadingSlowsDownBeforeTheReserveIsFull() {
        val limit = 2_048 * mb
        assertEquals("a light film", 4_000.0, FilmReserveLogic.speed(475.0, 100 * mb, limit), 0.1); assertEquals(8_000.0, FilmReserveLogic.speed(2_000.0, 100 * mb, limit), 0.1)
        assertEquals("as fast as it is played", 2_000.0, FilmReserveLogic.speed(2_000.0, (2_048L - 128 - 32) * mb, limit), 0.1)
        assertEquals("a pause of the viewer: slowly to the end", 500.0, FilmReserveLogic.speed(2_000.0, 1_920 * mb, limit), 0.1)
        assertEquals("a small reserve uses all of its room", 8_000.0, FilmReserveLogic.speed(2_000.0, 90 * mb, 96 * mb), 0.1)
        assertTrue(FilmReserveLogic.line(8.0, 20.0, 1_000, 1, 0, 0, 120, 40).endsWith("0 stops, storage: longest write 120 ms, read 40 ms"))
    }

    /** T-725 */
    @Test fun theTechnicalInfoSaysHowTheStorageStands() {
        assertNull(ReserveText.line(Triple(ReserveLook.NONE, 0L, 0L)))
        for (code in I18nCore.CODES - "de") for (key in listOf(STORE_ON, STORE_SPACE, STORE_SILENT, STORE_SETTING)) {
            val t = I18nCore.translate(key, I18nCore.CODES.indexOf(code)); assertTrue("$code $key", t != key); for (n in listOf("%1", "%2")) assertEquals(code, n in key, n in t)
        }
        for (l in ReserveLook.entries - ReserveLook.NONE) assertFalse('%' in ReserveText.line(Triple(l, 100 * mb, 900 * mb))!!)
    }

    @Before fun load() = Lang.registerDictionaries()

    @Test fun theTextsExistInEveryLanguage() {
        for (key in listOf(SLOW_SERVER, SLOW_HELPS, SLOW_AHEAD, SLOW_NOW, SLOW_DOWNLOAD, RESERVE_ON, RESERVE_HELP)) for (code in I18nCore.CODES - "de") {
            val t = I18nCore.translate(key, I18nCore.CODES.indexOf(code))
            assertNotNull(t); assertTrue("$code $key", t != key); if (key == SLOW_HELPS) assertTrue(code, t.contains("%1"))
        }
    }
}
