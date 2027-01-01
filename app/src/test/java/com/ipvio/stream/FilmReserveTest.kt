package com.ipvio.stream

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** T-721: the reserve of a movie on the storage, against a server with habits. */
class FilmReserveTest {
    private val mb = 1024 * 1024
    private val dir = File(System.getProperty("java.io.tmpdir"), "reserve-" + System.nanoTime())
    private val notes: MutableList<String> = Collections.synchronizedList(ArrayList())
    private fun byteAt(p: Long): Byte = ((p * 31 + (p shr 12) * 7) and 0xff).toByte()

    /** [cut] = bytes after which every connection ends, 0 = never; [down] = the server refuses. */
    private inner class Server(val size: Long, @Volatile var cut: Long = 0L, @Volatile var delayMs: Long = 0L, val short: Long = size) {
        val asked: MutableList<Long> = Collections.synchronizedList(ArrayList())
        val open = AtomicInteger(); @Volatile var most = 0; @Volatile var down = false; @Volatile var hang = false; @Volatile var empty = 0; @Volatile var tells = false
        fun line() = object : ReserveLine<String> {
            private var pos = 0L; private var got = 0L; private var on = false; private var none = false
            override fun open(request: String, position: Long): Long {
                if (down) throw IOException("refused")
                asked += position; pos = position; got = 0L; on = true; most = maxOf(most, open.incrementAndGet()); none = empty > 0; if (none) empty--; return if (none && tells) 0L else if (none) -1L else size - position
            }
            override fun read(buffer: ByteArray, length: Int): Int {
                if (none) return -1
                while (hang) Thread.sleep(5)
                if (delayMs > 0) Thread.sleep(delayMs)
                if (cut > 0 && got >= cut) throw IOException("cut")
                val n = minOf(length.toLong(), short - pos).toInt(); if (n <= 0) return -1
                for (i in 0 until n) buffer[i] = byteAt(pos + i); pos += n; got += n; return n
            }
            override fun close() { if (on) { on = false; open.decrementAndGet() } }
            override val headers: Map<String, List<String>> = mapOf("Content-Type" to listOf("video/mp4"))
            override val address = "http://x/1.mp4"
        }
    }

    private var free = 5_000L * mb
    @Volatile private var later = 0L
    private var held: () -> Long = { 0L }
    private fun reserve(s: Server, folder: File? = dir) = FilmReserve<String>({ folder }, { free - held() }, s::line, { notes += it }, { System.nanoTime() / 1_000_000 + later }).apply { held = { heldBytes }; title("a", "http://x/1.mp4") }
    private fun until(what: String, ms: Long = 10_000, ok: () -> Boolean) { val end = System.currentTimeMillis() + ms; while (!ok()) { if (System.currentTimeMillis() > end) fail(what); Thread.sleep(5) } }

    private fun take(r: FilmReserve<String>.Reader, count: Long, block: Int = 50_000): Long {
        val buf = ByteArray(block); var left = count
        while (left > 0) {
            val at = r.position; val n = r.read(buf, 0, minOf(block.toLong(), left).toInt()); if (n < 0) return count - left
            for (i in 0 until n step 97) if (buf[i] != byteAt(at + i)) fail("wrong byte at " + (at + i)); left -= n
        }
        return count
    }

    @After fun clean() { dir.deleteRecursively() }

    @Test fun theWholeFilmArrivesOverOneConnection() {
        val s = Server(40L * mb); val f = reserve(s); val r = f.reader()
        assertEquals(40L * mb, r.open("q", 0)); assertEquals("video/mp4", f.headers["Content-Type"]!![0])
        until("loads ahead by itself") { f.state().stored == 40L * mb }; assertTrue(f.state().atEnd)
        assertEquals(40L * mb, take(r, 50L * mb)); assertEquals(-1, r.read(ByteArray(10), 0, 10)); assertEquals(listOf(0L), s.asked.toList())
        assertEquals("the files have no name", 0, dir.list()!!.size)
    }

    @Test fun droppedConnectionsAreReplacedUnseen() {
        val s = Server(40L * mb, cut = 3L * mb); val f = reserve(s); val r = f.reader(); r.open("q", 0)
        assertEquals(40L * mb, take(r, 50L * mb)); assertTrue(s.asked.size >= 13); assertEquals("one at a time", 1, s.most)
        assertEquals("each goes on where the last one ended", s.asked.sorted(), s.asked.toList())
    }

    @Test fun aServerThatIsGoneIsOnlyNoticedWhenNothingIsLeft() {
        val s = Server(60L * mb, cut = 20L * mb); val f = reserve(s); val r = f.reader(); r.open("q", 0)
        s.down = true; until("20 MB") { f.state().stored >= 20L * mb }
        assertEquals(20L * mb, take(r, 20L * mb))
        try { r.read(ByteArray(10), 0, 10); fail("the player has to learn of it") } catch (e: IOException) { assertEquals("refused", e.message) }
        r.close(); s.down = false; val again = f.reader(); assertEquals(40L * mb, again.open("q", 20L * mb)); assertEquals(40L * mb, take(again, 50L * mb))
    }

