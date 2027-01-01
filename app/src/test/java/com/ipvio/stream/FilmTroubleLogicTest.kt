package com.ipvio.stream

import com.ipvio.stream.FilmTroubleLogic.Fault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-727: damaged and incomplete files, a provider that is away for minutes. */
class FilmTroubleLogicTest {
    private val min = 60_000L

    @Test fun onlyTheFileItselfCountsAsDamaged() {
        assertEquals(Fault.DAMAGED, FilmTroubleLogic.fault(3001, 0, false)); assertEquals(Fault.DAMAGED, FilmTroubleLogic.fault(2000, 0, true))
        assertEquals(Fault.SHORT, FilmTroubleLogic.fault(2004, 416, false)); assertEquals(Fault.SHORT, FilmTroubleLogic.fault(2008, 0, false))
        for (c in listOf(2001, 2002, 2004, 4001, 4003)) assertEquals("$c", Fault.NONE, FilmTroubleLogic.fault(c, if (c == 2004) 503 else 0, true))
        assertEquals(Fault.NONE, FilmTroubleLogic.fault(2000, 0, false)); assertEquals("an error page instead of the film", Fault.NONE, FilmTroubleLogic.fault(3003, 200, false))
    }

    @Test fun aDamagedPlaceIsAskedTwiceThenPassed() {
        val d = DamagedPlace(); fun fail(p: Long) = d.next("a", p, 90 * min, Fault.DAMAGED)
        assertEquals(DamagedPlace.AGAIN, fail(40 * min)); assertEquals("a little further", 40 * min + 200 + 10_000, fail(40 * min + 200))
        assertEquals("still damaged there", 40 * min + 200 + 30_000, fail(40 * min + 10_300)); assertEquals(40 * min + 200 + 60_000, fail(40 * min + 30_200))
        assertEquals(DamagedPlace.LOST, fail(41 * min + 200)); assertEquals("the place that is kept", 40 * min + 200, d.from)
    }

    @Test fun anotherDamagedPlaceStartsAnew() {
        val d = DamagedPlace(); fun fail(p: Long) = d.next("a", p, 90 * min, Fault.DAMAGED)
        fail(40 * min); fail(40 * min); assertEquals(DamagedPlace.AGAIN, fail(50 * min)); assertEquals(50 * min + 10_000, fail(50 * min))
        assertEquals("another title", DamagedPlace.AGAIN, d.next("b", 50 * min + 10_000, 90 * min, Fault.DAMAGED))
    }

    @Test fun aFileThatIsCutIsNotSearchedFurther() {
        val d = DamagedPlace(); d.next("a", 40 * min, 90 * min, Fault.DAMAGED); val to = d.next("a", 40 * min, 90 * min, Fault.DAMAGED)
        assertEquals(DamagedPlace.LOST, d.next("a", to, 90 * min, Fault.SHORT))
        val e = DamagedPlace(); e.next("a", 90 * min - 8_000, 90 * min, Fault.DAMAGED); assertEquals("behind the end", DamagedPlace.LOST, e.next("a", 90 * min - 8_000, 90 * min, Fault.DAMAGED))
    }

    @Test fun anEarlyEndIsOpenedOnceMore() {
        val d = DamagedPlace(); assertTrue(d.reopens("a", 40 * min)); assertFalse(d.reopens("a", 40 * min + 500)); assertTrue("it went on", d.reopens("a", 60 * min)); assertTrue(d.reopens("b", 60 * min))
        d.reset(); assertTrue(d.reopens("b", 60 * min))
        assertTrue(FilmTroubleLogic.missing(40 * min, 90 * min)); assertFalse("a length that is a little wrong", FilmTroubleLogic.missing(80 * min, 90 * min)); assertFalse(FilmTroubleLogic.missing(40 * min, 0))
    }

    @Test fun aLongOutageIsAskedAbout() {
        fun on(code: Int, status: Int, asked: Int = 0) = FilmTroubleLogic.asksOn(code, status, Fault.NONE, asked)
        assertTrue(on(2004, 503)); assertTrue(on(2001, 0)); assertTrue(on(2002, 0, 29)); assertTrue(on(3003, 0)); assertFalse("15 minutes", on(2002, 0, 30))
        for (s in listOf(401, 403, 404, 410, 451, 429, 458, 509)) assertFalse("$s", on(2004, s))
        assertFalse(on(4001, 0)); assertFalse(FilmTroubleLogic.asksOn(3001, 0, Fault.DAMAGED, 0))
    }
}
