package com.ipvio.stream

import com.ipvio.stream.UnevenPicture.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-690: a film that stutters while the sound goes on. */
class UnevenPictureLogicTest {
    private val memory = UnevenPicture.Memory()
    private val p = UnevenPicture(memory)
    private var now = 1_000L; private var pos = 60_000L; private var shown = 0; private var dropped = 0

    /** [seconds] of playback, one look every two seconds, with this many pictures a second. */
    private fun play(seconds: Int, good: Int, lost: Int, playing: Boolean = true): List<Verdict> = (1..seconds / 2).map {
        now += 2_000; pos += 2_000; shown += good * 2; dropped += lost * 2
        p.look(now, pos, shown, dropped, playing)
    }.filter { it != Verdict.NONE }

    private fun decoder() { shown = 0; dropped = 0; p.reset() }

    @Test fun aSmoothFilmIsLeftAlone() = assertEquals(emptyList<Verdict>(), play(600, 24, 0) + play(600, 23, 1))

    @Test fun aStutterOpensTheFilmAnewOnceAndIsToldOnce() {
        p.opened("a")
        assertEquals(listOf(Verdict.RESTART), play(14, 14, 10))
        decoder()
        assertEquals(listOf(Verdict.IN_VAIN), play(600, 14, 10))
    }

    @Test fun afterACureNothingMoreHappens() {
        p.opened("a")
        assertEquals(listOf(Verdict.RESTART), play(14, 14, 10))
        decoder()
        assertEquals(emptyList<Verdict>(), play(3_600, 24, 0))
        assertEquals(0, memory.inVain)
    }

    @Test fun aShortLoadOfTheDeviceIsNoStutter() {
        p.opened("a")
        for (i in 1..20) assertEquals(emptyList<Verdict>(), play(6, 14, 10) + play(12, 24, 0))
    }

    @Test fun aJumpOrAPauseBeginsAnew() {
        p.opened("a")
        for (i in 1..10) { assertEquals(emptyList<Verdict>(), play(8, 14, 10)); pos += 600_000 }
        for (i in 1..10) { assertEquals(emptyList<Verdict>(), play(8, 14, 10)); play(2, 0, 0, playing = false) }
    }

    @Test fun whatBelongsToTheOtherChecks() {
        assertTrue("stills up to Full HD: opened anew first", UnevenPicture.uneven(24, 96, 6_000))
        assertFalse("4K: a smaller version at once", UnevenPicture.uneven(24, 96, 6_000, large = true))
        assertTrue(UnevenPicture.uneven(100, 44, 6_000, large = true))
        assertFalse(UnevenPicture.uneven(0, 0, 6_000))
        assertTrue(UnevenPicture.uneven(100, 44, 6_000))
        assertFalse(UnevenPicture.uneven(130, 14, 6_000))
    }

    @Test fun aDeviceThatIsTooWeakIsNotInterruptedAgainAndAgain() {
        for (t in listOf("a", "b")) {
            decoder(); p.opened(t)
            assertEquals(listOf(Verdict.RESTART), play(14, 14, 10))
            decoder()
            assertEquals(listOf(Verdict.IN_VAIN), play(14, 14, 10))
        }
        decoder(); p.opened("c")
        assertEquals(emptyList<Verdict>(), play(600, 14, 10))
    }

    @Test fun anotherVersionOfTheSameTitleIsNotANewTitle() {
        p.opened("a"); play(14, 14, 10); decoder(); p.opened("a")
        assertEquals(listOf(Verdict.IN_VAIN), play(14, 14, 10))
    }
}