    @Test fun theFirstErrorIsToldAtOnce() {
        val s = Server(10L * mb).apply { down = true }; val r = reserve(s).reader()
        try { r.open("q", 0); fail() } catch (e: IOException) { assertEquals("refused", e.message) }
    }

    @Test fun aJumpBackIsServedFromTheStorage() {
        val s = Server(100L * mb); val f = reserve(s); val r = f.reader(); r.open("q", 0); until("all") { f.state().atEnd }
        take(r, 60L * mb); r.close(); f.jumped()
        val b = f.reader(); assertEquals(70L * mb, b.open("q", 30L * mb)); take(b, 10L * mb); assertEquals(1, s.asked.size)
    }

    @Test fun aJumpAheadOpensOnceAtThePlace() {
        val s = Server(2_000L * mb, delayMs = 2); val f = reserve(s); val r = f.reader(); r.open("q", 0); take(r, mb.toLong()); r.close(); f.jumped()
        val b = f.reader(); assertEquals(1_000L * mb, b.open("q", 1_000L * mb)); take(b, 2L * mb); assertEquals(listOf(0L, 1_000L * mb), s.asked.toList()); assertEquals(1, s.most)
        f.title(null, null)
    }

    @Test fun onlyTheAllowedRoomIsTakenAndThePlayedPartIsGivenUp() {
        free = 500L * mb   // 96 MB for the film
        val s = Server(300L * mb); val f = reserve(s); val r = f.reader(); r.open("q", 0); until("full") { f.state().full }
        assertEquals(96L * mb, f.state().stored); assertEquals(false, f.loading)
        assertEquals(300L * mb, take(r, 400L * mb, 500_000)); assertEquals("one connection, resting", 1, s.asked.size)
    }

    @Test fun withoutRoomThePlayerGoesItsOwnWay() {
        free = 100L * mb; val f = reserve(Server(10L * mb)); assertEquals(FilmReserve.DIRECT.toLong(), f.reader().open("q", 0)); assertTrue(!f.covers("http://x/1.mp4"))
        assertTrue(notes.any { "not enough free space" in it }); free = 5_000L * mb; f.title("b", "http://x/1.mp4"); assertTrue("the next film tries again", f.covers("http://x/1.mp4"))
    }

    /** T-725 */
    @Test fun aReserveThatSwitchedItselfOffIsTriedAgain() {
        free = 100L * mb; val u = "http://x/1.mp4"; val f = reserve(Server(40L * mb)); assertEquals(FilmReserve.DIRECT.toLong(), f.reader().open("q", 0))
        assertEquals(ReserveLook.SPACE, f.look().first); free = 5_000L * mb; assertTrue("not at once", !f.covers(u))
        later = FilmReserveLogic.AGAIN_MS; assertTrue(f.covers(u)); val r = f.reader(); assertEquals(20L * mb, r.open("q", 20L * mb))
        assertEquals(20L * mb, take(r, 30L * mb)); assertEquals(ReserveLook.ON, f.look().first)
        free = 0L; repeat(20) { later += FilmReserveLogic.AGAIN_MS; if (f.covers(u)) f.reader().open("q", 0) }
        assertEquals("not for ever", FilmReserveLogic.AGAIN, notes.count { "Reserve: off" in it }); f.title(null, null); assertEquals(ReserveLook.NONE, f.look().first)
    }

    @Test fun aStorageThatRefusesIsLeft() {
        dir.mkdirs(); val file = File(dir, "f").apply { writeText("x") }; val r = reserve(Server(10L * mb), file).reader()
        val n = r.open("q", 0); if (n != FilmReserve.DIRECT.toLong()) assertEquals(FilmReserve.DIRECT, r.read(ByteArray(10), 0, 10))
        assertTrue(notes.any { "Reserve: off" in it })
    }

    @Test fun soundFarFromThePictureNeedsFewConnections() {
        val s = Server(200L * mb); val f = reserve(s); var v = 0L; var a = 150L * mb
        repeat(60) {   // 1.5 MB of picture, then 100 KB of sound, each with a request of its own as the player does it
            val r = f.reader(); r.open("q", v); take(r, 1_500_000); r.close(); v += 1_500_000
            val q = f.reader(); q.open("q", a); take(q, 100_000); q.close(); a += 100_000
        }
        assertTrue("" + s.asked, s.asked.size <= 24); assertEquals(1, s.most)
    }

    /** T-727: a busy server accepts a connection and sends nothing, with or without a length: the film goes on with what is loaded. */
    @Test fun anEmptyAnswerIsNotTheEnd() {
        for (tells in listOf(false, true)) {
            val s = Server(40L * mb, cut = 10L * mb); s.tells = tells; val f = reserve(s); val r = f.reader(); r.open("q", 0); take(r, mb.toLong()); until("10 MB") { f.state().stored >= 8L * mb || s.asked.size > 1 }
            s.empty = 2; assertEquals(39L * mb, take(r, 50L * mb)); assertTrue("" + s.asked, s.asked.count { it == 0L } == 1); f.title(null, null)
        }
    }

