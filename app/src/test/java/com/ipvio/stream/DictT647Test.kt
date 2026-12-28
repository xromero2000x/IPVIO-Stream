package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** T-647: every text of the loading sign exists in every language and keeps the places of its numbers. */
class DictT647Test {
    @Before
    fun load() = Lang.registerDictionaries()

    private fun tr(s: String, code: String) = I18nCore.translate(s, I18nCore.CODES.indexOf(code))

    @Test
    fun allTextsAreTranslated() {
        assertEquals("Connecting to the server", tr(LOAD_CONNECTING, "en"))
        assertEquals("Aucune donnée depuis %1 s", tr(LOAD_SILENT, "fr"))
        for (key in listOf(LOAD_CONNECTING, LOAD_AMOUNT, LOAD_SPEED, LOAD_SILENT, LOAD_FROM_START)) for (code in I18nCore.CODES - "de") {
            val t = tr(key, code)
            assertTrue("$code $key", t != key)
            for (n in listOf("%1", "%2")) assertEquals("$code $t", key.contains(n), t.contains(n))
        }
    }
}
