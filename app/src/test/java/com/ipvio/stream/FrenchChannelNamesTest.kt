package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** T-670: French channels that a provider writes in several ways, and the names of their sound. */
class FrenchChannelNamesTest {
    private fun same(vararg n: String) = assertEquals(n.toList().toString(), 1, n.map { LiveBundleLogic.baseName(it) }.toSet().size)
    private fun apart(a: String, b: String) = assertNotEquals("$a / $b", LiveBundleLogic.baseName(a), LiveBundleLogic.baseName(b))

    @Test fun oneChannelWrittenInSeveralWays() {
        same("FR ★ BEIN SPORTS 1 SD", "FR ★ BEIN SPORT 1 FHD", "FR ★ beIN SPORT 1 4K")
        same("FR ★ C NEWS HEVC", "FR ★ CNEWS FHD ◉")
        same("FR ★ 13EME RUE SD", "FR ★ 13 EME RUE FHD", "FR ★ 13ÈME RUE")
        same("FR ★ LIGUE1 + 2 4K:", "FR ★ LIGUE 1+ 2 FHD:")
        same("FR ★ PLANÈTE+ HD", "FR ★ PLANETE FHD")
        same("FR ★ TELE TOON SD", "FR ★ TELETOON+ FHD")
        same("FR ★ I 24 NEWS", "FR ★ I24 NEWS HD")
    }

    @Test fun differentChannelsStayApart() {
        apart("FR ★ LIGUE 1+ 1 FHD", "FR ★ LIGUE 1+ 10 FHD")
        apart("FR ★ LIGUE 1+ 10 FHD", "FR ★ LIGUE 11 0 FHD")
        apart("FR ★ DISNEY CHANNEL +1", "FR ★ DISNEY CHANNEL 1")
        apart("FR ★ TF1 +1 HD", "FR ★ TF1 HD")
        apart("FR ★ BEIN SPORTS 1 HD", "FR ★ BEIN SPORTS MAX 1 HD")
        apart("FR ★ FRANCE 2 HD", "FR ★ FRANCE 24 HD")
        apart("FR ★ CANAL+ HD", "FR ★ CANAL+ SPORT HD")
        apart("DE: RTL HD", "DE: SUPER RTL HD")
        apart("DE: SPORT 1", "DE: SPORTS 1")
    }

    @Test fun otherScriptsKeepTheirMarks() {
        assertEquals("канал 5", LiveBundleLogic.baseName("Канал 5 HD"))
        apart("हिंदी", "हदी")
    }

    @Test fun soundOfFrenchTelevision() {
        assertEquals(TRACK_ORIGINAL, trackKind("qaa"))
        assertEquals(TRACK_DESCRIBED, trackKind("QAD"))
        assertNull(trackKind("fra")); assertNull(trackKind(null))
    }
}