    @Test fun aFileShorterThanAnnouncedEnds() {
        val r = reserve(Server(10L * mb, short = 6L * mb)).reader(); r.open("q", 0); assertEquals(6L * mb, take(r, 20L * mb)); assertEquals(-1, r.read(ByteArray(10), 0, 10))
    }

    @Test fun anotherTitleEndsTheOneBefore() {
        val s = Server(500L * mb, delayMs = 1); val f = reserve(s); val r = f.reader(); r.open("q", 0); take(r, 100_000)
        f.title("b", "http://x/2.mp4"); try { take(r, 500L * mb); fail() } catch (e: IOException) { }
        assertTrue(!f.covers("http://x/1.mp4")); until("the connection ends") { s.open.get() == 0 }
        val b = f.reader(); b.open("q", 0); take(b, 100_000); assertEquals(1, s.most); f.title(null, null); until("closed") { s.open.get() == 0 }
    }

    @Test fun aJumpEndsAWaitingRead() {
        val s = Server(50L * mb); val f = reserve(s); val r = f.reader(); r.open("q", 0); s.hang = true; var end: Throwable? = null
        val t = thread { try { take(r, 50L * mb) } catch (e: IOException) { end = e } }
        Thread.sleep(200); t.interrupt(); t.join(3_000); s.hang = false; assertTrue("" + end, end is java.io.InterruptedIOException)
    }

    @Test fun theLoadingCalmsDownWithAGoodReserve() {
        val s = Server(900L * mb); val f = reserve(s); f.needs(1_500.0); val r = f.reader(); r.open("q", 0)   // 60 s are 86 MB; then 6,000 bytes per ms
        until("60 s") { f.state().stored >= 90L * mb }; val before = f.state().stored; Thread.sleep(1_000); val more = f.state().stored - before
        assertTrue("$more", more in 3_000_000L..9_000_000L); f.title(null, null)
    }

    /** T-726: a server that would close a connection nobody reads from sees one that never rests. */
    @Test fun aNearlyFullReserveLoadsOnAtTheSpeedOfTheFilm() {
        free = (400L + 256) * mb; val s = Server(3_000L * mb); val f = reserve(s); f.needs(3_000.0); val r = f.reader(); r.open("q", 0)
        until("nearly full", 30_000) { f.state().stored >= 185L * mb }
        val end = System.currentTimeMillis() + 5_000; var next = System.currentTimeMillis()
        while (System.currentTimeMillis() < end) { take(r, 60_000); next += 20; Thread.sleep(maxOf(0L, next - System.currentTimeMillis())); assertTrue("never full", !f.state().full) }
        assertTrue("" + f.state().stored / mb, f.state().stored / mb in 175L..210L); assertEquals(1, s.asked.size); f.title(null, null)
    }

    /** T-726: the film before waits for a refusal to end when the viewer opens another one. */
    @Test fun aFilmThatIsLeftOpensNoConnectionAnyMore() {
        val opened: MutableList<String> = Collections.synchronizedList(ArrayList()); val s = Server(50L * mb)
        val f = FilmReserve<String>({ dir }, { free }, { val l = s.line(); object : ReserveLine<String> by l {
            override fun open(request: String, position: Long): Long {
                if (request == "old") try { Thread.sleep(3_000) } catch (e: InterruptedException) { throw java.io.InterruptedIOException() }
                opened += request; return l.open(request, position)
            } } })
        f.title("a", "http://x/1.mp4"); thread { runCatching { f.reader().open("old", 0) } }; Thread.sleep(300)
        f.title("b", "http://x/2.mp4"); val t = System.currentTimeMillis(); val r = f.reader(); r.open("new", 0); take(r, 100_000)
        assertTrue("at once", System.currentTimeMillis() - t < 1_500); Thread.sleep(3_200); assertEquals(listOf("new"), opened.toList()); f.title(null, null)
    }

    /** T-726: a jump by mistake does not cost all that was loaded. */
    @Test fun afterAJumpThePlaceBeforeIsGivenUpFromItsEnd() {
        free = (400L + 160) * mb; val s = Server(2_000L * mb); val f = reserve(s); val r = f.reader(); r.open("q", 0); until("full") { f.state().full }
        s.delayMs = 5; r.close(); f.jumped(); val b = f.reader(); b.open("q", 1_000L * mb); take(b, 20L * mb); b.close()
        f.jumped(); val c = f.reader(); c.open("q", mb.toLong()); take(c, 60L * mb); assertTrue("still there: " + s.asked, s.asked.none { it in 1L..61L * mb })
        f.title(null, null)
    }
}
