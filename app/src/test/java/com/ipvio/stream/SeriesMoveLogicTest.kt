package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** T-638: favourites and progress of a series with a comma find the id of today. */
class SeriesMoveLogicTest {
    private fun series(id: String, vararg urls: String) =
        Item(id, Kind.SERIES, id.drop(2), null, "", null, "G", urls.mapIndexed { i, u -> Episode(1, i + 1, "", u) })

    @Test fun theOldIdIsTheEndOfTheName() {
        assertEquals("s_la reine", SeriesMoveLogic.oldId("s_fr ★ diane‚ la reine"))
        assertEquals("s_c", SeriesMoveLogic.oldId("s_a‚ b‚ c"))
        assertNull(SeriesMoveLogic.oldId("s_dark"))
        assertNull(SeriesMoveLogic.oldId("s_diane‚"))
        assertNull(SeriesMoveLogic.oldId("m_a‚ b"))
        // split off from another card: the card with the plain id is the heir
        for (x in listOf("~vf", "~2018", "~us", "~g1a2b", "~2018~vostfr")) assertNull(SeriesMoveLogic.oldId("s_diane‚ la reine$x"))
    }

    @Test fun onlyWantedIdsGetHeirs() {
        val ids = listOf("s_paul‚ la série", "s_noël‚ la série", "s_diane‚ la reine", "s_x‚ y", "s_x‚ y")
        assertEquals(mapOf("s_la série" to listOf("s_paul‚ la série", "s_noël‚ la série"), "s_y" to listOf("s_x‚ y")), SeriesMoveLogic.heirs(setOf("s_la série", "s_y", "s_gone"), ids))
    }

    @Test fun theNewIdStandsBehindTheOldOne() {
        val l = listOf("a", "s_old", "b")
        assertEquals(listOf("a", "s_old", "s_new", "b"), SeriesMoveLogic.withNew(l, mapOf("s_old" to "s_new")))
        assertSame(l, SeriesMoveLogic.withNew(l, mapOf("s_else" to "s_new")))
        val both = listOf("s_new", "s_old")
        assertSame(both, SeriesMoveLogic.withNew(both, mapOf("s_old" to "s_new")))
    }

    @Test fun theResumePointIsCopiedWithThePlace() {
        val e = Entry("s_old", "la reine S2E3", "http://h/series/u/p/7.mkv", 60_000, 90_000, 5, 2, 3)
        val out = SeriesMoveLogic.withNewEntries(listOf(e), mapOf("s_old" to ("s_new" to "Diane‚ la reine")))
        assertEquals(listOf(e, e.copy(itemId = "s_new", title = "Diane‚ la reine S2E3")), out)
        val l = listOf(e)
        assertSame(l, SeriesMoveLogic.withNewEntries(l, emptyMap()))
    }

    @Test fun aFullListLosesTheOldIdNotAnotherTitle() {
        val moves = mapOf("o1" to "n1", "o2" to "n2")
        val l = SeriesMoveLogic.withNew(listOf("a", "o1", "b", "o2", "c"), moves)
        assertEquals(listOf("a", "o1", "n1", "b", "n2", "c"), SeriesMoveLogic.fit(l, 6) { it in moves })
        assertEquals(listOf("a", "n1", "b", "n2", "c"), SeriesMoveLogic.fit(l, 5) { it in moves })
        assertEquals(l, SeriesMoveLogic.fit(l, 80) { it in moves })
    }

    @Test fun theAddressTellsWhichShowWasWatched() {
        val a = series("s_paul‚ la série", "http://h/series/u/p/1.mkv", "http://h/series/u/p/2.mkv")
        val b = series("s_noël‚ la série", "http://h/series/u/p/3.mkv")
        assertEquals(b, SeriesMoveLogic.byAddress(listOf(a, b), "http://other/series/x/y/3.mkv|User-Agent=z"))
        assertNull(SeriesMoveLogic.byAddress(listOf(a, b), "http://h/series/u/p/9.mkv"))
        assertNull(SeriesMoveLogic.byAddress(listOf(a, b), ""))
    }
}
