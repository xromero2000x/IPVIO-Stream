package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-665, T-666: which version of a live channel a row opens, and which one follows when the picture is too heavy. */
class LiveVersionLogicTest {
    private val L = LiveVersionLogic
    private fun ch(title: String) = Item(title, Kind.LIVE, title, null, "http://x/$title", null, "FR", lang = "fr")
    private fun v(q: String, name: String, quality: String? = q) = Variant("u:$name", "$q  ·  $name", quality, "fr")
    private val tf1 = listOf(ch("FR: TF1 4K"), ch("FR: TF1 FHD"), ch("FR: TF1 HD"), ch("FR: TF1 HEVC"), ch("FR: TF1 SD"))
    private val same = listOf(v("4K", "TF1 4K"), v("Full HD", "TF1 FHD", "FHD"), v("HD", "TF1 HD"), v("Standard", "TF1 HEVC"), v("SD", "TF1 SD"))

    @Test fun aWeakDeviceOpensAtMostFullHd() {
        assertEquals(L.FULL_HD, L.limit(QualityLogic.AUTO, 4, weak = true))
        assertEquals(L.FULL_HD, L.limit(QualityLogic.AUTO, 3, weak = false))
        assertEquals(L.FULL_HD, L.limit(QualityLogic.AUTO, 1, weak = false))
        assertEquals(L.NO_LIMIT, L.limit(QualityLogic.AUTO, 4, weak = false))
    }

    @Test fun theChoiceInTheSettingsWins() {
        assertEquals(L.NO_LIMIT, L.limit(QualityLogic.HIGHEST, 2, weak = true))
        assertEquals(L.FULL_HD, L.limit(QualityLogic.MAX_FHD, 4, weak = false))
        assertEquals(L.HD, L.limit(QualityLogic.MAX_HD, 4, weak = false))
    }

    @Test fun weakIsLittleMemoryOrChosenByHand() {
        assertTrue(L.weak(DevicePerfLogic.AUTO, 0, 1024))
        assertTrue(L.weak(DevicePerfLogic.AUTO, 1, 2000))
        assertFalse(L.weak(DevicePerfLogic.AUTO, 1, 3000))
        assertTrue(L.weak(DevicePerfLogic.WEAK, 2, 8000))
        assertFalse(L.weak(DevicePerfLogic.STRONG, 0, 1024))
    }

    @Test fun theRowIsTheBestVersionThatFitsAndTheMenuKeepsAll() {
        val weak = LiveBundleLogic.bundle(tf1, L.FULL_HD)
        assertEquals(listOf("FR: TF1 FHD"), weak.list.map { it.title })
        assertEquals("FR: TF1 4K", weak.variants["FR: TF1 FHD"]!!.first().title)
        assertEquals(5, weak.variants["FR: TF1 FHD"]!!.size)
        assertEquals(listOf("FR: TF1 4K"), LiveBundleLogic.bundle(tf1).list.map { it.title })
    }

    @Test fun onlyLargerVersionsGiveTheSmallestOfThem() {
        assertEquals(listOf("FR: UHD1 4K"), LiveBundleLogic.bundle(listOf(ch("FR: UHD1 8K"), ch("FR: UHD1 4K")), L.FULL_HD).list.map { it.title })
    }

    @Test fun anotherLimitIsNotTakenFromTheStoredResult() {
        val big = (0 until LiveBundleLogic.CACHE_MIN).map { ch("FR: CH$it HD") } + tf1
        assertEquals("FR: TF1 4K", LiveBundleLogic.bundle(big).list.last().title)
        assertNull(LiveBundleLogic.cached(big, L.FULL_HD))
        assertEquals("FR: TF1 FHD", LiveBundleLogic.bundle(big, L.FULL_HD).list.last().title)
        assertEquals("FR: TF1 FHD", LiveBundleLogic.cached(big, L.FULL_HD)!!.list.last().title)
    }

    @Test fun upAndDownKnowTheRowOfAVersionTakenByHand() {
        val rows = listOf(ch("FR: M6 FHD"), ch("FR: TF1 FHD"), ch("FR: ARTE HD"))
        assertEquals(1, L.rowOf(rows, "FR: TF1 FHD", tf1[1]))
        assertEquals(1, L.rowOf(rows, "FR: TF1 4K", tf1[0]))
        assertEquals(-1, L.rowOf(rows, "FR: W9 4K", ch("FR: W9 4K")))
        assertEquals(-1, L.rowOf(rows, "x", null))
    }

