package com.ipvio.stream

import com.ipvio.stream.BackgroundReleaseLogic.Resume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-157 (#209): the player releases its decoder after a while in the background (pure, no Android). */
class BackgroundReleaseLogicTest {

    @Test fun releasesWhenStillInBackgroundWithMedia() {
        assertTrue(BackgroundReleaseLogic.shouldRelease(stopped = true, released = false, mediaItemCount = 1))
    }

    @Test fun doesNotReleaseWhenTheAppCameBack() {
        assertFalse(BackgroundReleaseLogic.shouldRelease(stopped = false, released = false, mediaItemCount = 1))
    }

    @Test fun doesNotReleaseTwiceOrWithoutMedia() {
        assertFalse(BackgroundReleaseLogic.shouldRelease(stopped = true, released = true, mediaItemCount = 1))
        assertFalse(BackgroundReleaseLogic.shouldRelease(stopped = true, released = false, mediaItemCount = 0))
    }

    @Test fun delayIsLongerThanAQuickAppSwitch() {
        assertTrue(BackgroundReleaseLogic.DELAY_MS >= 5_000L)
    }

    @Test fun aShortTimeAwayKeepsTheLiveBuffer() {
        assertEquals(5 * 60_000L, BackgroundReleaseLogic.BUFFER_DELAY_MS)
        assertTrue(BackgroundReleaseLogic.BUFFER_DELAY_MS > BackgroundReleaseLogic.DELAY_MS)
    }

    @Test fun releasesTheLiveBufferOnlyInTheBackgroundWithTheDecoderReleased() {
        assertTrue(BackgroundReleaseLogic.shouldReleaseBuffer(stopped = true, released = true))
        assertFalse(BackgroundReleaseLogic.shouldReleaseBuffer(stopped = false, released = true))
        assertFalse(BackgroundReleaseLogic.shouldReleaseBuffer(stopped = true, released = false))
    }

    @Test fun aReleasedBufferIsNotStartedAgainInTheBackground() {
        assertFalse(BackgroundReleaseLogic.mayReconnect(bufferReleased = true, foreground = false))
        assertTrue(BackgroundReleaseLogic.mayReconnect(bufferReleased = true, foreground = true))
        assertTrue(BackgroundReleaseLogic.mayReconnect(bufferReleased = false, foreground = false))
    }

    @Test fun noteSaysWhenTheBufferWasReleased() {
        assertEquals("Player: live buffer released after 5 min in the background", BackgroundReleaseLogic.bufferReleasedNote())
    }

    @Test fun resumeDoesNothingWhenNothingWasReleased() {
        assertEquals(Resume.NONE, BackgroundReleaseLogic.onResume(released = false, live = true, archive = false))
    }

    @Test fun resumeReconnectsLiveWithoutArchive() {
        assertEquals(Resume.RECONNECT_LIVE, BackgroundReleaseLogic.onResume(released = true, live = true, archive = false))
    }

    @Test fun resumePreparesMoviesEpisodesAndArchive() {
        assertEquals(Resume.PREPARE, BackgroundReleaseLogic.onResume(released = true, live = false, archive = false))
        assertEquals(Resume.PREPARE, BackgroundReleaseLogic.onResume(released = true, live = true, archive = true))
    }

    /** T-704: a TV: [up] stands still while it sleeps. */
    private class Tv { var now = 100_000L; var up = 100_000L; val c = AwayClock({ now }, { up }); fun run(ms: Long) { now += ms; up += ms }; fun sleep(ms: Long) { now += ms } }

    @Test fun standbyCountsAlsoWhenTheTimerStoodStill() {
        val t = Tv(); t.c.paused(); t.run(200); t.c.stopped(); t.run(2_000); t.sleep(600_000); t.run(300)
        val away = t.c.back()
        assertTrue(away >= 600_000L)
        assertTrue(BackgroundReleaseLogic.overdue(released = false, mediaItemCount = 1, awayMs = away))
        assertFalse(BackgroundReleaseLogic.overdue(released = true, mediaItemCount = 1, awayMs = away))
        assertFalse(BackgroundReleaseLogic.overdue(released = false, mediaItemCount = 0, awayMs = away))
        assertEquals(0L, t.c.back())
    }

    @Test fun aSleepBeforeTheAppWasToldToStopCounts() {
        val t = Tv(); t.c.paused(); t.sleep(60_000); t.c.stopped(); t.run(100)
        assertTrue(t.c.back() >= 60_000L)
    }

    @Test fun aQuickSwitchOrAWindowInFrontKeepsThePlayer() {
        val t = Tv(); t.c.paused(); t.run(300); t.c.stopped(); t.run(5_000)
        assertFalse(BackgroundReleaseLogic.overdue(false, 1, t.c.back()))
        t.run(3_600_000); t.c.paused(); t.run(60_000)   // paused by a window of the system, never stopped
        assertEquals(0L, t.c.back())
    }

    @Test fun theSecondPictureIsOpenedAgainAfterStandby() {
        val s = SecondStreamState(); s.begin("a"); s.onPause(playWhenReady = true, failed = false); s.onStop(); s.onStart()
        assertTrue(s.overslept(1, 600_000L)); assertEquals(SecondStreamState.Back.OPEN, s.onResume(broken = false))
        s.onPause(playWhenReady = true, failed = false)
        assertFalse(s.overslept(1, 3_000L)); assertEquals(SecondStreamState.Back.PLAY, s.onResume(broken = false))
    }
}
