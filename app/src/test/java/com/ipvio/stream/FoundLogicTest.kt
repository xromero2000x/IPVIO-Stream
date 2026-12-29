package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-687: titles in the search of Movies and Series > Categories. */
class FoundLogicTest {
    private fun best(text: String, vararg names: String) = FoundLogic.best(names.toList(), text) { it }

    @Test fun theBestHitStandsFirst() =
        assertEquals(listOf("Up", "Upgrade", "Coup d'état", "Group", "Ip Man"), best("up", "Upgrade", "Coup d'état", "Up", "Group", "Ip Man"))

    @Test fun accentsCaseAndPunctuationDoNotMatter() {
        assertEquals("Amélie", best("AMELIE", "Le monde d'Amélie", "Amélie").first())
        assertEquals("Spider-Man", best("spider man", "The Amazing Spider-Man", "Spider-Man").first())
    }

    @Test fun equalHitsKeepTheOrderOfThePlaylist() = assertEquals(listOf("Rocky II", "Rocky", "Rocky III").sortedBy { it != "Rocky" }, best("rocky", "Rocky II", "Rocky", "Rocky III"))

    @Test fun aTextWithoutLettersChangesNothing() {
        val l = listOf("B", "A")
        assertSame(l, FoundLogic.best(l, "--") { it })
    }

    @Test fun typingOnEndsTheSort() {
        var asked = 0
        val r = runCatching { FoundLogic.best((1..2_000).map { "Film $it" }, "film", { if (++asked == 3) error("stop") }) { it } }
        assertTrue(r.isFailure); assertEquals(3, asked)
    }

    @Test fun titlesAreWantedFromTwoCharactersInMoviesAndSeriesOnly() {
        assertTrue(FoundLogic.wanted(true, true, " up "))
        assertFalse(FoundLogic.wanted(true, true, " u "))
        assertFalse(FoundLogic.wanted(true, false, "up"))
        assertFalse(FoundLogic.wanted(false, true, "up"))   // category page of a hub
    }

    @Test fun bothRowsAlwaysStandAtTheirPlace() {
        assertEquals(listOf(FoundLogic.MOVIES to listOf(1), FoundLogic.SERIES to emptyList()), FoundLogic.rows(false, listOf(1), emptyList()))
        assertEquals(listOf(FoundLogic.SERIES, FoundLogic.MOVIES), FoundLogic.rows(true, listOf(1), listOf(2)).map { it.first })
        assertTrue(isTopEntry(FoundLogic.MOVIES) && isTopEntry(FoundLogic.SERIES))
    }
}
