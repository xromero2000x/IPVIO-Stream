package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-643: what a new install starts with. */
class ViewDefaultsLogicTest {
    @Test fun listsStartAsGridAndMoviesAndSeriesOpenTheirCategories() {
        assertFalse(ViewDefaultsLogic.CINEMA)
        assertTrue(ViewDefaultsLogic.STRAIGHT_TO_CATEGORIES)
    }

    @Test fun liveTvStartsWithTheProvidersCategoriesOnly() {
        assertFalse(ViewDefaultsLogic.LIVE_GENRES)
    }

    @Test fun theMenuHasItsTextOnTvAndStaysNarrowOnPhones() {
        assertTrue(ViewDefaultsLogic.menuLabels(mobile = false))
        assertFalse(ViewDefaultsLogic.menuLabels(mobile = true))
    }

    @Test fun onlyTheStyleIpvioAndSoftKeepTheMenuText() {
        assertEquals(listOf(StyleLogic.IPVIO, StyleLogic.SOFT), StyleLogic.STYLES.filter { it.values.menuLabels }.map { it.id })
    }
}
