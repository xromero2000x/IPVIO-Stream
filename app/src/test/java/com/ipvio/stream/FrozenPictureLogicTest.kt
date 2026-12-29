package com.ipvio.stream

import com.ipvio.stream.FrozenPictureLogic.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrozenPictureLogicTest {
    /** [counts] = pictures finished at each look, every 2 seconds; [pos] = playback time at look i. The look that says "stands", or -1. */
    private fun looks(vararg counts: Int, pos: (Int) -> Long = { it * 2_000L }, playing: (Int) -> Boolean = { true }): Int {
        val f = FrozenPicture().apply { opened("a") }
        return counts.indices.firstOrNull { f.look(50_000 + it * 2_000L, pos(it), counts[it], playing(it)) } ?: -1
    }

    @Test
    fun aPictureThatStandsWhileTheSoundGoesOnIsNoticedAfterEightSeconds() {
        assertEquals(6, looks(0, 50, 100, 100, 100, 100, 100))
    }

    @Test
    fun whatIsNoHang() {
        assertEquals("a radio channel with a still", -1, looks(0, 1, 1, 1, 1, 1, 1, 1))
        assertEquals("one picture a second", -1, looks(0, 2, 4, 4, 4, 4, 4, 4))
        assertEquals("a slow decoder still finishes some", -1, looks(0, 50, 100, 101, 102, 103, 104, 105))
        assertEquals("playback time stands too", -1, looks(0, 50, 100, 100, 100, 100, 100, pos = { minOf(it, 2) * 2_000L }))
        assertEquals("a pause", -1, looks(0, 50, 100, 100, 100, 100, 100, playing = { it != 5 }))
        assertEquals("a jump back", -1, looks(0, 50, 100, 100, 100, 100, 100, pos = { if (it < 5) 60_000L + it * 2_000 else it * 2_000L }))
        assertEquals("no decoder", -1, looks(-1, -1, -1, -1, -1, -1, -1))
    }

    @Test
    fun aNewDecoderHasToShowMovingPicturesFirst() {
        assertEquals("counts from zero again and brings nothing", -1, looks(0, 50, 100, 3, 3, 3, 3, 3, 3))
        val f = FrozenPicture().apply { opened("a") }
        listOf(0, 50, 100).forEachIndexed { i, c -> f.look(i * 2_000L, i * 2_000L, c, true) }
        f.restarted()
        assertFalse((3..9).any { f.look(it * 2_000L, it * 2_000L, 100, true) })
    }

    @Test
    fun hangsAreCountedPerTitleAndForgottenAfterTenMinutes() {
        val f = FrozenPicture().apply { opened("a") }
        assertEquals(1, f.count(1_000)); f.opened("a"); assertEquals("another version of the title", 2, f.count(30_000)); assertEquals(3, f.count(60_000))
        assertEquals("ten minutes without one", 1, f.count(60_000 + FrozenPictureLogic.CALM_MS))
        f.opened("b"); assertEquals("another title", 1, f.count(700_000))
    }

    @Test
    fun theStepsOfATitle() {
        assertEquals(listOf(Step.RESTART, Step.LIGHTER, Step.TELL, Step.TELL), (1..4).map { FrozenPictureLogic.step(it, true) })
        assertEquals("the file would start from the beginning", Step.TELL, FrozenPictureLogic.step(1, false))
    }

    @Test
    fun theSoftwareDecoderOnlyWhereItCanFollow() {
        assertTrue(FrozenPictureLogic.softwareFits("video/avc", 1280, 720, true)); assertFalse(FrozenPictureLogic.softwareFits("video/avc", 1920, 1080, true))
        assertTrue(FrozenPictureLogic.softwareFits("video/avc", 1920, 1080, false)); assertFalse(FrozenPictureLogic.softwareFits("video/avc", 3840, 2160, false))
        assertFalse(FrozenPictureLogic.softwareFits("video/hevc", 1280, 720, false)); assertFalse("size unknown", FrozenPictureLogic.softwareFits("video/avc", 0, 0, false))
    }

    @Test
    fun theSoftwareDecoderStaysWithItsAddress() {
        val s = VideoDecoderSwitch()
        assertFalse(s.opens("a")); s.useSoftware("a"); assertFalse("the same one", s.opens("a")); assertTrue(s.opens("b")); assertFalse("off already", s.opens("a"))
        s.useSoftware("a"); assertTrue("the player is kept for later", s.opens(null))
    }

    @Test
    fun theMessageIsTranslated() {
        Lang.registerDictionaries()
        for (code in I18nCore.CODES - "de") assertTrue(code, I18nCore.translate(PICTURE_STANDS, I18nCore.CODES.indexOf(code)) != PICTURE_STANDS)
    }
}
