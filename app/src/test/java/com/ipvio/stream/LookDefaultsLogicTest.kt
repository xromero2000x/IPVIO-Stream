package com.ipvio.stream

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LookDefaultsLogicTest {
    @Test fun fresh_install_gets_the_new_default_background() {
        assertTrue(LookDefaultsLogic.isFreshInstall(hasAccent = false, hasBg = false, hasVersion = false))
        assertEquals(15, LookDefaultsLogic.startBg(true))
    }

    @Test fun existing_install_keeps_the_former_background() {
        assertFalse(LookDefaultsLogic.isFreshInstall(hasAccent = true, hasBg = false, hasVersion = false))
        assertFalse(LookDefaultsLogic.isFreshInstall(hasAccent = false, hasBg = true, hasVersion = false))
        assertFalse(LookDefaultsLogic.isFreshInstall(hasAccent = false, hasBg = false, hasVersion = true))
        assertEquals(0, LookDefaultsLogic.startBg(false))
    }

    /** T-740 */
    @Test fun the_new_default_is_red_on_black() {
        assertEquals("Kinorot", Look.preset(Look.DEFAULT_ACCENT)?.name)
        assertEquals("Kinoschwarz", Look.BGS[Look.DEFAULT_BG].name)
        val p = Look.palette(Look.DEFAULT_ACCENT, Look.DEFAULT_BG)
        assertEquals(0xFFD81F26.toInt(), p.fill.toArgb())
        assertTrue(p.high != p.fill)
    }

    @Test fun only_the_untouched_green_default_moves() {
        for (bg in listOf(0, 4, 15)) assertTrue("$bg", LookDefaultsLogic.movesToCinema(0, bg, StyleLogic.IPVIO))
        for (bg in Look.BGS.indices - setOf(0, 4, 15)) assertFalse("$bg", LookDefaultsLogic.movesToCinema(0, bg, StyleLogic.IPVIO))
        for (a in 1..Look.LAST_ACCENT) assertFalse("$a", LookDefaultsLogic.movesToCinema(a, 4, StyleLogic.IPVIO))
        assertFalse(LookDefaultsLogic.movesToCinema(0, 4, StyleLogic.WEAK))
    }

    @Test fun the_custom_colour_keeps_its_stored_number() {
        assertEquals(12, Look.CUSTOM)
        assertEquals(13, Look.LAST_ACCENT)
        assertEquals(null, Look.preset(Look.CUSTOM))
        assertEquals(null, Look.preset(-1))
        assertEquals((0..13).toSet() - 12, Look.PICKS.toSet())
        assertEquals("offered first", 13, Look.PICKS.first())
    }
}
