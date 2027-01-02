package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-741: TMDB's ranking in a playlist. */
class TopLogicTest {
    private val star = "\u2605"
    private fun item(name: String, id: String = name, lang: String = "fr", tv: Boolean = false): Item =
        M3uParser.parse("#EXTM3U\n#EXTINF:-1 tvg-name=\"x\" group-title=\"G\",$name\nhttp://h.example/${if (tv) "series" else "movie"}/u/p/${id.hashCode()}.mp4\n").single().copy(lang = lang)
    private fun t(vararg names: String, year: Int? = null) = TrendTitle(names.map { LibMatch.norm(it) }, year)
    private fun top(list: List<Item>, trend: List<TrendTitle>) = TopLogic.ranked(list, trend, TopLogic.marks(list), listOf("fr", "en"))

    @Test fun theOrderIsTheOneOfTmdbNotOfThePlaylist() {
        val l = listOf("Alpha", "Beta", "Gamma").map { item("FR $star $it 2026 [FR]") }
        assertEquals(listOf(l[2], l[0], l[1]), top(l, listOf(t("Gamma", year = 2026), t("Unknown"), t("Alpha", year = 2026), t("Beta", year = 2026))))
    }

    @Test fun everyWayAProviderWritesATitleIsFound() {
        for (name in listOf("FR $star Alpha Bravo 2026 [FR]", "FR $star Alpha Bravo - 2026 [FR]", "FR $star Alpha Bravo", "FR $star Alpha: Bravo 2026", "Alpha Bravo (2026)", "Alpha Bravo", "FR $star Alpha Bravo 2025 [MULTI]")) {
            val l = listOf(item(name), item("FR $star Other 2020"))
            assertEquals(name, listOf(l[0]), top(l, listOf(t("Alpha Bravo", year = 2026))))
        }
    }

    @Test fun anotherFilmOfTheSameNameIsNotTaken() {
        val old = item("FR $star Alpha 1987 [FR]"); val brackets = item("Alpha (1987)")
        assertTrue(top(listOf(old, brackets), listOf(t("Alpha", year = 2026))).isEmpty())
    }

    @Test fun theOriginalNameCountsToo() {
        val l = listOf(item("FR $star The Alpha 2026"))
        assertEquals(l, top(l, listOf(t("L'Alpha", "The Alpha", year = 2026))))
    }

    @Test fun oneEntryPerTitleInTheViewersLanguage() {
        val en = item("EN $star Alpha 2026", lang = "en"); val fr = item("FR $star Alpha 2026"); val fr2 = item("FR $star Alpha - 2026", id = "b")
        assertEquals(listOf(fr), top(listOf(en, fr, fr2), listOf(t("Alpha", year = 2026))))
        assertEquals(listOf(en), top(listOf(en), listOf(t("Alpha", year = 2026))))
    }

    @Test fun marksAreReadFromTheNames() {
        val l = List(5) { item("FR $star Title $it") } + item("QFR $star Title") + item("FR $star EN $star Title") + item("Plain")
        assertEquals(listOf("", "fr"), TopLogic.marks(l).take(2))
        assertEquals(setOf("", "fr", "qfr", "fren"), TopLogic.marks(l).toSet())
        assertEquals(listOf(""), TopLogic.marks(emptyList()))
    }

    @Test fun theDatabaseIsAskedForAFewThousandKeysAtMost() {
        val marks = TopLogic.marks(List(40) { i -> item("${'A' + i % 26}${'A' + i / 26}X $star Title") })
        assertTrue(marks.size <= 17)
        assertTrue(TopLogic.places(List(60) { t("Title $it", "Name $it", year = 2026) }, marks).size <= 60 * 2 * 17 * 4)
        assertEquals(0, CatalogLogic.byLibsSql(3).count { it == '?' } - 4)
    }

    @Test fun aBigListIsFast() {
        val l = List(40_000) { i -> Item(id = "$i", title = "FR $star Film number $i 20${10 + i % 16}", year = null, logo = null, group = "g", kind = Kind.MOVIE, url = "u") }
        val trend = List(60) { t("Film number ${it * 7}", year = 2010 + it * 7 % 16) }
        val t0 = System.nanoTime()
        val r = top(l, trend)
        assertEquals(60, r.size)
        assertTrue((System.nanoTime() - t0) / 1_000_000 < 3_000)
    }

    @Test fun loadPictureOnlyBeforeTheFirstPictureOfAFilm() {
        fun s(p: String? = "u", live: Boolean = false, arch: Boolean = false, ready: Boolean = false, guide: Boolean = false) = LoadPictureLogic.shows(p, live, arch, ready, guide)
        assertTrue(s())
        for (no in listOf(s(p = null), s(p = ""), s(live = true), s(arch = true), s(ready = true), s(guide = true))) assertFalse(no)
    }

    @Test fun theStartLogoMovesOnceAndOnlyWhenMovementIsAllowed() {
        assertTrue(StartLogoLogic.plays(true, motion = 2, simple = false, systemScale = 1f))
        assertFalse(StartLogoLogic.plays(false, 2, false, 1f))
        assertFalse(StartLogoLogic.plays(true, 0, false, 1f))
        assertFalse(StartLogoLogic.plays(true, 2, true, 1f))
        assertFalse(StartLogoLogic.plays(true, 2, false, 0f))
        assertTrue("the opening is not held up", StartLogo.PULSE_MS + StartLogo.FADE_MS <= 800)
    }
}
