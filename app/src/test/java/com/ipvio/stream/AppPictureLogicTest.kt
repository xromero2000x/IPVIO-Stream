package com.ipvio.stream

import com.ipvio.stream.AppPictureLogic.Answer
import com.ipvio.stream.AppPictureLogic.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-692, T-695, T-696, T-697: what the decoder inside the app plays, and what stays with the device. */
class AppPictureLogicTest {
    private fun ask(mime: String?, w: Int = 640, h: Int = 352, codecs: String? = null, device: Boolean = false, turned: Boolean = false, locked: Boolean = false, taken: Boolean = false) =
        AppPictureLogic.answer(mime, codecs, 0, w, h, turned, locked, taken) { device }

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
    fun h264OnlyWithTenBitAndNotWhenTheDeviceNamesIt() {
        assertEquals(Answer.YES, ask("video/avc", 1280, 720, "avc1.6E0028")); assertEquals(Answer.NO, ask("video/avc", 1280, 720, "avc1.6E0028", device = true))
        assertEquals(Answer.NO, ask("video/avc", 1280, 720, "avc1.640028")); assertEquals(Answer.NO, ask("video/avc", 720, 576, null))
        assertEquals("Full HD: another version first, else the app", Answer.TRY, ask("video/avc", 1920, 1080, "avc1.6E0028")); assertEquals(Answer.NO, ask("video/avc", 3840, 2160, "avc1.6E0033")); assertEquals(Answer.NO, ask("video/avc", -1, -1, "avc1.6E0028"))
    }

    @Test
    fun everythingElseIsLeftToTheDevice() {
        for (m in listOf(null, "video/av01", "video/dolby-vision", "audio/mpeg", AppPictureLogic.WMA2)) assertEquals(Answer.NO, ask(m))
        assertEquals(Answer.NO, ask("video/mp4v-es", turned = true)); assertEquals(Answer.NO, ask("video/mp4v-es", locked = true))
        assertTrue(AppPictureLogic.isSound(AppPictureLogic.WMA1)); assertFalse(AppPictureLogic.isSound("video/avc")); assertFalse(AppPictureLogic.isSound("audio/mpeg"))
    }

    @Test
    fun wideFilmsWithNarrowPixels() {
        assertEquals(1024, AppPictureLogic.shownWidth(720, 1f, 64, 45)); assertEquals(1024, AppPictureLogic.shownWidth(720, 64f / 45, 1, 1))
        assertEquals(720, AppPictureLogic.shownWidth(720, -1f, 0, 1)); assertEquals("nonsense in the file", 720, AppPictureLogic.shownWidth(720, 1f, 255, 1))
    }

    @Test
    fun formatsOfTodayOnlyWithoutADecoderOfTheDevice() {
        for (m in listOf("video/hevc", "video/x-vnd.on2.vp9", "video/mpeg2")) {
            assertEquals(m, Answer.YES, ask(m, 1920, 1080)); assertEquals(m, Answer.NO, ask(m, 1920, 1080, device = true)); assertEquals(m, Answer.NO, ask(m, 3840, 2160))
            assertEquals(m, Answer.NO, ask(m, -1, -1))
        }
        assertEquals("10 bit in Full HD is heavy", Answer.TRY, ask("video/hevc", 1920, 1080, "hvc1.2.4.L120.90")); assertEquals(Answer.YES, ask("video/hevc", 1280, 720, "hvc1.2.4.L120.90"))
    }

    @Test
    fun aStreamTheDeviceFailedOnIsTakenOver() {
        for (m in listOf("video/avc", "video/hevc", "video/mpeg2", "video/mp4v-es")) {
            assertEquals(m, Answer.YES, ask(m, 1920, 1080, device = true, taken = true)); assertEquals(m, Answer.NO, ask(m, 3840, 2160, device = true, taken = true))
        }
        assertEquals(Answer.NO, ask("video/av01", 1280, 720, taken = true)); assertEquals(Answer.NO, ask("video/avc", locked = true, taken = true))
        val l = AppPictureLoad(); assertFalse(l.taken); l.takeOver("a"); l.opens("a"); assertTrue(l.taken); l.opens("b"); assertFalse("the next stream belongs to the device again", l.taken)
        l.takeOver("a"); l.opens(null); assertFalse(l.taken)
    }

    @Test
    fun hdrProfilesShowTheSamePicture() {
        assertTrue(AppPictureLogic.deepProfile("video/hevc", 0x1000, listOf(1, 2))); assertFalse(AppPictureLogic.deepProfile("video/hevc", 2, listOf(1))); assertTrue("says nothing", AppPictureLogic.deepProfile("video/hevc", 2, emptyList()))
        assertTrue(AppPictureLogic.deepProfile("video/x-vnd.on2.vp9", 4, listOf(1, 0x1000))); assertFalse(AppPictureLogic.deepProfile("video/x-vnd.on2.vp9", 4, listOf(1, 2)))
        assertTrue(AppPictureLogic.deepProfile("video/avc", 16, listOf(8, 16))); assertFalse(AppPictureLogic.deepProfile("video/avc", 16, listOf(1, 2, 8)))
    }

    /** Feeds one window: [late] of 50 pictures come too late. */
    private class Feed(val r: AppPictureLogic.Relief) {
        private var shown = 0; private var lost = 0
        fun window(late: Int): Boolean { shown += 50 - late; lost += late; return r.look(shown, lost) }
    }

