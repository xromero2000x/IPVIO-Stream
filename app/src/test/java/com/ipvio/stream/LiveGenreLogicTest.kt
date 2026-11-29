package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Test

/** #96: the automatic genre categories of Live TV can be switched off as a whole (pure, no Android). */
class LiveGenreLogicTest {
    private val keys = listOf("GEN:sport", "GEN:movies", "GEN:kids")

    @Test
    fun on_listsAllGenresExceptHiddenOnes_inOrder() {
        assertEquals(keys, LiveGenreLogic.visible(keys, emptyList(), true))
        assertEquals(listOf("GEN:sport", "GEN:kids"), LiveGenreLogic.visible(keys, listOf("GEN:movies"), true))
    }

    @Test
    fun off_listsNone_whatEverIsHidden() {
        assertEquals(emptyList<String>(), LiveGenreLogic.visible(keys, emptyList(), false))
        assertEquals(emptyList<String>(), LiveGenreLogic.visible(keys, listOf("GEN:movies"), false))
    }

    @Test
    fun noGenres_isEmpty() {
        assertEquals(emptyList<String>(), LiveGenreLogic.visible(emptyList(), emptyList(), true))
    }

    // T-079: start view rows when the genre categories are off
    @Test
    fun providerRows_keepOrderAndSkipHiddenGenresAdultAndRepeats() {
        val groups = mapOf("FR GENERALE" to listOf(1), "FR SPORTS" to listOf(2), "FR XXX ADULTES" to listOf(3), "FR CINEMA" to listOf(4))
        val order = listOf("GEN:sport", "FR SPORTS", "FR GENERALE", "FR SPORTS", "FR XXX ADULTES", "FR CINEMA", "gone")
        val rows = LiveGenreLogic.providerRows(order, listOf("FR CINEMA"), groups)
        assertEquals(listOf("FR SPORTS", "FR GENERALE"), rows.keys.toList())
        assertEquals(listOf(2), rows["FR SPORTS"])
    }

    @Test
    fun providerRows_emptyGroups_isEmpty() {
        assertEquals(emptyMap<String, List<Int>>(), LiveGenreLogic.providerRows(listOf("a"), emptyList(), emptyMap<String, List<Int>>()))
    }
}
