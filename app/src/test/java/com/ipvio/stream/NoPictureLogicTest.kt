package com.ipvio.stream

import com.ipvio.stream.NoPictureLogic.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-654: titles whose picture the device cannot show. */
class NoPictureLogicTest {
    private val movie = "http://h/movie/u/p/1.avi"

    @Test
    fun aPictureThatCanBeTriedIsFine() {
        assertEquals(Verdict.FINE, NoPictureLogic.check(listOf(true), false, movie))
        assertEquals("one of two", Verdict.FINE, NoPictureLogic.check(listOf(false, true), false, movie))
        assertEquals(Verdict.NO_DECODER, NoPictureLogic.check(listOf(false), false, movie)); assertEquals(Verdict.NO_DECODER, NoPictureLogic.check(listOf(false), true, movie))
    }

    @Test
    fun radioAndSoundFilesHaveNoPictureByNature() {
        assertEquals(Verdict.FINE, NoPictureLogic.check(emptyList(), true, "http://h/u/p/1"))
        assertEquals(Verdict.FINE, NoPictureLogic.check(emptyList(), false, "http://h/movie/1.mp3?token=a.b"))
        assertEquals(Verdict.NO_TRACK, NoPictureLogic.check(emptyList(), false, movie))
    }

    private fun v(url: String, q: String?, lang: String? = "FR") = Variant(url, "", q, lang)

    @Test
    fun theOtherVersionMayBeLargerButNotTooLarge() {
        val alts = listOf(v("a.avi", "SD"), v("b.avi", "FHD"), v("c.mkv", "FHD"), v("d.mkv", "4K"), v("e.mp4", "HD"))
        assertEquals("c.mkv", NoPictureLogic.other(alts, "a.avi", setOf("a.avi"), 3)?.url)
        assertEquals("d.mkv", NoPictureLogic.other(alts, "a.avi", setOf("a.avi"), 4)?.url)
        assertEquals("another kind of file first", "e.mp4", NoPictureLogic.other(alts, "c.mkv", setOf("c.mkv"), 3)?.url)
        assertEquals("AVI last", "b.avi", NoPictureLogic.other(alts, "a.avi", setOf("a.avi", "c.mkv", "e.mp4"), 3)?.url)
        assertNull(NoPictureLogic.other(listOf(v("a.avi", "SD"), v("c.mkv", "FHD", "DE")), "a.avi", emptySet(), 4))
        assertNull(NoPictureLogic.other(emptyList(), "a.avi", emptySet(), 4))
    }

    @Test
    fun theNextEpisodeKnowsTheKindOfFile() {
        val m = PictureMemory(); m.failed("s1", "http://h/series/u/p/1.avi")
        assertTrue(m.knows("s1", "http://h/series/u/p/2.AVI?x=1")); assertFalse(m.knows("s1", "http://h/series/u/p/2.mkv")); assertFalse(m.knows("s2", "http://h/series/u/p/2.avi"))
        repeat(300) { m.failed("t$it", movie) }; assertFalse(m.knows("s1", "1.avi")); assertTrue(m.knows("t299", movie))
    }

    @Test
    fun linesAndTexts() {
        assertEquals("Picture: no decoder for HEVC 1920x1080", NoPictureLogic.line(Verdict.NO_DECODER, "video/hevc", 1920, 1080, false))
        assertEquals("Picture: no picture track found, another version is played", NoPictureLogic.line(Verdict.NO_TRACK, null, 0, 0, true))
        assertEquals("MPEG-4 / DivX", NoPictureLogic.format("video/mp4v-es")); assertEquals("DivX 3", NoPictureLogic.format("video/mp43")); assertEquals("H.264", NoPictureLogic.format("video/avc"))
        assertEquals(NO_PICTURE, NoPictureLogic.text(null, false))
    }

