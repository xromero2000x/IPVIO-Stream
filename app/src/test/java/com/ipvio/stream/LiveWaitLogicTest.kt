package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-667 (reserve after a gap), T-668 (connection limit, calm zapping), T-669 (channels that send nothing). */
class LiveWaitLogicTest {
    // T-667

    /** Looks every 5 s; [ahead] = reserve at each look. Returns at which looks the connection is left alone. */
    private fun looks(vararg ahead: Long) = LiveRefill().let { r -> ahead.mapIndexed { i, a -> r.grows(1_000L + i * 5_000L, true, a) } }

    @Test fun refill_aGrowingReserveIsLeftAlone_aDeadLineIsNot() {
        assertEquals(listOf(false, true, true, true), looks(0, 4_800, 9_600, 14_000))
        assertEquals(listOf(false, false, false), looks(300, 300, 300))
        // a trickle of less than half a second in five is a dead line too
        assertEquals(listOf(false, false, false), looks(0, 300, 600))
        // the line dies on the way: from then on the clock of the watchdog runs
        assertEquals(listOf(false, true, false, false), looks(0, 3_000, 3_000, 3_000))
    }

    @Test fun refill_endsAfterHalfAMinute_andStartsAgainForANewConnection() {
        val r = LiveRefill()
        val kept = (0..8).map { r.grows(it * 5_000L, true, it * 1_000L) }
        assertEquals(listOf(false, true, true, true, true, true, false, false, false), kept)
        r.restart()
        assertFalse(r.grows(60_000L, true, 0L))
        assertTrue(r.grows(65_000L, true, 1_000L))
        // the picture runs in between: the next gap has its own time
        assertFalse(r.grows(70_000L, false, 5_000L))
        assertFalse(r.grows(200_000L, true, 0L))
        assertTrue(r.grows(205_000L, true, 2_000L))
    }

    @Test fun refill_theLearnedLevelNoLongerHoldsAChannelBack() {
        for (tier in 0..2) {
            val plan = Mem.bufferPlan(tier)
            assertEquals(plan[3].toLong(), LiveRefill.refillMs(0, plan[3]))
            // the longest wait at real time ends before the watchdog and well inside the limit
            assertTrue(plan[3] < LiveRecoverLogic.stallMs(true))
        }
        // a size the viewer chose stays
        for (mode in 1..3) assertEquals(0L, LiveRefill.refillMs(mode, 5_000))
    }

    @Test fun refill_onlyAChannelThatRanBefore() {
        val s = 1_000_000L
        assertTrue(LiveRefill.enough(true, true, 5 * s, 5 * s, 1f))
        assertFalse(LiveRefill.enough(true, true, 5 * s, 4 * s, 1f))
        assertFalse("first start", LiveRefill.enough(true, false, 5 * s, 9 * s, 1f))
        assertFalse("movie", LiveRefill.enough(false, true, 5 * s, 9 * s, 1f))
        assertFalse("size chosen by the viewer", LiveRefill.enough(true, true, 0L, 60 * s, 1f))
    }

    // T-668

    @Test fun limit_namedByTheProvider_getsFiveCalmTriesThenTheMessage() {
        for (st in listOf(429, 458, 509)) {
            assertEquals(listOf(true, true, true, true, true, false), (0..5).map { LiveRecoverLogic.limitRetry(true, st, it, true) })
            assertTrue("any server", LiveRecoverLogic.limitRetry(true, st, 0, false))
            assertFalse("movies have the gate", LiveRecoverLogic.limitRetry(false, st, 0, true))
            assertFalse("never marked as broken", DeadLinkLogic.counts(st, false, true))
        }
        assertEquals(58_000L, (1..LiveRecoverLogic.CONNECTION_TRIES).sumOf { LiveRecoverLogic.limitDelayMs(it) })
        for (st in listOf(0, 200, 404, 500, 512)) assertFalse(LiveRecoverLogic.connectionLimit(st))
    }

    /** Presses at these times (ms); returns the presses that open a stream. */
    private fun opened(vararg at: Long): List<Int> {
        val c = ZapCalm()
        return at.indices.filter { i -> c.zapped(at[i]); val rest = c.take(); i == at.lastIndex || at[i + 1] - at[i] >= rest }
    }

    @Test fun zap_aSeriesOpensTheFirstAndTheLast() {
        assertEquals(listOf(0), opened(5_000))
        // eight presses, two a second: 8 streams before
        assertEquals(listOf(0, 7), opened(*LongArray(8) { 5_000L + it * 500L }))
        // key held down: only the last one
        assertEquals(listOf(19), opened(*LongArray(20) { 5_000L + it * 60L }))
        // a look at each channel for two seconds: all of them, with the short rest
        assertEquals(listOf(0, 1, 2), opened(0, 2_000, 4_000))
    }

