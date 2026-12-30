package com.ipvio.stream

import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test

/** T-722: a channel that does not end for the player. */
class LiveReaderTest {
    private class Refused(val code: Int) : IOException("HTTP $code")
    /** One connection: gives [from] until [to], then [end]: -1 = closes, an exception = breaks, null = says nothing more until it is closed. */
    private class Conn(val from: Int, val to: Int, val end: Any?, val refuse: Int = 0, val length: Long = -1L)

    private val open = AtomicInteger(); private var most = 0; private var asked = 0
    private inner class Line(val c: Conn) : ReserveLine<String> {
        var data = ByteArray(0); var at = 0; var on = false; @Volatile var shut = false
        override fun open(request: String, position: Long): Long {
            asked++; if (c.refuse != 0) throw Refused(c.refuse)
            most = maxOf(most, open.incrementAndGet()); on = true; data = TestTs.packets(c.from, c.to).fold(java.io.ByteArrayOutputStream()) { a, b -> a.apply { write(b) } }.toByteArray(); return c.length
        }
        override fun read(buffer: ByteArray, length: Int): Int {
            if (at < data.size) { val n = minOf(length, 1316, data.size - at); System.arraycopy(data, at, buffer, 0, n); at += n; return n }
            (c.end as? IOException)?.let { throw it }
            if (c.end != null) return -1
            while (!shut) java.util.concurrent.locks.LockSupport.parkNanos(1_000_000L)
            throw IOException("closed")
        }
        override fun close() { if (on) { on = false; open.decrementAndGet() }; shut = true }
        override val headers = emptyMap<String, List<String>>(); override val address = "a"
    }
    private val notes = ArrayList<String>()
    private fun line() = LiveLine({ notes += it }).apply { channel("a"); playing() }
    private fun reader(line: LiveLine, conns: List<Conn>): LiveReader<String> { val i = conns.iterator(); return LiveReader({ Line(i.next()) }, line) { (it as? Refused)?.code ?: -1 } }
    private fun LiveReader<String>.until(last: Int): List<Int> { val o = java.io.ByteArrayOutputStream(); val b = ByteArray(5000); while (o.size() < last * 188) { val n = read(b, 0, b.size); if (n < 0) break; o.write(b, 0, n) }; return o.toByteArray().toList().chunked(188).map(TestTs::number) }

    @Test fun endAndBreak_areNotSeen_andNeverTwoConnections() {
        val l = line(); val r = reader(l, listOf(Conn(0, 500, -1), Conn(300, 900, IOException("reset")), Conn(700, 1500, -1)))
        assertEquals(-1L, r.open("a")); assertEquals((0 until 1500).toList(), r.until(1500)); r.close()
        assertEquals(1, most); assertEquals(2, l.joins); assertEquals(0, open.get()); assertEquals(2, notes.size)
    }

    @Test fun silentConnection_isReplacedAfterThreeSeconds() {
        val l = line(); val r = reader(l, listOf(Conn(0, 500, null), Conn(300, 900, -1))); r.open("a"); val t = System.nanoTime()
        assertEquals((0 until 900).toList(), r.until(900)); val s = (System.nanoTime() - t) / 1e9; r.close()
        assertTrue("$s", s in 2.9..5.5); assertEquals(1, most); assertTrue(notes[0].contains("nothing was sent"))
    }

    @Test fun refusals_areWaitedOut() {
        val r = reader(line(), listOf(Conn(0, 500, -1), Conn(0, 0, -1, refuse = 458), Conn(0, 0, -1, refuse = 458), Conn(300, 900, -1))); r.open("a")
        assertEquals((0 until 900).toList(), r.until(900)); r.close(); assertEquals(4, asked)
    }

    @Test fun beforeThePicture_faultsGoToThePlayer() {
        val l = LiveLine().apply { channel("a") }
        val r = reader(l, listOf(Conn(0, 10, -1))); r.open("a"); assertEquals(10, r.until(11).size); r.close(); assertEquals(1, asked)
        try { reader(l, listOf(Conn(0, 0, -1, refuse = 403))).open("a"); fail() } catch (e: Refused) { assertEquals(403, e.code) }
    }

    @Test fun lastingRefusal_reachesThePlayerWithItsCode() {
        val r = reader(line(), listOf(Conn(0, 500, -1)) + List(40) { Conn(0, 0, -1, refuse = 429) }); r.open("a"); r.until(500); val t = System.nanoTime()
        try { r.read(ByteArray(10), 0, 10); fail() } catch (e: Refused) { assertEquals(429, e.code) }
        assertTrue((System.nanoTime() - t) / 1e9 <= 12.5); assertTrue("$asked", asked <= 9); r.close()
    }

    @Test fun fileWithALength_isReadAsItIs() {
        val r = reader(line(), listOf(Conn(0, 50, -1, length = 9400L))); assertEquals(9400L, r.open("a")); assertEquals(50, r.until(60).size); r.close(); assertEquals(1, asked)
    }

    @Test fun zapWhileNothingComes_closesTheConnectionAtOnce() {
        val r = reader(line(), listOf(Conn(0, 100, null), Conn(0, 100, -1))); r.open("a"); var over = false
        val th = thread { try { r.until(200) } catch (e: IOException) { over = true } }
        Thread.sleep(300); th.interrupt(); th.join(1_500); assertTrue(over); assertEquals(1, asked); assertEquals(0, open.get()); r.close()
    }

    @Test fun rules() {
        assertFalse(LiveLineLogic.silent(2_900, 0)); assertTrue(LiveLineLogic.silent(3_000, 0)); assertFalse(LiveLineLogic.silent(4_000, 5_000)); assertTrue(LiveLineLogic.silent(4_500, 2_000)); assertFalse(LiveLineLogic.silent(4_500, 0, fresh = true)); assertTrue(LiveLineLogic.silent(10_000, 20_000))
        assertEquals("http://h/u/p/1", LiveLineLogic.address("http://h/u/p/1", true, false))
        assertNull(LiveLineLogic.address("http://h/u/p/1", false, false)); assertNull(LiveLineLogic.address("http://h/u/p/1", true, true)); assertNull(LiveLineLogic.address("http://h/u/p/1.m3u8", true, false))
    }

    /** Time that never came is left out once per track; sound and picture keep their distance. */
    @Test fun hole_soundAndPictureGoOnTogether() {
        val s = 1_000_000L; val tl = TsSpliceLogic.Timeline().apply { active = true }; val a = tl.addTrack(true, false); val v = tl.addTrack(false, true)
        for (i in 0..50) { tl.map(v, i * 40_000L + s); tl.map(a, i * 40_000L) }
        // 3 s are missing; the sound comes back first, the picture a second later
        assertEquals(51 * 40_000L, tl.map(a, 51 * 40_000L + 3 * s, 3 * s))
        for (i in 52..76) tl.map(a, i * 40_000L + 3 * s, 3 * s)
        assertEquals(76 * 40_000L + s, tl.map(v, 76 * 40_000L + 4 * s, 3 * s))
        // the next hole
        assertEquals(77 * 40_000L, tl.map(a, 77 * 40_000L + 5 * s, 5 * s)); assertEquals(0, tl.jumps)
        tl.reset(); assertEquals(5 * s, tl.map(a, 5 * s, 0L))
    }
}
