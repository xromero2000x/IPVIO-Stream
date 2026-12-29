package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Test

/** T-640: the text under a poster. */
class PosterCaptionLogicTest {
    private fun of(name: String, year: String? = null) = PosterCaptionLogic.of(name, year).let { it.title to it.line }

    @Test fun markAndYearStandInTheSecondLine() {
        assertEquals("L'innocence" to "FR · 2023", of("FR ★ L'innocence - 2023"))
        assertEquals("The Room" to "EN", of("EN ★The Room"))
        assertEquals("Ick" to "FR · 2024", of("FR ★ Ick - 2025", "2024"))   // the year of the metadata counts
    }

    @Test fun otherNamesStayWhole() {
        assertEquals("Wonder Woman 1984" to "2020", of("Wonder Woman 1984", "2020"))
        assertEquals("WALL★E" to "", of("WALL★E"))
        assertEquals("FR ★" to "", of("FR ★"))
        assertEquals("Dark" to "", of("Dark", ""))
    }

    /** T-681 */
    @Test fun theDetailPageAndTheSearchShowTheNameOnly() {
        fun item(t: String, k: Kind, y: Int? = null) = Item("i", k, t, y, "", null, "g")
        assertEquals("Avatar", PosterCaptionLogic.name(item("FR ★ Avatar - 2009", Kind.MOVIE)))
        assertEquals("Avatar", PosterCaptionLogic.name(item("FR ★ EN ★ Avatar - 2009", Kind.SERIES)))
        assertEquals("FR ★ TF1 - 2023", PosterCaptionLogic.name(item("FR ★ TF1 - 2023", Kind.LIVE)))
        assertEquals("2009", PosterCaptionLogic.year(item("FR ★ Avatar - 2009", Kind.MOVIE)))
        assertEquals("2010", PosterCaptionLogic.year(item("FR ★ Avatar - 2009", Kind.MOVIE, 2010)))
        assertEquals("FR · EN", PosterCaptionLogic.of("FR ★ EN ★ Avatar", null).mark)
    }

    @Test fun aCardWithItsTextIsSeenWhole() {
        assertEquals(356.4f, BillboardLogic.rowTop(100f, 540f, 0.66f), 0.01f)
        assertEquals(329.2f, BillboardLogic.rowTop(200f, 540f, 0.66f), 0.01f)
        assertEquals(0f, BillboardLogic.rowTop(600f, 540f, 0.66f), 0f)
    }
}
