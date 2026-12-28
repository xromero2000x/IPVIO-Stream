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
        assertEquals(LoadLook(Phase.CONNECTING), s.look(500, 1_000_000, null, null))
        val a = s.look(1_000, 2_200_000, null, null)
        assertEquals("no invented percentage", LoadLook(Phase.PREPARING), a)
        assertEquals(30, s.look(1_500, 2_900_000, null, 30).percent)
        assertEquals("never backwards", 30, s.look(2_000, 3_000_000, null, 20).percent)
    }

    @Test
    fun aServerThatStartsOverGoesOnIntoTheBuffer() {
        val s = LoadSign(); s.begin(Wait.JUMP, 0, 0)
        val seen = ArrayList<Int>()
        var t = 0L
        for (skip in listOf(2, 20, 60, 99)) { t += 500; val l = s.look(t, t * 1_000, skip, null); assertEquals(Phase.FROM_START, l.phase); seen += l.percent!! }
        for (fill in listOf(null, 0, 50, 99)) { t += 500; val l = s.look(t, t * 1_000, null, fill); assertEquals(Phase.RECEIVING, l.phase); seen += l.percent!! }
        assertEquals(seen.sorted(), seen)
        assertEquals(1, seen.first()); assertEquals(99, seen.last())
    }

    @Test
    fun withoutDataItSaysThatTheServerTakesLong() {
        val s = LoadSign(); s.begin(Wait.START, 0, 0)
        assertEquals(Phase.CONNECTING, s.look(4_900, 0, null, null).phase)
        assertEquals(LoadLook(Phase.SILENT), s.look(8_200, 0, null, null))
        assertEquals(Phase.RECEIVING, s.look(9_000, 500_000, null, 10).phase)
        assertEquals("no number that stands still", LoadLook(Phase.SILENT), s.look(15_000, 500_000, null, 10))
        assertEquals("the place reached comes back", 10, s.look(16_000, 600_000, null, null).percent)
    }

    @Test
    fun aNewConnectionStartsAtZero() {
        val s = LoadSign(); s.begin(Wait.REFILL, 0, 0)
        s.look(500, 1_000_000, null, 80)
        s.begin(s.wait, 1_000, 1_000_000)
        assertEquals(Wait.REFILL, s.wait)
        assertEquals(LoadLook(Phase.CONNECTING), s.look(1_500, 1_000_000, null, null))
    }

    @Test
    fun aPercentageThatStandsStillTurnsIntoTheCircle() {
        val s = LoadSign(); s.begin(Wait.START, 0, 0)
        assertEquals("never 0 %", LoadLook(Phase.PREPARING), s.look(500, 100_000, null, 0))
        assertEquals(10, s.look(1_000, 200_000, null, 10).percent)
        for (t in 2_000L..8_000L step 1_000L) assertEquals(LoadLook(Phase.RECEIVING, 10), s.look(t, t * 1_000, null, 10))
        assertEquals(LoadLook(Phase.RECEIVING), s.look(9_000, 9_000_000, null, 10))
        assertEquals(LoadLook(Phase.RECEIVING, 11), s.look(10_000, 10_000_000, null, 11))
    }

    @Test
    fun theLongWayToTheTargetKeepsItsPercentage() {
        val s = LoadSign(); s.begin(Wait.JUMP, 0, 0)
        assertEquals(LoadLook(Phase.FROM_START), s.look(500, 100_000, 0, null))
        for (t in 1_000L..30_000L step 1_000L) assertEquals(LoadLook(Phase.FROM_START, 9), s.look(t, t * 1_000, 10, null))
    }

    @Test
    fun equalLooksDrawNothing() {
        assertEquals(1_000L, LoadSignLogic.paceMs(true)); assertEquals(500L, LoadSignLogic.paceMs(false))
        val s = LoadSign(); s.begin(Wait.JUMP, 0, 0)
        assertEquals(s.look(1_000, 3_100_000, null, 30), s.look(2_000, 3_900_000, null, 30))
    }

    @Test
    fun onlyRunningAttemptsKeepTheSign() {
        assertFalse(isRetryText(null)); assertFalse(isRetryText(PLAYER_STALLED)); assertFalse(isRetryText(PlayerLogic.MSG_FORMAT))
        assertTrue(isRetryText("Verbindung hängt – neuer Versuch (1/2)")); assertTrue(isRetryText("Serverfehler (502) – neuer Versuch (1)"))
    }
}
