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

    @Test fun aCardWithItsTextIsSeenWhole() {
        assertEquals(356.4f, BillboardLogic.rowTop(100f, 540f, 0.66f), 0.01f)
        assertEquals(329.2f, BillboardLogic.rowTop(200f, 540f, 0.66f), 0.01f)
        assertEquals(0f, BillboardLogic.rowTop(600f, 540f, 0.66f), 0f)
    }
}
