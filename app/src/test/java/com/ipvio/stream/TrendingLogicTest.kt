package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrendingLogicTest {
    private val day = 24L * 60 * 60 * 1000

    private val list = Trends(
        listOf(TrendTitle(listOf("zipwire"), 2026), TrendTitle(listOf("dune", "dunepartone"), 2021)),
        listOf(TrendTitle(listOf("theoffice"), null))
    )

    private fun same(a: Trends, b: Trends) { assertEquals(a.movies, b.movies); assertEquals(a.series, b.series) }

    @Test
    fun storedListIsReadBackInTheSameOrder() {
        val (at, t) = TrendingLogic.decode(TrendingLogic.encode(1234L, "fr-FR", list), "fr-FR")!!
        assertEquals(1234L, at)
        same(list, t)
    }

    @Test
    fun damagedOtherVersionOrOtherLanguageIsNotUsed() {
        assertNull(TrendingLogic.decode("", "fr-FR"))
        assertNull("the list of the version before had no order", TrendingLogic.decode("trending-v1\t1\ndune\n", "fr-FR"))
        assertNull(TrendingLogic.decode("trending-v2\tabc\tfr-FR\nm\t2021\tdune\n", "fr-FR"))
        assertNull(TrendingLogic.decode("trending-v2\t5\tfr-FR\n", "fr-FR"))
        assertNull(TrendingLogic.decode("trending-v2\t5\tde-DE\nm\t2021\tdune\n", "fr-FR"))
        assertNull(TrendingLogic.decode("dune\nzipwire\n", "fr-FR"))
    }

    @Test
    fun aListIsUsedForTwoDaysAndFetchedAgainAfterSixHours() {
        val now = 100 * day
        assertTrue(TrendingLogic.usable(now - 1 * day, now))
        assertFalse(TrendingLogic.usable(now - 3 * day, now))
        assertFalse(TrendingLogic.usable(0, now))
        assertFalse(TrendingLogic.needsRefresh(now - 60_000, now))
        assertTrue(TrendingLogic.needsRefresh(now - 7 * 60 * 60 * 1000, now))
    }

    @Test
    fun aClockSetBackStillUsesTheListButFetchesItAgain() {
        val now = 100 * day
        assertTrue(TrendingLogic.usable(now + day, now))
        assertTrue(TrendingLogic.needsRefresh(now + day, now))
    }

    @Test
    fun theBigPictureStaysWhileAllItsTitlesAreStillCandidates() {
        assertEquals(listOf("a", "b"), TrendingLogic.keepHero(listOf("a", "b"), listOf("x", "b", "a", "c")))
        assertEquals(emptyList<String>(), TrendingLogic.keepHero(listOf("a", "b"), listOf("a", "c")))
        assertEquals(emptyList<String>(), TrendingLogic.keepHero(emptyList(), listOf("a")))
    }

    @Test
    fun aShortSlideshowIsKeptSoTheCallerCanFillItUp() {
        val kept = TrendingLogic.keepHero(listOf("a"), listOf("x", "a", "y", "z"))
        assertEquals(listOf("a"), kept)
        assertTrue(kept.size < TrendingLogic.HERO_MAX)
    }

    @Test
    fun picturesOfAnotherTabAreNotKept() {
        assertEquals(emptyList<String>(), TrendingLogic.keepHero(listOf("a"), listOf("a"), sameTab = false))
    }

    @Test
    fun aPartialFileWithACutLastTitleStillDecodes() {
        val d = TrendingLogic.decode("trending-v2\t9\tfr-FR\nm\t2021\tdune\ns\t\tzipw", "fr-FR")!!.second
        assertEquals(listOf("dune"), d.movies.flatMap { it.names })
        assertEquals(listOf("zipw"), d.series.flatMap { it.names })
    }

    @Test
    fun quickPickTakesFirstTitlesWithPictureInOrder() {
        val withPic = setOf("b", "d", "e")
        assertEquals(listOf("b", "d", "e"), TrendingLogic.quickPick(listOf("a", "b", "c", "d", "e")) { it in withPic })
    }

    @Test
    fun quickPickStopsAtMaxAndIsEmptyWithoutPictures() {
        val many = (1..20).map { "t$it" }
        assertEquals(TrendingLogic.HERO_MAX, TrendingLogic.quickPick(many) { true }.size)
        assertEquals(listOf("t1", "t2"), TrendingLogic.quickPick(many, 2) { true })
        assertEquals(emptyList<String>(), TrendingLogic.quickPick(many) { false })
    }

    @Test
    fun quickPickMatchesWhatKeepHeroKeepsWhenTheFullListArrives() {
        // the picture drawn from the cached rows stays when the full list holds the same titles
        val seed = TrendingLogic.quickPick(listOf("a", "b", "c")) { it != "b" }
        assertEquals(seed, TrendingLogic.keepHero(seed, listOf("x", "a", "b", "c"), sameTab = true))
    }
}
