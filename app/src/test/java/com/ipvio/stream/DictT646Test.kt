package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** T-646: the text about a server that cannot jump exists in every language and keeps the number. */
class DictT646Test {
    @Before
    fun load() = Lang.registerDictionaries()

    private fun tr(s: String, code: String) = I18nCore.translate(s, I18nCore.CODES.indexOf(code))

    @Test
    fun theTextIsTranslatedWithItsPercentage() {
        assertEquals("The server cannot jump and loads the title from the start … 42 %", tr(playerSkipText(42), "en"))
        val all = (I18nCore.CODES - "de").map { tr(playerSkipText(42), it) }
        all.forEach { assertTrue(it, it.contains("42") && it != playerSkipText(42)) }
        assertEquals("one text per language", all.size, all.toSet().size)
    }
}