    @Test fun aHeavyPictureGoesDownStepByStep() {
        val tried = HashSet<String>()
        assertEquals("u:TF1 FHD", L.lighter(same, "u:TF1 4K", tried, 3840, 2160, L.FULL_HD)!!.url)
        tried += "u:TF1 4K"
        assertEquals("u:TF1 HD", L.lighter(same, "u:TF1 FHD", tried, 1920, 1080, L.FULL_HD)!!.url)
        assertNull(L.lighter(same, "u:TF1 SD", tried, 720, 576, L.FULL_HD))
        assertNull(L.lighter(same, "not in the list", tried, 1920, 1080, L.FULL_HD))
    }

    @Test fun anUnmarkedVersionCountsOnlyNextToALargeOne() {
        val two = listOf(v("HD", "A HD"), v("Standard", "A"))
        assertNull(L.lighter(two, "u:A HD", emptySet(), 1280, 720, L.FULL_HD))
        assertEquals("u:A", L.lighter(two, "u:A HD", emptySet(), 1920, 1080, L.FULL_HD)!!.url)   // the real picture is larger than its name says
    }

    @Test fun nothingShownTakesTheOtherKindOfPictureFirst() {
        assertEquals("u:TF1 FHD", L.other(same, "u:TF1 HEVC", emptySet(), L.FULL_HD)!!.url)
        assertEquals("u:TF1 FHD", L.other(same, "u:TF1 4K", emptySet(), L.FULL_HD)!!.url)
        assertEquals("u:TF1 HEVC", L.other(same, "u:TF1 FHD", emptySet(), L.FULL_HD)!!.url)
        assertNull(L.other(same.take(2), "u:TF1 FHD", emptySet(), L.FULL_HD))   // never up to 4K on a weak device
    }

    @Test fun aStillFromTheChannelIsNoSlowDecoder() {
        val l = LatePictures()
        l.mark(0, 0L, 0)
        assertFalse(l.late(0, 15 * 20_000L, 15))
        assertTrue(l.late(0, -15 * 200_000L, 15))
        assertTrue(l.late(3, 15 * 20_000L, 15))
        l.mark(3, 900_000L, 40)
        assertFalse(l.late(0, 100_000L, 5))   // a new decoder
        assertFalse(l.late(3, 1_000_000L, 45))
    }

    @Test fun theVersionThatWorkedIsRememberedWithoutACircle() {
        val m = PictureMemory()
        m.playInstead("c", "4k", "fhd"); m.playInstead("c", "fhd", "hd")
        assertEquals("hd", m.insteadOf("c", "4k"))
        m.playInstead("c", "hd", "4k")
        assertNull(m.insteadOf("c", "hd"))
        assertNull(m.insteadOf("d", "4k"))
    }

    @Test fun aChannelNeedsLessInReserveThanAFilm() {
        assertFalse(NoPictureLogic.enough(2_500, true))
        assertTrue(NoPictureLogic.enough(2_500, true, channel = true))
        val h = HungPicture()
        assertFalse(h.watching)
        h.look(1_000, true, 0)
        assertTrue(h.watching)
        h.shown = true; h.look(2_000, true, 0)
        assertFalse(h.watching)
    }

    // T-720
    @Test fun theVersionTheViewerWants() {
        assertTrue("4K on a TV whose rows open Full HD", LiveVersionLogic.wanted(false, true, 7, LiveVersionLogic.FULL_HD))
        assertFalse("the row chose it", LiveVersionLogic.wanted(false, true, 5, LiveVersionLogic.FULL_HD))
        assertFalse("a strong device: the row chose 4K", LiveVersionLogic.wanted(false, true, 7, LiveVersionLogic.NO_LIMIT))
        assertTrue("picked in a menu", LiveVersionLogic.wanted(true, true, 7, LiveVersionLogic.NO_LIMIT))
        assertTrue("one row for each version", LiveVersionLogic.wanted(false, false, 4, LiveVersionLogic.NO_LIMIT))
    }

    @Test fun pickedVersions_areForgottenWhenTheAppHadToLeaveThem() {
        LivePicked.add("t720-a")
        assertTrue("t720-a" in LivePicked)
        LivePicked.drop("t720-a")
        assertFalse("t720-a" in LivePicked)
        repeat(150) { LivePicked.add("t720-$it") }
        assertFalse("t720-0" in LivePicked); assertTrue("t720-149" in LivePicked)
        repeat(150) { LivePicked.drop("t720-$it") }
    }
}
