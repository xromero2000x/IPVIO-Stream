package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-717, T-718: "All channels" in the order of French television. */
class TntOrderLogicTest {
    private fun fr(name: String) = "FR \u2605 $name"
    private fun place(name: String, group: String = "") = TntOrderLogic.place(fr(name), group)

    /** Each entry is "language;category;name". */
    private fun sort(l: List<String>) = TntOrderLogic.sort(l, { it.split(";")[0] }, { it.split(";")[2] }, { it.split(";")[1] })

    @Test
    fun nationalChannelsHaveTheirNumber() {
        val names = listOf(
            "TF1 FHD \u25C9", "FRANCE 2 HEVC", "FRANCE 3 \u25C9", "FRANCE 4 SD", "France 5", "M6  HEVC", "ARTE FHD", "LCP 4K", "W9 \u25C9", "TMC",
            "TFX FHD", "GULLI 4K", "BFM TV 4K \u25C9", "CNEWS FHD \u25C9", "LCI SD", "FRANCE INFO FHD", "CSTAR", "T18 HD", " NOVO 19", "TF1 SERIES-FILMS SD",
            "L'\u00C9QUIPE 21 FHD", "6TER", "RMC STORY FHD \u25C9", "RMC DECOUVERTE HEVC", "RMC LIFE 4K"
        )
        assertEquals((1..25).toList(), names.map { place(it) })
        assertEquals((1..3).toList(), listOf("FR: TF1", "FR - FRANCE 2 HD", "France 3").map { TntOrderLogic.place(it) })
    }

    @Test
    fun blocksFollowInTheAgreedOrder() {
        val order = listOf(
            place("RMC LIFE FHD"),
            place("CANAL+ FHD \u25C9"), place("CANAL+ FOOT 4K"), place("CANAL + SPORT HEVC"), place("CANAL+ SPORT 360 FHD"), place("CANAL+ CINEMA SD"), place("CANAL+ BOX OFFICE FHD"),
            place("CANAL+ GRAND ECRAN 4K"), place("CANAL+ DOCS FHD"), place("CANAL+ KIDS HEVC"), place("CANAL+ PATRIMOINE"),
            place("BEIN SPORT 1 4K"), place("BEIN SPORTS 2 HD"), place("BEIN SPORT 3 FHD"), place("BEIN SPORT MAX 4 FHD"), place("BEIN SPORTS MAX 10 4K  - EVENTS ONLY"),
            place("LIGUE 1+ 4K+:"), place("LIGUE1 + 1 4K :"), place("LIGUE1 + 10 4K"),
            place("RMC SPORT 1 4K"), place("RMC SPORT 2 4K"), place("RMC SPORT LIVE 3 4K"), place("EUROSPORT 1 4K"), place("EUROSPORT 2 4K"), place("L'\u00C9QUIPE LIVE 1 FHD"),
            place("DAZN 1 FHD"), place("DAZN 2 FHD:"), place("DAZN LALIGA 1 FHD:"), place("DAZN SERIE-A CHANNEL 1 FHD:"), place("DAZN SAUDI 1 FHD:"),
            place("GOLF+ 4K", "FR \u2756 SPORTS"),
            place("RTL 9 FHD"), place("TEVA FHD"), place("BRAVO 4K", "FR \u2756 DIVERTISSEMENT"),
            place("CINE+ PREMIER 4K"), place("ACTION 4K", "FR \u2756 CIN\u00C9MA 4K"),
            place("TREK 4K", "FR \u2756 DECOUVERTE"), place("PIWI 4K", "FR \u2756 JEUNESSE"),
            place("PUBLIC SENAT"), place("FRANCE 24 4K"), place("I 24 NEWS 4K", "FR \u2756 INFORMATION 4K"), place("MCM 4K", "FR \u2756 MUSIQUE"),
            place("FRANCE 3 ALSACE"), place("KMT HD", "FR \u2756 DOM TOM"),
            place("CANAL+ LIVE 1 FHD"), place("CANAL+LIVE 2 HD"), place("CANAL+ LIVE 10 FHD"), place("DAZN 3:"), place("DAZN 100"), place("DISNEY PPV 01", "FR \u2756 DISNEY+ PPV"),
            place("NETFLIX PREMIERE 1 HD", "FR \u2756 24/7 FRENCH"), place("XYZ", "ABC"), TntOrderLogic.REST
        )
        assertEquals(order.sorted().distinct(), order)
    }

    @Test
    fun similarNamesAreNotTakenForNationalOrCanalChannels() {
        for (n in listOf("FRANCE 3 NOA", "FRANCE 24 FHD", "BFM PARIS FHD", "BFM BUSINESS SD", "M6 MUSIC FHD", "M6 INTERNATIONAL HEVC", "CANAL J FHD", "CANAL PLAY 1 FHD", "CANAL 10 HD", "TF1 +1"))
            assertTrue(n, place(n) >= TntOrderLogic.SHOWS)
        assertEquals(TntOrderLogic.REGIONS, place("BFM TV LYON FHD", "FR \u2756 INFORMATION"))
    }

    @Test
    fun allVersionsOfAChannelStandInItsTheme() {
        val s = sort(listOf("fr;FR FRANCE HEVC;FR \u2605 TREK HEVC", "fr;FR DIVERTISSEMENT;FR \u2605 BRAVO 4K", "fr;FR DECOUVERTE;FR \u2605 TREK 4K"))
        assertEquals(listOf("BRAVO 4K", "TREK HEVC", "TREK 4K"), s.map { it.substringAfter("\u2605 ") })
    }

    @Test
    fun otherLanguagesComeLastInTheirOrder() {
        val l = listOf("es;ES;CANAL+ 1", "fr;FR;CANAL+ FHD", "fr;FR;EUROSPORT 1", "fr;FR;FRANCE 2 SD", "de;DE;M6", "fr;FR;TF1 FHD", "fr;FR;TF1 SD")
        val s = sort(l)
        assertEquals(listOf("TF1 FHD", "TF1 SD", "FRANCE 2 SD", "CANAL+ FHD", "EUROSPORT 1", "CANAL+ 1", "M6"), s.map { it.substringAfterLast(";") })
        assertSame(s, sort(s))
    }

    @Test
    fun beinEventVersionsAreOneChannel() {
        assertEquals(LiveBundleLogic.baseName("BEIN SPORT MAX 4 FHD"), LiveBundleLogic.baseName("BEIN SPORTS MAX 4 4K  - EVENTS ONLY"))
        assertEquals(LiveBundleLogic.baseName(fr("BEIN SPORT MAX 4 FHD")), LiveBundleLogic.baseName(fr("BEIN SPORTS MAX 4 4K  - EVENTS ONLY")))
        assertNotEquals(LiveBundleLogic.baseName("BEIN SPORT MAX 4 FHD"), LiveBundleLogic.baseName("BEIN SPORTS MAX 5 4K  - EVENTS ONLY"))
        assertNotEquals(LiveBundleLogic.baseName("DAZN 3"), LiveBundleLogic.baseName("DAZN 3 FHD (ONLY ON LIVE)"))
    }

    @Test
    fun onlyForFrenchViewers() {
        assertTrue(TntOrderLogic.active(listOf("en", "fr")))
        assertFalse(TntOrderLogic.active(listOf("en")))
    }
}