    @Test
    fun theTextsExistInEveryLanguage() {
        Lang.registerDictionaries()
        for (key in listOf(NO_PICTURE, NoPictureLogic.text("video/hevc", false), NoPictureLogic.text("video/hevc", true), SOUND_ONLY, PICTURE_SLOW, PICTURE_10_BIT)) for (code in I18nCore.CODES - "de")
            assertTrue("$code $key", I18nCore.translate(key, I18nCore.CODES.indexOf(code)) != key)
    }

    /** One look every 5 seconds; [perSecond] pictures shown. */
    private fun slow(perSecond: Int, fps: Float, playing: Boolean = true, speed: Double = 1.0): Boolean {
        val s = SlowPicture()
        return (0..5).any { s.look(1_000 + it * 5_000L, (it * 5_000 * speed).toLong(), it * 5 * perSecond, playing, fps) }
    }

    @Test
    fun stillsWithSoundAreTooSlow() {
        assertTrue(slow(3, 25f)); assertTrue("frame rate unknown", slow(3, 0f))
        assertFalse(slow(25, 25f)); assertFalse("it stutters, but it moves", slow(12, 25f)); assertFalse("a film with 10 pictures a second", slow(10, 10f))
        assertFalse("screen off", slow(0, 25f)); assertFalse(slow(3, 25f, playing = false)); assertFalse("jumps", slow(3, 25f, speed = 4.0))
    }

    @Test
    fun aNewDecoderStartsTheCountOver() {
        val s = SlowPicture(); s.look(1_000, 0, 500, true, 25f); assertFalse(s.look(16_000, 15_000, 20, true, 25f)); assertFalse(s.look(31_000, 30_000, 395, true, 25f))
        assertTrue(s.look(46_000, 45_000, 425, true, 25f)); assertEquals(30, s.pictures); assertEquals(15, s.seconds)
    }

    // ---- T-663 ----

    /** [counts] = pictures shown at each look, one look every 5 seconds. */
    private fun looks(vararg counts: Int, dropped: (Int) -> Int = { 0 }, skipped: (Int) -> Int = { 0 }): Int {
        val s = SlowPicture()
        return counts.indices.firstOrNull { s.look(1_000 + it * 5_000L, it * 5_000L, counts[it], true, 25f, skipped(it), dropped(it)) } ?: -1
    }

    @Test
    fun aShortLoadOfTheDeviceIsNoReason() {
        assertEquals("slow for 15 seconds", 3, looks(0, 5, 10, 15)); assertEquals("10 slow seconds, then fine", -1, looks(0, 5, 10, 105, 230, 355, 480))
    }

    @Test
    fun aPictureThatStandsIsLeftToTheNewDecoder() {
        assertEquals("T-677: it stands, it is not slow", -1, looks(0, 125, 250, 375, 375, 375, 375)); assertEquals("all come too late: slow", 6, looks(0, 125, 250, 375, 375, 375, 375, dropped = { it * 125 })); assertEquals("screen off: all are skipped", -1, looks(0, 125, 250, 375, 375, 375, 375) { it * 125 })
        assertEquals("a sound file with one still", -1, looks(1, 1, 1, 1, 1, 1, 1))
    }

    @Test
    fun aDecoderThatFinishesNothingHangs() {
        fun hangs(waiting: Boolean = true, first: Boolean = false, finished: (Int) -> Int = { 0 }): Int {
            val h = HungPicture().apply { shown = first }; return (0..5).firstOrNull { h.look(1_000 + it * 5_000L, waiting, finished(it)) } ?: -1
        }
        assertEquals("after 10 seconds", 2, hangs()); assertEquals("still loading", -1, hangs(waiting = false)); assertEquals("the picture is there, the sound is not", -1, hangs(first = true))
        assertEquals("on the way to the place of a jump", -1, hangs { it * 20 })
        val h = HungPicture(); h.look(1_000, true, 0); h.look(6_000, false, 0); assertFalse("a pause starts over", h.look(11_000, true, 0)); assertTrue(h.look(21_000, true, 0))
    }