    @Test fun zap_onlyAChangeOfChannelRests() {
        val c = ZapCalm()
        assertEquals(0L, c.take())
        c.zapped(10_000)
        assertEquals(ZapCalm.REST_MS, c.take())
        assertEquals("Try again", 0L, c.take())
        c.version()
        assertEquals("T-720: another version", ZapCalm.VERSION_REST_MS, c.take())
        assertEquals(0L, c.take())
        c.zapped(10_600)
        assertEquals(ZapCalm.SERIES_REST_MS, c.take())
    }

    // T-669

    private fun nothing(code: Int, status: Int = 0, http: Int = 200, bytes: Long = 0, event: Boolean = false) = SilentChannelLogic.nothing(code, status, http, bytes, event)

    @Test fun silent_anEmptyOrTextAnswer_noNetworkFaultAndNoVideo() {
        for (c in listOf(PlaybackErrorCodes.PARSING_CONTAINER_UNSUPPORTED, PlaybackErrorCodes.PARSING_CONTAINER_MALFORMED, PlaybackErrorCodes.PARSING_MANIFEST_MALFORMED)) {
            assertTrue(nothing(c)); assertTrue(nothing(c, bytes = 3_000))
            assertFalse("a real file the player cannot read", nothing(c, bytes = 400_000))
            assertFalse("no answer yet", nothing(c, http = 0))
        }
        assertFalse(nothing(PlaybackErrorCodes.IO_NETWORK_CONNECTION_FAILED))
    }

    @Test fun silent_a404OnlyForEventChannels() {
        assertTrue(nothing(2004, status = 404, event = true))
        assertFalse(nothing(2004, status = 404))
        for (st in listOf(401, 403, 458, 500)) assertFalse(nothing(2004, status = st, event = true))
    }

    @Test fun silent_isToldAfterThreeAnswersAndEndsAfterSomeMinutes() {
        val pauses = generateSequence(1) { it + 1 }.map { SilentChannelLogic.pauseMs(it) }.takeWhile { it >= 0 }.toList()
        assertEquals(SilentChannelLogic.MAX_TRIES - 1, pauses.size)
        assertTrue("told within 3 s", pauses.take(SilentChannelLogic.TELL_AFTER - 1).sum() < 3_000)
        assertTrue(pauses.sum() in 180_000L..300_000L)
        assertEquals(pauses.sorted(), pauses)
    }

    @Test fun event_channelsByNameOrCategory() {
        for (t in listOf("FR ★ DISNEY PPV 05", "FR ★ BEIN SPORTS MAX 4 4K  - EVENTS ONLY", "FR ★ L'ÉQUIPE LIVE 3 FHD", "FR ★ CANAL+ LIVE 12", "Événement 1", "event 7")) assertTrue(t, SilentChannelLogic.event(t, null))
        assertTrue(SilentChannelLogic.event("FR ★ DAZN 17:", "FR ❖ DAZN EVENTS"))
        for (t in listOf("FR ★ TF1 FHD", "FR ★ BEIN SPORTS 1", "Eventyr TV", "Live Music", "FR ★ 13EME RUE", "Seventh")) assertFalse(t, SilentChannelLogic.event(t, "FR ❖ GENERAL"))
        assertFalse(SilentChannelLogic.event("FR ★ TF1", null))
    }

    @Test fun hlsList_isKnownByItsFirstBytes() {
        val list = "xx#EXTM3U\n#EXT-X-VERSION:3".toByteArray()
        assertTrue(HlsAnswers.isList(list, 2, list.size - 2))
        assertFalse(HlsAnswers.isList(list, 0, list.size))
        assertFalse(HlsAnswers.isList(list, 2, 3))
        assertFalse(HlsAnswers.isList(list, 2, -1))
        HlsAnswers.note("http://a.test/u/p/77")
        assertTrue(HlsAnswers.knows("http://a.test/u/p/77"))
        assertTrue("backup server of the playlist", HlsAnswers.knows("http://b.test/u/p/77"))
        assertFalse(HlsAnswers.knows("http://a.test/u/p/78"))
        HlsAnswers.note("http://a.test/u/p/79.m3u8")
        assertFalse("says so itself", HlsAnswers.knows("http://a.test/u/p/79.m3u8"))
        assertFalse(HlsAnswers.knows("http://a.test"))
    }

    @Test fun texts_areTranslated() {
        for (t in listOf(CHANNEL_SILENT, CONNECTION_LIMIT)) {
            loadT669Texts()
            for (i in 1..15) assertNotEquals("$i", t, I18nCore.translate(t, i))
        }
    }
}
