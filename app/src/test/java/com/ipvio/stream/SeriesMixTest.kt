package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** T-638: one card is one show: whole names, remakes and VF / VOSTFR in lists with episode lines and in Xtream lists. */
class SeriesMixTest {
    private var n = 0
    private fun ep(name: String, s: Int, e: Int, group: String = "FR | SERIES") =
        "#EXTINF:-1 tvg-name=\"$name S0$s E0$e\" group-title=\"$group\",$name S0$s E0$e\nhttp://h/series/u/p/${++n}.mkv"
    private fun stub(name: String, group: String = "FR | SERIES") =
        XtreamLogic.lazyEntry(XtreamLogic.Acct("http://h", "u", "p"), XtreamLogic.Series("${++n}", XtreamLogic.name(name), null, group))
    private fun parse(vararg l: String) = M3uParser.parse("#EXTM3U\n" + l.joinToString("\n")).filter { it.kind == Kind.SERIES }
    private fun Item.urls() = episodes.flatMap { e -> e.variants.map { it.url }.ifEmpty { listOf(e.url) } }.size

    @Test fun showsWithTheSameEndOfTheNameAreNotMixed() {
        val s = parse(ep("FR ★ Paul, la série", 1, 1), ep("FR ★ Super Noël, la série", 1, 1), ep("FR ★ Paul, la série", 1, 2))
        assertEquals(listOf("FR ★ Paul‚ la série", "FR ★ Super Noël‚ la série"), s.map { it.title })
        assertEquals(listOf(2, 1), s.map { it.episodes.size })
        assertEquals("s_fr ★ paul‚ la série", s[0].id)
    }

    @Test fun aListAndTheXtreamApiGiveTheSameId() {
        assertEquals(parse(ep("Diane, la reine", 1, 1))[0].id, parse(stub("Diane, la reine"))[0].id)
        assertEquals(parse(ep("Diane, la reine", 1, 1))[0].title, parse(stub("Diane, la reine"))[0].title)
    }

    @Test fun aCommaInTheEpisodeTitleIsNotAName() {
        val s = parse("#EXTINF:-1 group-title=\"X\",Dark S01E02 - Hello, World\nhttp://h/series/u/p/9.mkv")
        assertEquals("s_dark", s[0].id)
        assertEquals(1 to 2, s[0].episodes[0].let { it.season to it.num })
    }

    @Test fun aCommaInTheCategoryChangesNothing() {
        assertEquals("s_dark", parse(ep("Dark", 1, 1, "Series, new"))[0].id)
    }

    @Test fun aRemakeIsItsOwnCardInEveryOrder() {
        val a = arrayOf(ep("Charmed", 1, 1), ep("Charmed", 1, 2)); val b = arrayOf(ep("Charmed [2018]", 1, 1))
        for (l in listOf(a + b, b + a)) {
            val s = parse(*l)
            assertEquals(listOf("s_charmed", "s_charmed~2018"), s.map { it.id })
            assertEquals(listOf(null, 2018), s.map { it.year })
            assertEquals(listOf(2, 1), s.map { it.urls() })
        }
    }

    @Test fun aRemakeIsItsOwnCardInAnXtreamCategory() {
        for (l in listOf(arrayOf(stub("Charmed"), stub("Charmed [2018]")), arrayOf(stub("Charmed [2018]"), stub("Charmed")))) {
            val s = parse(*l)
            assertEquals(listOf("s_charmed", "s_charmed~2018"), s.map { it.id })
            assertEquals(listOf(1, 1), s.map { XtreamLogic.lazyParts(it).size })
        }
    }

    @Test fun aCountryIsShownInTheTitle() {
        assertEquals(listOf("Sirens", "Sirens (US)"), parse(ep("Sirens (US)", 1, 1), ep("Sirens", 1, 1)).map { it.title })
    }

    @Test fun aYearPerSeasonStaysOneSeries() {
        val s = parse(ep("The Crown", 1, 1), ep("The Crown (2017)", 2, 1), ep("The Crown (2019)", 3, 1))
        assertEquals(1, s.size)
        assertEquals(3, s[0].episodes.size)
        assertNull(s[0].year)
    }

    @Test fun dubbedAndSubtitledAreTwoCards() {
        val vf = ep("Naruto", 1, 1, "FR | ANIME [VF]"); val vo = ep("Naruto", 1, 1, "FR | ANIME [VOSTFR]")
        for (l in listOf(arrayOf(vf, vo), arrayOf(vo, vf))) {
            val s = parse(*l)
            assertEquals(listOf("s_naruto", "s_naruto~vf"), s.map { it.id })
            assertEquals(listOf("Naruto (VOSTFR)", "Naruto (VF)"), s.map { it.title })
            assertEquals(listOf("FR | ANIME [VOSTFR]", "FR | ANIME [VF]"), s.map { it.group })
            assertEquals(listOf(1, 1), s.map { it.urls() })
        }
    }