    @Test
    fun onlyLoadedFilmMakesTheDecoderGuilty() {
        assertTrue(NoPictureLogic.enough(8_000, true)); assertFalse("the network", NoPictureLogic.enough(3_000, true)); assertTrue("4K: the buffer is full after 2 s", NoPictureLogic.enough(2_000, false))
        assertFalse(NoPictureLogic.enough(0, false))
    }

    @Test
    fun tooHeavyTakesOnlySmallerVersions() {
        val alts = listOf(v("a.mkv", "4K"), v("b.avi", "FHD"), v("c.mkv", "FHD"), v("d.mkv", "HD"), v("e.mkv", "SD", "DE"), v("f.mkv", null))
        fun l(url: String, rank: Int, tried: Set<String> = emptySet(), cap: Int = 3) = NoPictureLogic.lighter(alts, url, tried, rank, cap)?.url
        assertEquals("c.mkv", l("a.mkv", 4)); assertEquals("AVI last", "b.avi", l("a.mkv", 4, setOf("c.mkv"))); assertEquals("the screen shows HD only", "d.mkv", l("a.mkv", 4, cap = 2))
        assertEquals("d.mkv", l("c.mkv", 3)); assertEquals("without a stated size", "f.mkv", l("c.mkv", 3, setOf("d.mkv"))); assertNull("never larger, not another language", l("d.mkv", 2))
        assertNull("nothing is known about both", NoPictureLogic.lighter(listOf(v("x", null), v("y", null)), "x", emptySet(), 3, 3))
        assertEquals("the real picture is larger than the list says", "y", NoPictureLogic.lighter(listOf(v("x", null), v("y", "HD")), "x", emptySet(), NoPictureLogic.rank(null, 1920, 800), 3)?.url)
        assertEquals(4, NoPictureLogic.rank("4K", 1920, 1080)); assertEquals(4, NoPictureLogic.rank(null, 3840, 1600)); assertEquals(1, NoPictureLogic.rank(null, 0, 0))
    }

    @Test
    fun tenBitIsReadFromTheCodecString() {
        for (c in listOf("avc1.6E0028", "hvc1.2.4.L120.B0", "hev1.2.4.L153", "vp09.02.10.10", "av01.0.08M.10.0")) assertTrue(c, NoPictureLogic.tenBit(c, 0))
        for (c in listOf("avc1.640028", "hvc1.1.6.L93.B0", "vp09.00.10.08", "av01.0.08M.08", "mp4v.20.9", "", null)) assertFalse("$c", NoPictureLogic.tenBit(c, 0))
        assertTrue(NoPictureLogic.tenBit(null, 10)); assertFalse(NoPictureLogic.tenBit(null, 8))
    }

    @Test
    fun theNextEpisodeStartsWithTheSmallerVersion() {
        val m = PictureMemory(); m.tooHeavy("s1", "4K", 4); assertEquals(4, m.heavyRank("s1", "4K")); assertNull(m.heavyRank("s1", "FHD")); assertNull(m.heavyRank("s2", "4K"))
        m.failed("s1", movie, "FHD"); assertTrue(m.knows("s1", movie, "FHD")); assertFalse("the HD version in the same kind of file", m.knows("s1", movie, "HD"))
        assertTrue(m.tell("s1")); assertFalse(m.tell("s1"))
    }

    @Test
    fun linesOfT663() {
        assertEquals("Picture: too slow, 60 pictures in 15 s (H.264), a smaller version is played", NoPictureLogic.slowLine("video/avc", 60, 15, true))
        assertEquals("Picture: the decoder shows nothing (HEVC 3840x2160), opened anew", NoPictureLogic.hangLine("video/hevc", 3840, 2160, "opened anew"))
        assertEquals("Picture: 10 bit, not named by the decoder (H.264 avc1.6E0028), another version is played", NoPictureLogic.deepLine("video/avc", "avc1.6E0028", true))
    }
}