    @Test
    fun twoBadWindowsGoOneStepDownAndTheNextOneIsForCatchingUp() {
        val r = AppPictureLogic.Relief(); val f = Feed(r)
        assertFalse(r.look(10, 5))
        assertFalse(f.window(10)); assertFalse("a good window in between", f.window(0)); assertFalse(f.window(5)); assertTrue(f.window(5)); assertEquals(Step.PLAIN, r.step)
        assertEquals("first it makes up for the lag", Step.HALF, r.use)
        assertTrue("this window is not judged, however bad", f.window(50)); assertEquals(Step.PLAIN, r.step); assertEquals(Step.PLAIN, r.use)
        assertFalse(f.window(6)); assertTrue(f.window(6)); assertEquals(Step.SOME, r.step)
        assertTrue(f.window(30)); assertEquals(Step.SOME, r.use); assertFalse(f.window(6)); assertTrue(f.window(6)); assertEquals(Step.HALF, r.step)
        assertFalse(f.window(50)); assertFalse(f.window(10)); assertFalse("small gaps are not the end", f.window(10)); assertFalse(f.window(30)); assertTrue(f.window(30))
        assertEquals(Step.TOO_MUCH, r.step); assertFalse(f.window(50)); assertFalse(f.window(50)); assertEquals(Step.TOO_MUCH, r.use)
    }

    @Test
    fun farTooSlowSkipsAStepAndAJumpStartsAnew() {
        val r = AppPictureLogic.Relief(); assertFalse(r.look(25, 25)); assertTrue(r.look(50, 50)); assertEquals(Step.SOME, r.step); assertEquals(Step.HALF, r.use)
        val n = AppPictureLogic.Relief(); assertFalse(n.look(40, 10)); assertFalse("counters begin anew", n.look(0, 0)); assertFalse(n.look(40, 10)); assertTrue(n.look(80, 20))
    }

    @Test
    fun theNextTitleOfThisKindStartsWhereTheLastOneEndedUp() {
        val m = AppPictureLogic.StepMemory()
        val deep = m.kind("video/avc", true, 1920, 1080, 24f)
        val first = m.relief(deep); assertEquals(Step.ALL, first.step)
        val f = Feed(first); f.window(25); assertTrue(f.window(25)); m.keep(deep, first)
        assertEquals(Step.SOME, m.relief(deep).step); assertEquals("no catching up at the start", Step.SOME, m.relief(deep).use)
        for (other in listOf(m.kind("video/avc", false, 1920, 1080, 24f), m.kind("video/avc", true, 1280, 720, 24f), m.kind("video/hevc", true, 1920, 1080, 24f), m.kind("video/avc", true, 1920, 1080, 50f)))
            assertEquals(other, Step.ALL, m.relief(other).step)
        assertEquals("a film without a stated speed is one with 24", deep, m.kind("video/avc", true, 1920, 1080, -1f))
        val end = AppPictureLogic.Relief(Step.HALF); val e = Feed(end); e.window(50); assertTrue(e.window(50)); assertEquals(Step.TOO_MUCH, end.step); m.keep(deep, end)
        assertEquals("the next film gets its chance", Step.HALF, m.relief(deep).step)
    }

    @Test
    fun aStepUpIsTriedOnceAndTakenBackAfterOneBadWindow() {
        val m = AppPictureLogic.StepMemory(); val k = "x"
        val first = AppPictureLogic.Relief(); val a = Feed(first); a.window(25); a.window(25); m.keep(k, first)
        for (i in 1..40) a.window(0)
        assertEquals("not in the title that was slow", Step.SOME, first.step)
        val r = m.relief(k); val f = Feed(r)
        for (i in 1 until AppPictureLogic.CALM) assertFalse(f.window(0))
        assertTrue(f.window(0)); assertEquals(Step.PLAIN, r.step); m.keep(k, r)
        assertTrue(f.window(6)); assertEquals(Step.SOME, r.step); m.keep(k, r)
        for (i in 1..40) f.window(0)
        assertEquals(Step.SOME, r.step)
        val later = m.relief(k); val l = Feed(later); for (i in 1..40) l.window(0); assertEquals("once until the app is closed", Step.SOME, later.step)
    }

    @Test
    fun aGoodTryStays() {
        val r = AppPictureLogic.Relief(Step.PLAIN, true); val f = Feed(r)
        for (i in 1..AppPictureLogic.CALM) f.window(0)
        assertEquals(Step.ALL, r.step)
        for (i in 1..AppPictureLogic.CALM) f.window(0)
        assertFalse("later on one bad window is not enough", f.window(6)); assertEquals(Step.ALL, r.step)
    }

    @Test
    fun morePicturesAheadWhereMemoryAllows() {
        val mb = 1024L * 1024
        assertEquals(8, AppPictureLogic.ahead(1920, 1080, 200 * mb, false)); assertEquals(4, AppPictureLogic.ahead(1920, 1080, 100 * mb, false))
        assertEquals("a small picture needs little", 8, AppPictureLogic.ahead(1280, 720, 100 * mb, false))
        assertEquals(4, AppPictureLogic.ahead(1920, 1080, 2000 * mb, true)); assertEquals("size not known", 4, AppPictureLogic.ahead(-1, -1, 2000 * mb, false))
    }

    @Test
    fun severalCoresForTheFormatsOfToday() {
        assertEquals(1, AppPictureLogic.threads("video/mp4v-es", 8)); assertEquals(1, AppPictureLogic.threads("video/mpeg2", 8)); assertEquals(1, AppPictureLogic.threads("video/avc", 0))
        for (m in listOf("video/avc", "video/hevc", "video/x-vnd.on2.vp9")) assertEquals(m, 4, AppPictureLogic.threads(m, 8))
    }
}
