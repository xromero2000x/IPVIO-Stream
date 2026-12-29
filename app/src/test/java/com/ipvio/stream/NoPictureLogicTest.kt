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
        for (key in listOf(NO_PICTURE, NoPictureLogic.text("video/hevc", false), NoPictureLogic.text("video/hevc", true), SOUND_ONLY, PICTURE_SLOW)) for (code in I18nCore.CODES - "de")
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
        val s = SlowPicture(); s.look(1_000, 0, 500, true, 25f); assertFalse(s.look(11_000, 10_000, 20, true, 25f)); assertFalse(s.look(21_000, 20_000, 270, true, 25f))
        assertTrue(s.look(31_000, 30_000, 290, true, 25f)); assertEquals(20, s.pictures); assertEquals(10, s.seconds)
    }
}
