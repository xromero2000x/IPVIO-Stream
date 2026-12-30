package com.ipvio.stream

import java.io.IOException
import java.io.InterruptedIOException

/** T-722: what the player screen tells the reader of the channel on screen, and what it learns from it. */
class LiveLine(private val note: (String) -> Unit = {}, private val now: () -> Long = { System.nanoTime() / 1_000_000L }) {
    @Volatile private var address: String? = null
    /** The channel has played: only from then on an end is hidden. Before, every fault goes to the player as it always did. */
    @Volatile var started = false
        private set
    /** New connections since the channel was opened. */
    @Volatile var joins = 0
        private set
    @Volatile private var ahead = 0L
    @Volatile private var aheadAt = 0L
    @Volatile private var lateAt = 0L
    /** Seconds that never came, in microseconds, of the connection chain in use ([TsSpliceSwitch.holesUs]). */
    var hole: (Long) -> Unit = {}

    /** [address] opens as a channel; null = anything else (movie, catch-up, HLS, portal): read as before. */
    fun channel(address: String?) { this.address = address; started = false; joins = 0; ahead = 0L; lateAt = 0L }
    fun covers(address: String): Boolean = address == this.address
    fun playing() { if (address != null) started = true }
    fun ahead(ms: Long) { ahead = ms; aheadAt = now() }
    internal fun aheadNow(): Long = (ahead - (now() - aheadAt)).coerceAtLeast(0L)
    /** The new connection came after the picture had stopped. */
    fun late(): Boolean = lateAt != 0L && now() - lateAt < LiveLineLogic.LATE_MS
    internal fun joined(why: String, tookMs: Long) { joins++; lateAt = if (aheadNow() == 0L) now() else 0L; note(LiveLineLogic.line(joins, why, tookMs)) }
    internal fun lost(why: String) = note(LiveLineLogic.gaveUp(why))
    internal fun time() = now()
}

/**
 * T-722: a channel (MPEG-TS over http) that does not end. When the server closes, breaks or stops sending, the next connection is made here, on the loading thread, while the player plays what
 * it has; [TsJoin] puts the two together. Never two connections: the old one is closed first. What can not be hidden within [LiveLineLogic.GIVE_UP_MS] goes to the
 * player, which acts as before (queued copy, messages, another source). No Android imports, covered by LiveReaderTest.
 */
class LiveReader<S>(private val make: () -> ReserveLine<S>, private val line: LiveLine, private val status: (IOException) -> Int = { -1 }) {
    private val lock = Any()
    private var source: ReserveLine<S>? = null
    private var request: S? = null
    private val join = TsJoin(line::time) { line.hole(it) }
    private val buf = ByteArray(32 * 1024)
    private var opened = 0L
    private var brokenAt = 0L
    private var ends = 0
    /** A file with a length: read as it is. */
    private var direct = true
    @Volatile private var closed = false
    @Volatile private var reader: Thread? = null
    // The step the watch looks at: since when, and whether it is the answer to a new connection
    @Volatile private var since = 0L
    @Volatile private var answer = false
    private var cut = false

    val headers: Map<String, List<String>> get() = source?.headers ?: emptyMap()
    val address: String? get() = source?.address

    /** Length as the source gives it; only one without a length (-1) is a channel, else [direct] stays true. */
    fun open(request: S): Long {
        this.request = request
        val s = make(); source = s
        val n = s.open(request, 0L)
        opened = line.time()
        direct = n != -1L
        if (!direct) Thread(::watch, "LiveWatch").apply { isDaemon = true }.start()
        return n
    }

    fun read(b: ByteArray, offset: Int, length: Int): Int {
        reader = Thread.currentThread()
        if (direct) return source!!.read(buf, minOf(length, buf.size)).also { if (it > 0) System.arraycopy(buf, 0, b, offset, it) }
        while (true) {
            if (join.waiting > 0) return join.take(b, offset, length)
            var fault: IOException? = null
            val n = try { step(false) { source!!.read(buf, buf.size) } } catch (e: IOException) { fault = e; -1 } catch (e: RuntimeException) { fault = IOException(e); -1 }   // closed by the watch
            if (n > 0) {
                join.put(buf, n)
                if (join.waiting > 0) brokenAt = 0L
                if (!join.broken) continue
                line.lost("other numbers in the stream"); return -1
            }
            if (n == 0) continue
            if (closed || Thread.currentThread().isInterrupted) throw fault ?: InterruptedIOException()
            if (!line.started || !join.ts) { if (fault != null) throw fault; return -1 }
            val last = again(fault) ?: continue
            if (last.isPresent) throw last.get()
            return -1
        }
    }

    /** Runs [what] under the eyes of the watch. */
    private fun step(answering: Boolean, what: () -> Int): Int {
        synchronized(lock) { cut = false; answer = answering; since = line.time() }
        try { return what() } finally { synchronized(lock) { since = 0L } }
    }

    /** The next connection. null = it runs; otherwise what the player is told (empty = the end of the stream). */
    private fun again(first: IOException?): java.util.Optional<IOException>? {
        var fault = first
        val start = line.time()
        if (brokenAt == 0L) brokenAt = start
        val lasted = start - opened
        ends = if (lasted >= LiveRecoverLogic.STABLE_MS) 1 else ends + 1
        val why = if (cut) "nothing was sent" else if (first != null) "it broke" else "the server ended it"
        if (ends > LiveRecoverLogic.MAX_ENDS) { line.lost("too many ends"); return java.util.Optional.ofNullable(fault) }
        shut()
        var n = 0
        while (true) {
            val pause = LiveLineLogic.pauseMs(n, fault?.let { LiveRecoverLogic.connectionLimit(status(it)) } == true, lasted)
            if (line.time() + pause - brokenAt > LiveLineLogic.GIVE_UP_MS) { line.lost(why); return java.util.Optional.ofNullable(fault) }
            try { Thread.sleep(pause) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
            if (closed || Thread.currentThread().isInterrupted) throw InterruptedIOException()
            n++
            val s = make()
            synchronized(lock) { source = s }
            try {
                var size = 0L
                step(true) { size = s.open(request!!, 0L); 0 }
                if (size != -1L) { shut(); line.lost("the answer is no channel"); return java.util.Optional.empty() }
                opened = line.time()
                join.begin()
                line.joined(why, opened - start)
                return null
            } catch (e: IOException) { fault = e } catch (e: RuntimeException) { fault = IOException(e) }
            shut()
        }
    }

    private fun watch() {
        while (!closed) {
            try { Thread.sleep(LOOK_MS) } catch (e: InterruptedException) { return }
            val victim = synchronized(lock) {
                val t = since
                if (t == 0L || cut) null else {
                    val quiet = line.time() - t
                    val late = if (answer) quiet >= LiveLineLogic.ANSWER_MS else line.started && join.ts && LiveLineLogic.silent(quiet, line.aheadNow(), join.given == 0L)
                    // The player has given this channel up: a silent connection would stay open until its time is over
                    if (late || reader?.isInterrupted == true) { cut = true; source } else null
                }
            }
            if (victim != null) runCatching { victim.close() }
        }
    }

    private fun shut() { runCatching { source?.close() } }

    fun close() { closed = true; source?.close() }

    private companion object { const val LOOK_MS = 250L }
}
