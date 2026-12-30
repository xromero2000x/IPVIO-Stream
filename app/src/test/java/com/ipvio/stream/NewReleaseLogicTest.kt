package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-716: new releases first in memory, on Home and in the big picture. */
class NewReleaseLogicTest {
    private val min = CatalogModeLogic.MIN_PER_KIND
    private fun movie(id: String, lang: String, group: String, added: Long) =
        Item(id, Kind.MOVIE, id, 2000, "http://h/movie/u/p/$id.mp4", null, group, lang = lang, added = added)

    @Test
    fun categoriesAreRecognisedByTheirName() {
        for (n in listOf("FR \u272A NOUVEAUTES 2026", "FR \u25C9 SERIES NOUVEAUTES 2027", "Nouveaut\u00E9s", "ES \u272A NUEVO [2026]", "NEW MOVIES", "EN | Latest", "ESTRENOS"))
            assertTrue(n, NewReleaseLogic.isNew(n))
        for (n in listOf("", "FR \u272A FILMS 2025", "NEWS", "New Zealand", "NEW YORK", "Nouvelle Vague", "EN \u272A MULTI-SUB [2025/2026]", "RENEWED"))
            assertFalse(n, NewReleaseLogic.isNew(n))
    }

    @Test
    fun placesInMemory() {
        assertEquals(NewReleaseLogic.OWN_NEW, NewReleaseLogic.rank("fr", setOf("fr"), true))
        assertEquals(NewReleaseLogic.OWN, NewReleaseLogic.rank("fr", setOf("fr"), false))
        assertEquals(NewReleaseLogic.ENGLISH, NewReleaseLogic.rank("en", setOf("fr"), true))
        assertEquals(NewReleaseLogic.REST, NewReleaseLogic.rank("es", setOf("fr"), true))
        assertEquals(NewReleaseLogic.OWN, NewReleaseLogic.rank("en", setOf("en"), false))
        assertEquals(NewReleaseLogic.REST, NewReleaseLogic.rank("en", emptySet(), true))
    }

    /** Old new releases stay before later additions, English before Spanish; both ways to choose the window agree. */
    @Test
    fun windowKeepsNewReleasesAndThenEnglish() {
        val all = ArrayList<Item>()
        for (i in 0 until min) all.add(movie("es$i", "es", "ES NUEVO", 9_000_000L + i))
        for (i in 0 until 500) all.add(movie("new$i", "fr", "FR NOUVEAUTES", 1L + i))
        for (i in 0 until min) all.add(movie("en$i", "en", "EN ACTION", 5_000_000L + i))
        for (i in 0 until min) all.add(movie("fr$i", "fr", "FR ACTION", 1_000_000L + i))
        val a = CatalogModeLogic.Window(1_000L, emptySet(), first = setOf("fr"))
        val b = CatalogModeLogic.Window(1_000L, emptySet())
        all.forEachIndexed { n, i ->
            a.offer(i)
            b.offerRow(n + 1L, i.kind, i.added, 0, false, NewReleaseLogic.rank(i.lang, setOf("fr"), NewReleaseLogic.isNew(i.group)))
        }
        val kept = a.items()
        assertEquals(min, kept.size)
        assertEquals(500, kept.count { it.group == "FR NOUVEAUTES" })
        assertEquals(0, kept.count { it.lang == "es" })
        assertTrue(kept.count { it.lang == "en" } in min / 4 - 1..min / 4 + 1)
        val row = all.withIndex().associate { it.value.id to it.index + 1L }
        assertEquals(kept.map { row[it.id] }, b.rows().toList())
    }

    @Test
    fun rowIsFilledWithEnglishOnly() {
        val l = listOf("en1", "fr1", "es1", "fr2", "en2")
        assertEquals(listOf("fr1", "fr2"), NewReleaseLogic.row(l, listOf("fr"), 2) { it.take(2) })
        assertEquals(listOf("fr1", "fr2", "en1", "en2"), NewReleaseLogic.row(l, listOf("fr"), 9) { it.take(2) })
        assertEquals(emptyList<String>(), NewReleaseLogic.row(listOf("es1"), listOf("fr"), 9) { it.take(2) })
    }

    @Test
    fun bannerAndCategoryOfTheRow() {
        assertEquals(listOf(1, 2), NewReleaseLogic.banner(listOf(1, 2), listOf(3), 2))
        assertEquals(listOf(1, 3), NewReleaseLogic.banner(listOf(1), listOf(3), 2))
        assertEquals("b", NewReleaseLogic.mainCategory(listOf("a", "b", "b")) { it })
        assertNull(NewReleaseLogic.mainCategory(emptyList<String>()) { it })
    }

    /** The new rows stand above "Recently added". */
    @Test
    fun rowsStandAboveRecentlyAdded() {
        val ids = HomeLayout.blocks.map { it.id }
        assertEquals(listOf("relm", "rels", "newm"), ids.subList(ids.indexOf("relm"), ids.indexOf("newm") + 1))
    }
}