    @Test fun theVersionCanStandInTheName() {
        assertEquals(listOf("Fire Force (VOSTFR)", "Fire Force (VF)"), parse(ep("Fire Force [VF]", 1, 1), ep("Fire Force [VOSTFR]", 1, 1)).map { it.title })
    }

    @Test fun subtitledIsNotMixedWithAnUntaggedSeries() {
        val s = parse(ep("Cowboy Bebop", 1, 1, "VOSTFR"), ep("Cowboy Bebop", 1, 1, "NETFLIX"))
        assertEquals(listOf("s_cowboy bebop", "s_cowboy bebop~vostfr"), s.map { it.id })
        assertEquals(listOf("Cowboy Bebop", "Cowboy Bebop (VOSTFR)"), s.map { it.title })
    }

    @Test fun dubbedOrSubtitledAloneKeepsNameAndId() {
        for (g in listOf("ANIME [VF]", "ANIME [VOSTFR]")) assertEquals(listOf("s_naruto" to "Naruto"), parse(ep("Naruto", 1, 1, g)).map { it.id to it.title })
        // unmarked and dubbed entries that complete each other are one card
        assertEquals(1, parse(ep("Naruto", 1, 1, "ANIME [VF]"), ep("Naruto", 1, 2, "KIDS")).size)
    }

    @Test fun anUnmarkedShowWithTheSameEpisodesIsNotTheDubbedOne() {
        // "One Piece [4K]" is the film series, "One Piece [VF]" the anime
        val s = parse(ep("One Piece [4K]", 1, 1), ep("One Piece [VF]", 1, 1), ep("One Piece [1999]", 1, 1, "ANIME [VOSTFR]"))
        assertEquals(listOf("One Piece", "One Piece (VF)", "One Piece (VOSTFR)"), s.map { it.title })
        assertEquals(listOf("s_one piece", "s_one piece~vf", "s_one piece~1999"), s.map { it.id })
        assertEquals(listOf(1, 1, 1), s.map { it.urls() })
    }

    @Test fun theWholeNameIsTheTitleOfTheLine() {
        val names = listOf("A", "A, B", "A, B, C", "A \"x, y\", B", "\"A, B\"", "")
        for (attrs in listOf("", " group-title=\"X\"", " group-title=\"X, Y\" tvg-name=\"a, b, c\"", " x=\"\" y=\",\"", " broken=\"a")) for (n in names) {
            val l = "#EXTINF:-1$attrs,$n"
            val cut = l.substringAfterLast(',').trim()
            val want = (M3uNameLogic.titleOf(l) ?: cut).let { if (it.indexOf(',') < 0) cut else it.replace(',', '‚') }
            assertEquals(l, want, M3uNameLogic.seriesName(l, cut))
        }
    }

    @Test fun xtreamCategoriesOfBothVersionsSayWhichOneItIs() {
        val s = parse(stub("Naruto", "ANIME [VF]"), stub("Naruto", "ANIME [VOSTFR]"))
        assertEquals(listOf("Naruto (VF)", "Naruto (VOSTFR)"), s.map { it.title })
        assertEquals("s_naruto", s[0].id)
    }

    @Test fun qualitiesAndCategoriesStayOneCard() {
        val s = parse(ep("Dark", 1, 1), ep("Dark [4K]", 1, 1, "SERIES [4K]"), ep("Dark [Multi-Sub]", 1, 1, "NEW"))
        assertEquals(1, s.size)
        assertEquals(3, s[0].urls())
    }

    @Test fun episodesMovedToStorageKeepTheirCard() {
        val l = ArrayList<String>()
        for (e in 1..3000) { l.add(ep("Charmed", 1, e)); l.add(ep("Charmed [2018]", 1, e)) }
        val text = "#EXTM3U\n" + l.joinToString("\n").replace(" E0", " E")
        val ctl = SpillCtl { MemorySpill() }
        var k = 0
        val moved = M3uParser.parseLines(text.lineSequence(), emptySet(), { if (++k == 1) ctl.want = true }, null, true, ctl).items
        assertEquals(true, ctl.moved > 0)
        val plain = M3uParser.parse(text)
        assertEquals(plain.map { it.id to it.episodes.map { e -> e.url } }, moved.map { it.id to it.episodes.map { e -> e.url } })
        assertEquals(listOf(3000, 3000), moved.map { it.urls() })
    }

    @Test fun theSearchIgnoresTheVersion() {
        assertEquals("Naruto", MatchLogic.searchTitle("Naruto (VOSTFR)"))
        assertEquals("Sirens", MatchLogic.searchTitle("Sirens (US) (VF)"))
    }
}
