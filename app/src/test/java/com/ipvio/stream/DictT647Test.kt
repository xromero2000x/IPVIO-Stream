package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** T-647: every text of the loading sign exists in every language without a number to fill in (T-652). */
class DictT647Test {
    @Before
    fun load() = Lang.registerDictionaries()

    private fun tr(s: String, code: String) = I18nCore.translate(s, I18nCore.CODES.indexOf(code))

    @Test
    fun allTextsAreTranslated() {
        assertEquals("Connecting to the server", tr(LOAD_CONNECTING, "en"))
        assertEquals("Le serveur met du temps à répondre …", tr(LOAD_SILENT, "fr"))
        for (key in listOf(LOAD_CONNECTING, LOAD_PREPARING, LOAD_RUNNING, LOAD_SILENT, LOAD_FROM_START)) for (code in I18nCore.CODES - "de") {
            val t = tr(key, code)
            assertTrue("$code $key", t != key)
            assertTrue("$code $t", '%' !in t && t.none { it.isDigit() })
        }
    }
}
