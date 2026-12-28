package com.ipvio.stream

import com.ipvio.stream.LoadLook.Phase
import com.ipvio.stream.LoadSignLogic.Wait
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-647: the loading sign of movies and episodes. */
class LoadSignLogicTest {
    @Test
    fun theWaitingCircleMovesOnEveryDevice() {
        for (motion in 0..2) for (low in listOf(false, true)) for (off in listOf(false, true))
            assertTrue(LoopAnimLogic.waitMode(motion, low, off) != LoopAnimLogic.Mode.OFF)
        assertEquals(LoopAnimLogic.Mode.SMOOTH, LoopAnimLogic.waitMode(2, false, false))
        assertEquals(LoopAnimLogic.Mode.STEPPED, LoopAnimLogic.waitMode(2, false, true))
        // What a weak device really asks for: DevicePerf sets the motion to 0 there
        val weak = DevicePerfLogic.profile(DevicePerfLogic.AUTO, 0)
        assertEquals(LoopAnimLogic.Mode.STEPPED, LoopAnimLogic.waitMode(if (weak.reduceVisuals) 0 else 2, weak.smallImages, false))
        assertEquals(8, LoopAnimLogic.framesPerSecond(LoopAnimLogic.Mode.STEPPED, LoopAnimLogic.WAIT_STEP_MS))
    }

    @Test
    fun otherSignsKeepTheirRule() = assertEquals(LoopAnimLogic.Mode.OFF, LoopAnimLogic.mode(0, true))

    @Test
    fun theBufferCountsByTimeOrByMemory() {
        assertNull(LoadSignLogic.fill(0, 5_000, 9_000_000, 14_000_000))
        assertNull(LoadSignLogic.fill(100, 0, 0, 0))
        assertEquals(40, LoadSignLogic.fill(2_000, 5_000, 0, 0))
        assertEquals(75, LoadSignLogic.fill(1_000, 5_000, 10_500_000, 14_000_000))
        assertEquals(99, LoadSignLogic.fill(6_000, 5_000, 0, 0))
    }

    @Test
    fun aNormalJumpConnectsThenReceivesThenFills() {
        val s = LoadSign(); s.begin(Wait.JUMP, 0, 1_000_000)
        assertEquals(LoadLook(Phase.CONNECTING), s.look(500, 1_000_000, null, null, false))
        val a = s.look(1_000, 2_200_000, null, null, false)
        assertEquals(Phase.RECEIVING, a.phase); assertNull(a.percent); assertEquals(12L, a.tenths)
        assertEquals(24L, a.speedTenths)
        assertEquals(30, s.look(1_500, 2_900_000, null, 30, false).percent)
        assertEquals("never backwards", 30, s.look(2_000, 3_000_000, null, 20, false).percent)
    }

    @Test
    fun aServerThatStartsOverGoesOnIntoTheBuffer() {
        val s = LoadSign(); s.begin(Wait.JUMP, 0, 0)
        val seen = ArrayList<Int>()
        var t = 0L
        for (skip in listOf(0, 20, 60, 99)) { t += 500; val l = s.look(t, t * 1_000, skip, null, false); assertEquals(Phase.FROM_START, l.phase); seen += l.percent!! }
        for (fill in listOf(null, 0, 50, 99)) { t += 500; val l = s.look(t, t * 1_000, null, fill, false); assertEquals(Phase.RECEIVING, l.phase); seen += l.percent!! }
        assertEquals(seen.sorted(), seen)
        assertEquals(0, seen.first()); assertEquals(99, seen.last())
    }

    @Test
    fun withoutDataItCountsTheSeconds() {
        val s = LoadSign(); s.begin(Wait.START, 0, 0)
        assertEquals(Phase.CONNECTING, s.look(4_900, 0, null, null, true).phase)
        assertEquals(LoadLook(Phase.SILENT, silentS = 8), s.look(8_200, 0, null, null, true))
        assertEquals(Phase.RECEIVING, s.look(9_000, 500_000, null, 10, true).phase)
        assertEquals(6, s.look(15_000, 500_000, null, 10, true).silentS)
        assertEquals("the place reached comes back", 10, s.look(16_000, 600_000, null, null, true).percent)
    }

    @Test
    fun aNewConnectionStartsAtZero() {
        val s = LoadSign(); s.begin(Wait.REFILL, 0, 0)
        s.look(500, 1_000_000, null, 80, false)
        s.begin(s.wait, 1_000, 1_000_000)
        assertEquals(Wait.REFILL, s.wait)
        assertEquals(LoadLook(Phase.CONNECTING), s.look(1_500, 1_000_000, null, null, false))
    }

    @Test
    fun aWeakDeviceChangesTheTextLessOften() {
        assertEquals(1_000L, LoadSignLogic.paceMs(true)); assertEquals(500L, LoadSignLogic.paceMs(false))
        assertEquals(84L, LoadSignLogic.tenths(8_450_000, false))
        assertEquals(80L, LoadSignLogic.tenths(8_450_000, true))
        assertEquals(4L, LoadSignLogic.tenths(450_000, true))
        val s = LoadSign(); s.begin(Wait.JUMP, 0, 0)
        val a = s.look(1_000, 3_100_000, null, 30, true); val b = s.look(2_000, 3_900_000, null, 30, true)
        assertEquals("nothing to draw", a, b); assertNull(a.speedTenths)
    }

    @Test
    fun aVerySlowLineShowsNoZeros() {
        assertEquals(1L, LoadSignLogic.tenths(4_000, true)); assertEquals(0L, LoadSignLogic.tenths(0, false))
        val s = LoadSign(); s.begin(Wait.JUMP, 0, 0)
        val l = s.look(1_000, 40_000, null, 5, false).let { s.look(2_000, 80_000, null, 9, false) }
        assertEquals(1L, l.tenths); assertNull(l.speedTenths)
    }

    @Test
    fun numbersFollowTheLanguage() {
        assertEquals("8,4", LoadSignLogic.number(84, ','))
        assertEquals("12", LoadSignLogic.number(120, ','))
        assertEquals("0.0", LoadSignLogic.number(0, '.'))
    }

    @Test
    fun onlyRunningAttemptsKeepTheSign() {
        assertFalse(isRetryText(null)); assertFalse(isRetryText(PLAYER_STALLED)); assertFalse(isRetryText(PlayerLogic.MSG_FORMAT))
        assertTrue(isRetryText("Verbindung hängt – neuer Versuch (1/2)")); assertTrue(isRetryText("Serverfehler (502) – neuer Versuch (1)"))
    }
}
