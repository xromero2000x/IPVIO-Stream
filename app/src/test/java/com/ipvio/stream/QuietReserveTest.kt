package com.ipvio.stream

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

/** T-723: the reserve of a channel, and the seam in its sound. */
class QuietReserveTest {
    private var t = 1_000L
    private val q = QuietReserve().apply { restart() }
    private fun look(ahead: Long, loading: Boolean = true): Float { t += 1_000; return q.speed(t, ahead, loading) }

    @Test fun slowUntilSixSeconds_thenOneChangeOnly() {
        var ahead = 1_500L; var changes = 0; var last = 1f; var full = 0
        for (i in 1..3_600) { val s = look(ahead); if (s != last) { changes++; last = s }; if (s == 1f && full == 0 && i > 1) full = i; if (s != 1f) ahead += 30 }
        assertEquals(2, changes); assertEquals(1f, last); assertTrue("$full", full in 145..160); assertTrue(ahead in 6_000..6_200)
    }

    @Test fun serverThatGivesEnoughAtTheStart_needsNothing() { for (i in 1..100) assertEquals(1f, look(5_800)) }

    @Test fun onlyBelowThreeSeconds_andNotForOneLook_itBuildsAgain() {
        look(7_000); assertEquals(1f, look(3_500)); assertEquals(1f, look(2_900)); assertEquals(1f, look(3_100)); look(2_000)
        assertEquals(QuietReserve.SLOW, look(2_000))
    }

    @Test fun afterAFault_eightSeconds() { q.fault(); look(1_000); assertEquals(QuietReserve.SLOW, look(7_500)); look(8_100); assertEquals(1f, look(8_100)); q.restart(); assertEquals(6_000L, q.goalMs) }

    @Test fun playerThatMayHoldNoMore_stops() { look(3_500); look(4_000, loading = false); assertEquals(1f, look(4_000, loading = false)); assertEquals(1f, look(3_900)) }

    @Test fun serverThatStaysTooSlow_isNotFollowedForever() {
        var slow = 0; for (i in 1..900) if (look(1_000) != 1f) slow++
        assertTrue("$slow", slow in 299..305)
    }

    @Test fun onlyTheQuietSpeedIsQuiet() { assertTrue(QuietReserve.quiet(0.97f)); for (s in SPEEDS) assertFalse(QuietReserve.quiet(s)) }

    @Test fun theTextsExistInEveryLanguage() {
        Lang.registerDictionaries()
        for (key in listOf(QUIET_ON, QUIET_HELP)) for (code in I18nCore.CODES - "de") { val s = I18nCore.translate(key, I18nCore.CODES.indexOf(code)); assertNotNull(s); assertTrue(code, s != key) }
    }

    private fun feed(p: SeamProcessor, samples: IntArray, chunk: Int = 300): List<Int> {
        val o = ArrayList<Int>()
        for (c in samples.toList().chunked(chunk)) { val b = ByteBuffer.allocateDirect(c.size * 2).order(ByteOrder.nativeOrder()); c.forEach { b.putShort(it.toShort()) }; b.flip(); p.queueInput(b); assertFalse(b.hasRemaining()); p.output.let { while (it.hasRemaining()) o += it.getShort().toInt() } }
        return o
    }
    private fun SeamProcessor.end(): List<Int> { queueEndOfStream(); val o = ArrayList<Int>(); output.let { while (it.hasRemaining()) o += it.getShort().toInt() }; assertTrue(isEnded); return o }

    @Test fun soundPassesUnchanged_andLosesNoSample() {
        for (chunk in listOf(2, 300, 480, 5_000)) {
            val p = SeamProcessor { true }; p.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)); p.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)
            val s = IntArray(10_000) { it % 9_000 }; val o = feed(p, s, chunk); assertEquals(s.size - 480, o.size); assertEquals(s.take(o.size), o); assertEquals(480, p.end().size)
        }
    }

    @Test fun aChangeOfSpeed_fadesOutAndIn() {
        val p = SeamProcessor { true }; p.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)); p.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)
        feed(p, IntArray(4_000) { 10_000 }); val out = p.end(); assertEquals(0, out.last()); assertTrue(out.first() > 9_900)
        p.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT)
        val back = feed(p, IntArray(4_000) { 10_000 }); assertEquals(0, back.first()); assertEquals(10_000, back.last())
        for (l in listOf(out, back)) for (c in 0..1) l.filterIndexed { i, _ -> i % 2 == c }.zipWithNext { a, b -> assertTrue(kotlin.math.abs(a - b) < 100) }
        // a jump or another channel (no end before it) is not faded
        p.flush(androidx.media3.common.audio.AudioProcessor.StreamMetadata.DEFAULT); assertEquals(10_000, feed(p, IntArray(4_000) { 10_000 }).first())
    }

    @Test fun notForMovies_andNotForUndecodedSound() {
        val p = SeamProcessor { false }; p.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)); assertFalse(p.isActive)
        val f = SeamProcessor { true }; f.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)); assertFalse(f.isActive)
    }
}
