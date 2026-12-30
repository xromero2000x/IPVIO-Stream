package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-715: the viewer's languages first on Home and in a window that is too small for every title. */
class LangFirstLogicTest {
    private fun movie(i: Int, lang: String, added: Long) = Item("m$i", Kind.MOVIE, "Movie $i", 2000, "http://h/movie/u/p/$i.mp4", null, "G", lang = lang, added = added)
    private val min = CatalogModeLogic.MIN_PER_KIND
    private fun window(first: Set<String>) = CatalogModeLogic.Window(1_000L, emptySet(), first = first)

    @Test
    fun rowIsLimitedOnlyWithEnoughTitles() {
        assertEquals(setOf("fr"), LangFirstLogic.limit(listOf("fr"), mapOf("fr" to 40, "en" to 9), 40))
        assertEquals(emptySet<String>(), LangFirstLogic.limit(listOf("fr"), mapOf("fr" to 39, "en" to 900), 40))
        assertEquals(setOf("fr", "en"), LangFirstLogic.limit(listOf("fr", "en"), mapOf("fr" to 30, "en" to 10), 40))
        assertEquals(emptySet<String>(), LangFirstLogic.limit(emptyList(), mapOf("fr" to 40), 40))
    }

    @Test
    fun listKeepsItsOrderAndFallsBackToAll() {
        val l = listOf("fr1", "en1", "fr2", "es1")
        assertEquals(listOf("fr1", "fr2"), LangFirstLogic.only(l, listOf("fr"), 2) { it.take(2) })
        assertSame(l, LangFirstLogic.only(l, listOf("fr"), 3) { it.take(2) })
        assertSame(l, LangFirstLogic.only(l, listOf("de"), 1) { it.take(2) })
    }

    /** Older titles of the own language stay before newer ones of others; the others keep a quarter, the newest of them. */
    @Test
    fun windowPrefersTheOwnLanguage() {
        for (ownFirst in listOf(true, false)) {
            val own = (0 until min * 2).map { movie(it, "fr", 1L + it) }
            val others = (0 until min * 2).map { movie(100_000 + it, "en", 1_000_000L + it) }
            val w = window(setOf("fr"))
            (if (ownFirst) own + others else others + own).forEach { w.offer(it) }
            val kept = w.items()
            assertEquals(min, kept.size)
            val en = kept.filter { it.lang == "en" }
            assertTrue("${en.size}", en.size in min / 4 - 1..min / 4 + 1)
            assertTrue(en.all { it.added >= 1_000_000L + min * 2 - en.size })
            val fr = kept.filter { it.lang == "fr" }
            assertTrue(fr.all { it.added > min * 2 - fr.size })
            assertEquals(min * 3, w.dropped)
        }
    }

    @Test
    fun othersFillWhatTheOwnLanguageLeavesFree() {
        val w = window(setOf("fr"))
        (0 until min * 2).forEach { w.offer(movie(it, if (it % 100 == 0) "fr" else "en", 1L + it)) }
        val kept = w.items()
        assertEquals(min, kept.size)
        assertEquals(min * 2 / 100, kept.count { it.lang == "fr" })
    }

    /** A list without a title in the own language gets the same window as before. */
    @Test
    fun windowWithoutOwnTitlesIsUnchanged() {
        val all = (0 until min * 2).map { movie(it, if (it % 3 == 0) "es" else "en", (it * 7919L) % 5000) }
        val a = window(setOf("fr")); val b = window(emptySet())
        all.forEach { a.offer(it); b.offer(it) }
        assertEquals(b.items().map { it.id }, a.items().map { it.id })
    }

    /** The window read from the database holds the same titles as the one of the parse. */
    @Test
    fun rowsAndItemsGiveTheSameWindow() {
        val langs = listOf("fr", "en", "es")
        val all = (0 until min * 3).map { movie(it, langs[it * 31 % 3], (it * 7919L) % 5000) }
        val a = window(setOf("fr")); val b = CatalogModeLogic.Window(1_000L, emptySet())
        all.forEachIndexed { n, it -> a.offer(it); b.offerRow(n + 1L, it.kind, it.added, 0, false, NewReleaseLogic.rank(it.lang, setOf("fr"), false)) }
        val row = all.withIndex().associate { it.value.id to it.index + 1L }
        assertEquals(a.items().map { row[it.id] }, b.rows().toList())
        assertTrue(a.shrink())
        assertTrue(a.items().count { it.lang == "fr" } > a.kept / 2)
        assertTrue(a.dropVod())
        assertEquals(0, a.kept)
    }

    @Test
    fun windowSqlAsksForTheLanguage() {
        assertTrue(CatalogModeLogic.windowSql(0).contains("e.n, 0, i.grp FROM"))
        assertTrue(CatalogModeLogic.windowSql(2, 1).contains("CASE WHEN i.lang IN (?) THEN 2 WHEN i.lang = 'en' THEN 1 ELSE 0 END, i.grp FROM"))
        assertEquals(3, CatalogModeLogic.windowSql(2, 1).count { it == '?' })
    }

    @Test
    fun firstLoadOnSlowCoresIsSmall() {
        assertTrue(CatalogModeLogic.smallFirstLoad(null, slowCores = true))
        assertFalse(CatalogModeLogic.smallFirstLoad(50_000, slowCores = true))
        assertFalse(CatalogModeLogic.smallFirstLoad(null, slowCores = false))
    }

    /** T-713: a list nobody chose languages for is not read again when it did not change. */
    @Test
    fun noLanguageChoiceIsNoQuestionInTheDatabaseMode() {
        assertFalse(ListSignatureLogic.questionOpen(asked = false, unchosen = true, database = true))
        assertTrue(ListSignatureLogic.questionOpen(asked = true, unchosen = false, database = true))
        assertTrue(ListSignatureLogic.questionOpen(asked = false, unchosen = true, database = false))
        assertFalse(ListSignatureLogic.questionOpen(asked = false, unchosen = false, database = false))
    }
}
