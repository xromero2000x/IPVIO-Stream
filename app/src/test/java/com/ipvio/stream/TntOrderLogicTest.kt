package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-717: "All channels" in the order of French television. */
class TntOrderLogicTest {
    private fun fr(name: String) = "FR \u2605 $name"

    @Test
    fun nationalChannelsHaveTheirNumber() {
        val names = listOf(
            "TF1 FHD \u25C9", "FRANCE 2 HEVC", "FRANCE 3 \u25C9", "FRANCE 4 SD", "France 5", "M6  HEVC", "ARTE FHD", "LCP 4K", "W9 \u25C9", "TMC",
            "TFX FHD", "GULLI 4K", "BFM TV 4K \u25C9", "CNEWS FHD \u25C9", "LCI SD", "FRANCE INFO FHD", "CSTAR", "T18 HD", " NOVO 19", "TF1 SERIES-FILMS SD",
            "L'\u00C9QUIPE 21 FHD", "6TER", "RMC STORY FHD \u25C9", "RMC DECOUVERTE HEVC", "RMC LIFE 4K"
        )
        assertEquals((1..25).toList(), names.map { TntOrderLogic.place(fr(it)) })
    }

    @Test
    fun otherChannelsKeepTheirPlace() {
        for (n in listOf("FRANCE 3 NOA", "FRANCE 3 ALSACE", "FRANCE 24 FHD", "BFM PARIS FHD", "BFM BUSINESS SD", "M6 MUSIC FHD", "M6 INTERNATIONAL HEVC", "L'\u00C9QUIPE LIVE 1 FHD",
            "RMC SPORT 1 FHD", "CANAL J FHD", "CANAL PLAY 1 FHD", "CANAL 10 HD", "TF1 +1", "EUROSPORT 1"))
            assertEquals(n, TntOrderLogic.REST, TntOrderLogic.place(fr(n)))
    }

    @Test
    fun canalFollowsWithTheEventChannelsLast() {
        val order = listOf("CANAL+ FHD \u25C9", "CANAL+ FOOT 4K", "CANAL + SPORT HEVC", "CANAL+ SPORT 360 FHD", "CANAL+ CINEMA SD", "CANAL+ BOX OFFICE FHD", "CANAL+ GRAND ECRAN 4K",
            "CANAL+ DOCS FHD", "CANAL+ KIDS HEVC", "CANAL+ PATRIMOINE", "CANAL+ LIVE 1 FHD", "CANAL+LIVE 2 HD", "CANAL+ LIVE 10 FHD", "CANAL+ BOXOFFICE 1 HD").map { TntOrderLogic.place(fr(it)) }
        assertEquals(order.sorted().distinct(), order)
        assertTrue(order.first() > 25 && order.last() < TntOrderLogic.REST)
    }

    @Test
    fun onlyFrenchChannelsMoveAndVersionsKeepTheirOrder() {
        val l = listOf("es:CANAL+ 1", "fr:CANAL+ FHD", "fr:EUROSPORT 1", "fr:FRANCE 2 SD", "de:M6", "fr:TF1 FHD", "fr:TF1 SD")
        val s = TntOrderLogic.sort(l, { it.take(2) }, { it.drop(3) })
        assertEquals(listOf("fr:TF1 FHD", "fr:TF1 SD", "fr:FRANCE 2 SD", "fr:CANAL+ FHD", "es:CANAL+ 1", "fr:EUROSPORT 1", "de:M6"), s)
        assertSame(s, TntOrderLogic.sort(s, { it.take(2) }, { it.drop(3) }))
    }

    @Test
    fun onlyForFrenchViewers() {
        assertTrue(TntOrderLogic.active(listOf("en", "fr")))
        assertFalse(TntOrderLogic.active(listOf("en")))
    }
}
