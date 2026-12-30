package com.ipvio.stream

import com.ipvio.stream.AppPictureLogic.Answer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-692, T-695: what the decoder inside the app plays, and what stays with the device. */
class AppPictureLogicTest {
    private fun ask(mime: String?, w: Int = 640, h: Int = 352, codecs: String? = null, device: Boolean = false, turned: Boolean = false, locked: Boolean = false) =
        AppPictureLogic.answer(mime, codecs, 0, w, h, turned, locked) { device }

    @Test
    fun smallOldFormatsAlwaysStayInTheApp() {
        for (m in listOf("video/mp4v-es", "video/mp42", "video/mp43", AppPictureLogic.MS1, AppPictureLogic.WMV1, AppPictureLogic.WMV2, AppPictureLogic.WMV3, AppPictureLogic.VC1)) {
            assertEquals(m, Answer.YES, ask(m)); assertEquals(m, Answer.YES, ask(m, 1280, 720, device = true)); assertEquals(m, Answer.YES, ask(m, -1, -1))
        }
    }

    @Test
    fun largeOnesOnlyWhenTheDeviceHasNothing() {
        assertEquals(Answer.NO, ask("video/mp4v-es", 1920, 1080, device = true)); assertEquals(Answer.TRY, ask("video/mp4v-es", 1920, 1080))
        assertEquals(Answer.NO, ask("video/mp43", 3840, 2160))
        assertEquals("no overflow", Answer.NO, ask("video/mp43", 70_000, 70_000))
    }

    @Test
    fun h264OnlyWithTenBitUpTo720pAndNotWhenTheDeviceNamesIt() {
        assertEquals(Answer.YES, ask("video/avc", 1280, 720, "avc1.6E0028")); assertEquals(Answer.NO, ask("video/avc", 1280, 720, "avc1.6E0028", device = true))
        assertEquals(Answer.NO, ask("video/avc", 1280, 720, "avc1.640028")); assertEquals(Answer.NO, ask("video/avc", 720, 576, null))
        assertEquals("Full HD stays as it was", Answer.NO, ask("video/avc", 1920, 1080, "avc1.6E0028")); assertEquals(Answer.NO, ask("video/avc", -1, -1, "avc1.6E0028"))
    }

    @Test
    fun everythingElseIsLeftToTheDevice() {
        for (m in listOf(null, "video/hevc", "video/mpeg2", "audio/mpeg", AppPictureLogic.WMA2)) assertEquals(Answer.NO, ask(m))
        assertEquals(Answer.NO, ask("video/mp4v-es", turned = true)); assertEquals(Answer.NO, ask("video/mp4v-es", locked = true))
        assertTrue(AppPictureLogic.isSound(AppPictureLogic.WMA1)); assertFalse(AppPictureLogic.isSound("video/avc")); assertFalse(AppPictureLogic.isSound("audio/mpeg"))
    }

    @Test
    fun wideFilmsWithNarrowPixels() {
        assertEquals(1024, AppPictureLogic.shownWidth(720, 1f, 64, 45)); assertEquals(1024, AppPictureLogic.shownWidth(720, 64f / 45, 1, 1))
        assertEquals(720, AppPictureLogic.shownWidth(720, -1f, 0, 1)); assertEquals("nonsense in the file", 720, AppPictureLogic.shownWidth(720, 1f, 255, 1))
    }

    @Test
    fun picturesAreLeftOutOnlyAfterTwoBadWindows() {
        val r = AppPictureLogic.Relief()
        assertFalse(r.look(30, 20)); assertFalse("a good window in between", r.look(80, 20)); assertFalse(r.look(120, 30)); assertTrue(r.look(160, 40)); assertFalse("once", r.look(200, 50))
        val n = AppPictureLogic.Relief(); assertFalse(n.look(40, 10)); assertFalse("counters begin anew", n.look(0, 0)); assertFalse(n.look(40, 10)); assertTrue(n.look(80, 20))
    }

    @Test
    fun onlyTenBitTakesSeveralCores() { assertEquals(1, AppPictureLogic.threads("video/mp4v-es", 8)); assertEquals(4, AppPictureLogic.threads("video/avc", 8)); assertEquals(1, AppPictureLogic.threads("video/avc", 0)) }
}
