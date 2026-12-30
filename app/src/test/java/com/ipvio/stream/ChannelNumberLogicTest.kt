package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-719: channel numbers as on a set-top box. Each channel is "language;category;name". */
class ChannelNumberLogicTest {
    private fun assign(l: List<String>) = ChannelNumberLogic.assign(l, { it.split(";")[0] }, { it.split(";")[2] }, { it.split(";")[1] })
    private fun fr(name: String, group: String = "FR") = "fr;$group;FR \u2605 $name"
    private fun numbers(vararg names: String): List<Int> {
        val r = assign(names.map { fr(it) })
        return names.map { r.numbers!!.of("FR \u2605 $it", "fr") }
    }

    @Test
    fun knownChannelsHaveTheirFixedNumber() {
        assertEquals(
            listOf(1, 2, 13, 25, 30, 31, 32, 33, 51, 52, 54, 60, 61, 62, 70, 72, 73, 74, 75, 81, 82),
            numbers(
                "TF1 FHD \u25C9", "FRANCE 2", "BFM TV 4K", "RMC LIFE", "CANAL+ FHD", "CANAL+ FOOT", "CANAL+ SPORT", "CANAL+ SPORT 360", "BEIN SPORT 1", "BEIN SPORTS 2 HD",
                "BEIN SPORT MAX 4", "BEIN SPORT MAX 10", "LIGUE 1+ 4K", "LIGUE1 + 2 4K", "LIGUE1 + 10 4K", "RMC SPORT 1", "RMC SPORT 2", "EUROSPORT 1", "EUROSPORT 2", "DAZN 1", "DAZN 2"
            )
        )
    }

    @Test
    fun theFixedNumbersDoNotDependOnTheOtherChannels() {
        assertEquals(listOf(52), numbers("BEIN SPORT 2"))
        assertEquals(listOf(71, 61, 62), numbers("LIGUE1 + 1", "LIGUE 1+", "LIGUE1 + 2"))
        assertEquals(listOf(52, 1), numbers("BEIN SPORT 2", "TF1"))
    }

    @Test
    fun versionsShareANumberAndNoOtherChannelsDo() {
        val r = assign(listOf(fr("TF1 HEVC"), fr("FRANCE 2 HD"), fr("TF1 4K"), fr("CANAL+ PATRIMOINE"), fr("CANAL+ AFRIQUE"), fr("LIGUE 1+"), fr("LIGUE1 + 1")))
        val n = r.numbers!!
        assertEquals(1, n.of("FR \u2605 TF1 HEVC", "fr"))
        assertEquals(1, n.of("FR \u2605 TF1 4K", "fr"))
        assertEquals(listOf(fr("TF1 HEVC"), fr("TF1 4K"), fr("FRANCE 2 HD")), r.list.take(3))
        assertEquals(fr("TF1 HEVC"), n.channel(1))
        assertEquals(setOf(44, 45), setOf(n.of("FR \u2605 CANAL+ PATRIMOINE", "fr"), n.of("FR \u2605 CANAL+ AFRIQUE", "fr")))
        assertEquals(6, r.list.map { n.of(it.split(";")[2], "fr") }.toSet().size)
        assertEquals(0, n.of("FR \u2605 UNKNOWN", "fr"))
        assertNull(n.channel(3))
    }

    @Test
    fun aFullBlockGoesOnAtHundredAndTheListFollowsTheNumbers() {
        val r = assign((1..9).map { fr("CANAL+ EXTRA$it") } + fr("GOLF+", "FR SPORTS") + fr("RTL 9") + fr("BEIN SPORT 1") + "es;ES;ES \u2605 LA 1")
        val all = r.list.map { r.numbers!!.of(it.split(";")[2], it.split(";")[0]) }
        assertEquals(listOf(44, 45, 46, 47, 48, 49, 51, 100, 101, 102, 103, 200, 1200), all)
    }

    @Test
    fun withoutAKnownFrenchChannelThereAreNoNumbers() {
        val l = listOf("es;ES;LA 1", "es;ES;LA 2")
        val r = assign(l)
        assertNull(r.numbers)
        assertSame(l, r.list)
    }

    @Test
    fun aBigListIsNumberedOnceAndStopsAtFourDigits() {
        val r = assign(List(20_000) { "es;ES;CANAL ES X$it" } + fr("TF1"))
        assertEquals(1, r.numbers!!.of("TF1", "fr"))
        val n = r.list.map { r.numbers!!.of(it.split(";")[2], it.split(";")[0]) }
        assertEquals(ChannelNumberLogic.MAX, n.max())
        assertEquals(20_001, r.list.size)
        assertTrue(n.filter { it > 0 }.zipWithNext().all { (a, b) -> a < b })
        assertEquals(0, n.last())
    }

    @Test
    fun namesAreTidy() {
        assertEquals("TF1", ChannelNumberLogic.name("FR \u2605 TF1 FHD \u25C9", true))
        assertEquals("TF1 FHD", ChannelNumberLogic.name("FR \u2605 TF1 FHD \u25C9", false))
        assertEquals("CANAL+ FOOT HEVC", ChannelNumberLogic.name("FR \u2605CANAL+ FOOT HEVC", true))
        assertEquals("France 2", ChannelNumberLogic.name("FR: France 2 HD", true))
        assertEquals("LCI", ChannelNumberLogic.name("LCI \u25C9 HD", true))
        assertEquals("BEIN SPORTS MAX 4", ChannelNumberLogic.name("FR \u2605 BEIN SPORTS MAX 4 4K  - EVENTS ONLY", true))
        assertEquals("LIGUE 1+", ChannelNumberLogic.name("FR \u2605 LIGUE 1+ 4K+:", true))
        assertEquals("6TER", ChannelNumberLogic.name("6TER", true))
        assertEquals("HD", ChannelNumberLogic.name("HD", true).ifEmpty { "HD" })
    }

    @Test
    fun categoriesLoseOnlyTheFrenchMark() {
        assertEquals("SPORTS 4K", ChannelNumberLogic.category("FR \u2756 SPORTS 4K"))
        assertEquals("ES \u2756 SPORTS", ChannelNumberLogic.category("ES \u2756 SPORTS"))
        assertEquals("France", ChannelNumberLogic.category("France"))
    }

    @Test
    fun theCursorStartsOnTheChannelWatchedLast() {
        val rows = listOf("a", "b", "c", "x")
        val versions = mapOf("b" to listOf("b", "b4k"))
        fun row(vararg h: String) = ChannelNumberLogic.startRow(h.toList(), rows, { it }, { versions[it].orEmpty() }) { it == "x" }
        assertEquals(0, row())
        assertEquals(0, row("movie"))
        assertEquals(1, row("movie", "b4k", "c"))
        assertEquals(2, row("c", "b"))
        assertEquals(2, row("x", "c"))
    }
}
