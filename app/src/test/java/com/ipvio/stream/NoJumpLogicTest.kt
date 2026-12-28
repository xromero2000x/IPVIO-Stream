package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** T-653: movies and episodes whose file cannot jump. */
class NoJumpLogicTest {
    private val min = 60_000L

    @Test
    fun aResumeThatStartsOverKeepsTheStoredPlace() {
        val k = KeptPlace()
        assertNull(k.toSave("a", 40 * min, 5_000, false))
        assertNull(k.toSave("a", 40 * min, 39 * min, false))
        assertEquals(41 * min, k.toSave("a", 40 * min, 41 * min, false))
        assertNull("a reconnect starts it over", k.toSave("a", 40 * min, 5_000, false))
    }

    @Test
    fun fromTheStartAndOtherTitlesAreStoredAsBefore() {
        val k = KeptPlace()
        assertEquals(5_000L, k.toSave("a", 0, 5_000, false))
        k.toSave("a", 0, 30 * min, false)
        assertEquals(5_000L, k.toSave("b", 0, 5_000, false))
    }

    @Test
    fun aFileThatCanJumpIsStoredWhereItIs() {
        val k = KeptPlace()
        assertEquals(50 * min, k.toSave("a", 40 * min, 50 * min, true))
        assertEquals("jumped back", 10 * min, k.toSave("a", 40 * min, 10 * min, true))
        assertEquals(10 * min, k.goOnAt("a", 40 * min, 10 * min, true))
    }

    @Test
    fun anotherSourceGoesOnAtTheKeptPlace() {
        val k = KeptPlace()
        k.toSave("a", 40 * min, 5_000, false)
        assertEquals(40 * min, k.goOnAt("a", 40 * min, 5_000, false))
        assertEquals(45 * min, k.goOnAt("a", 40 * min, 45 * min, false))
    }

    @Test
    fun anIncompleteFileIsNotWatchedToItsEnd() {
        assertTrue(NoJumpLogic.cutShort(20 * min, 40 * min)); assertFalse(NoJumpLogic.cutShort(40 * min - 500, 40 * min))
        assertFalse("credits", NoJumpLogic.cutShort(89 * min, 90 * min)); assertFalse(NoJumpLogic.cutShort(5_000, 0))
        val k = KeptPlace(); k.toSave("a", 0, 19 * min, false); k.endedAt("a", 0, 20 * min)
        assertEquals(20 * min, k.toSave("a", 0, 40 * min, false))
        assertEquals("the next episode", 1_000L, k.toSave("b", 0, 1_000, true))
    }

    @Test
    fun theLineNamesNoPartOfTheAddress() {
        assertEquals("Jump: not possible in this file (avi)", NoJumpLogic.line("http://host.example/series/u/p/1.AVI?x=1.y"))
        assertEquals("Jump: not possible in this file (other)", NoJumpLogic.line("http://host.example/movie/user/pass/123"))
    }

    @Before
    fun load() = Lang.registerDictionaries()

    @Test
    fun theTextsExistInEveryLanguage() {
        for (key in listOf(NO_JUMP, NO_RESUME)) for (code in I18nCore.CODES - "de")
            assertTrue("$code $key", I18nCore.translate(key, I18nCore.CODES.indexOf(code)) != key)
    }
}
