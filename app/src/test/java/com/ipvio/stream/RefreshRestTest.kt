package com.ipvio.stream

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** T-649: a refresh nobody waits for rests while a title plays. */
class RefreshRestTest {
    @Volatile private var player = false
    @Volatile private var ended = false
    @Volatile private var resting = false
    private val stops = AtomicInteger()
    private val rest = RefreshRest({ player }, { ended }, { stops.incrementAndGet() }, { resting = it }, CoroutineScope(SupervisorJob() + Dispatchers.Default), pollMs = 5)

    private fun until(what: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000L
        while (!what()) { if (System.nanoTime() > end) fail("waited too long"); Thread.sleep(2) }
    }

    @Test fun aLoadTheViewerWaitsForIsNeverHeldBack() = runBlocking {
        rest.begin(quiet = false); player = true
        rest.step()
        assertEquals("list", rest.requests { "list" })
        assertEquals(0, rest.rests)
        assertEquals(0, stops.get())
    }

    @Test fun nothingChangesWithoutAPlayer() = runBlocking {
        rest.begin(quiet = true)
        rest.step()
        assertEquals(1, rest.requests(again = true) { 1 })
        assertEquals(0, rest.rests)
        assertNull(RefreshRest.line(rest.rests, rest.restedMs))
    }

    @Test fun aStepWaitsUntilThePlayerCloses() {
        rest.begin(quiet = true); player = true
        val done = CountDownLatch(1)
        thread { rest.step(); done.countDown() }
        until { resting }
        assertFalse(done.await(50, TimeUnit.MILLISECONDS))
        player = false
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertFalse(resting)
        assertEquals(1, rest.rests)
        assertTrue(rest.restedMs >= 40)
    }

    @Test fun aStoppedRefreshEndsItsRestAndDoesNotTakeTheLockBack() {
        rest.begin(quiet = true); player = true
        var cancelled = false
        val t = thread { try { rest.step() } catch (e: CancellationException) { cancelled = true } }
        until { resting }
        ended = true
        t.join(5_000)
        assertTrue(cancelled)
        assertTrue(resting)   // still background work, so the viewer's action gets the lock
    }

    @Test fun requestsAreEndedForThePlayerAndRunAgainAfterIt() = runBlocking {
        rest.begin(quiet = true)
        val runs = AtomicInteger()
        val r = async(Dispatchers.Default) {
            rest.requests {
                if (runs.incrementAndGet() == 1) { while (!rest.stopped) delay(2); throw IOException("Canceled") }
                "list"
            }
        }
        until { runs.get() == 1 }
        player = true
        until { resting }
        assertTrue(stops.get() >= 1)
        delay(40)
        assertEquals("no request while the title plays", 1, runs.get())
        player = false
        assertEquals("list", r.await())
        assertEquals(2, runs.get())
        assertFalse(rest.stopped)
    }

    @Test fun anErrorOfTheProviderIsPassedOn() = runBlocking {
        rest.begin(quiet = true)
        var runs = 0
        try { rest.requests<Unit> { runs++; throw IOException("reset") }; fail() } catch (e: IOException) { assertEquals("reset", e.message) }
        assertEquals(1, runs)
    }

    @Test fun aHiddenFailureIsNotTakenForAnAnswer() = runBlocking {
        rest.begin(quiet = true)
        var runs = 0
        val r = rest.requests(again = true) {
            if (++runs == 1) { player = true; while (!rest.stopped) delay(2); player = false; emptyList() } else listOf("order")
        }
        assertEquals(listOf("order"), r)
    }

    @Test fun readingWhileRequestsRunEndsThemInsteadOfWaiting() = runBlocking {
        rest.begin(quiet = true)
        var runs = 0
        val r = rest.requests { if (++runs == 1) { player = true; try { rest.step() } finally { player = false } }; runs }
        assertEquals(2, r)
    }

    @Test fun withAllDataHereTheReadingWaitsAndNothingIsLost() = runBlocking {
        rest.begin(quiet = true)
        var runs = 0
        val r = rest.requests {
            runs++
            rest.allReceived()
            player = true
            thread { until { resting }; player = false }
            rest.step()
            assertFalse(rest.stopped)
            "list"
        }
        assertEquals("list", r)
        assertEquals(1, runs)
    }

    @Test fun whichLoadsRest() {
        assertTrue(RefreshRest.quiet(silent = true, scheduled = false, listShown = true))
        assertTrue(RefreshRest.quiet(silent = false, scheduled = true, listShown = true))
        assertFalse(RefreshRest.quiet(silent = false, scheduled = true, listShown = false))
        assertFalse(RefreshRest.quiet(silent = false, scheduled = false, listShown = true))
        assertTrue(RefreshRest.playerOpen(playing = true, foreground = true))
        assertFalse("Home key: the refresh goes on", RefreshRest.playerOpen(playing = true, foreground = false))
        assertEquals("Refresh: rested 2 times while a title played, 61 s in total", RefreshRest.line(2, 61_400))
    }

    /** T-689. */
    @Test fun whenTheGuideRests() {
        val hour = 3_600_000L
        assertTrue("a film, also without a guide", RefreshRest.guideRests(playerOpen = true, live = false, guideShown = false, ageMs = 0))
        assertTrue(RefreshRest.guideRests(playerOpen = true, live = true, guideShown = true, ageMs = 13 * hour))
        assertFalse("the viewer of a channel may wait for it", RefreshRest.guideRests(playerOpen = true, live = true, guideShown = false, ageMs = 0))
        assertFalse("the guide would run out", RefreshRest.guideRests(playerOpen = true, live = true, guideShown = true, ageMs = 25 * hour))
        assertFalse(RefreshRest.guideRests(playerOpen = false, live = false, guideShown = true, ageMs = 13 * hour))
        assertEquals("Guide: rested 1 times while a title played, 5 s in total", RefreshRest.line(1, 5_000, "Guide"))
    }

    @Test fun aPauseWaitsForTheEndOfTheTitle() = runBlocking {
        rest.begin(quiet = true); player = true
        val r = async(Dispatchers.Default) { rest.pause(); "on" }
        until { resting }
        assertFalse(r.isCompleted)
        player = false
        assertEquals("on", r.await())
    }
}
