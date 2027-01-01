package com.ipvio.stream

import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.io.RandomAccessFile

/** One connection to the server of the film. [open] gives the bytes that follow, -1 = unknown. Used by one thread. */
interface ReserveLine<S> {
    fun open(request: S, position: Long): Long
    fun read(buffer: ByteArray, length: Int): Int
    fun close()
    val headers: Map<String, List<String>>
    val address: String?
}

/**
 * T-721: loads a movie or an episode ahead of the player, over one connection, into files on the storage; the player reads from there
 * ([ReserveDataSource]). A connection that ends is replaced while the reserve plays. Rules in [FilmReserveLogic]; no Android imports, covered by
 * FilmReserveTest.
 *
 * - The files lose their name as soon as they are open, so the system frees them with the app, also after a crash.
 * - A film may be read at two places by turns (sound far from the picture, an index at the end): each place is a [Window].
 * - The storage must never hold the film: no room, an error or a write that hangs switch the reserve [off], and the player goes on over its own
 *   connection.
 */
class FilmReserve<S : Any>(
    /** The folder for the files, null = none. Asked on the loading thread. */
    private val folder: () -> File?,
    private val usable: (File) -> Long,
    private val line: () -> ReserveLine<S>,
    private val note: (String) -> Unit = {},
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 }
) {
    private class Piece(val write: RandomAccessFile, val read: RandomAccessFile) {
        fun close() { runCatching { write.close() }; runCatching { read.close() } }
        /** Nothing more is written here: a large reserve has many files, and the app may only hold so many open. */
        fun whole() { runCatching { write.close() } }
    }

    /** Bytes [start] until [end] are there; [read] = where the player read last, [usedAt] = when. */
    private class Window(var start: Long) {
        var end = start
        var read = start
        var usedAt = 0L
        /** How often the player came here; from the second time on it reads at several places by turns. */
        var visits = 0
        val pieces = java.util.TreeMap<Long, Piece>()
    }

    /** A read of the player; the latest one is served, an older one ends. */
    inner class Reader internal constructor() {
        internal var pos = 0L
        internal var waits = false
        internal var closed = false
        /** Opens at [position]: the bytes that follow, -1 = unknown, [DIRECT] = the reserve is off. */
        fun open(request: S, position: Long): Long = openReader(this, request, position)
        /** Bytes read, -1 at the end, [DIRECT] = go on over an own connection at [position]. */
        fun read(buffer: ByteArray, offset: Int, length: Int): Int = readFor(this, buffer, offset, length)
        fun close() = closeReader(this)
        val position: Long get() = pos
    }

    private val lock = Object()
    private var name: String? = null
    private var file: String? = null
    private var run = 0
    private var thread: Thread? = null
    private var reader: Reader? = null
    private var leftAt = 0L
    private var request: S? = null
    private val windows = ArrayList<Window>()
    private var total = -1L
    private var failure: IOException? = null
    /** An error was handed to the player: nothing is asked until it comes back. */
    private var parked = false
    private var lineAt = -1L
    private var openedAt = -1L
    /** T-727: a connection was accepted and brought nothing, although bytes are missing: where, and how often in a row. */
    private var emptyAt = -1L
    private var empties = 0
    private var full = false
    private var off = false
    private var offAt = 0L
    private var offs = 0
    private var why = ReserveLook.NONE
    private var wanted = false
    private var writingSince = 0L
    private var lastData = 0L
    private var pace = 0.0
    private val rate = ArrivalRate()
    private var opens = 0
    private var hidden = 0
    private var room = 0L   // what the reserve may take, as last looked at
    /** T-726: longest write and read of the storage with this title (ms), for Diagnostics: whether the storage of a TV is quick enough. */
    @Volatile var writeMs = 0L
        private set
    @Volatile var readMs = 0L
        private set
    @Volatile var headers: Map<String, List<String>> = emptyMap()
        private set
    @Volatile var address: String? = null
        private set
    /** Switched off in the settings: the next title loads into the memory alone. */
    @Volatile var allowed = true

    // ---------------------------------------------------------------- the player screen

    /** The film [name] opens at [url]; null = none (Live TV, a file on the device, the player closes). The same film keeps what is loaded. */
    fun title(name: String?, url: String?) = synchronized(lock) {
        wanted = name != null && url != null
        val on = wanted && allowed
        if (!on || name != this.name) { clear(); total = -1L; off = false; offs = 0; opens = 0; hidden = 0; writeMs = 0L; readMs = 0L; rate.clear(); pace = 0.0; headers = emptyMap(); address = null }
        this.name = if (on) name else null
        file = if (on) ConnectionGateLogic.fileOf(url!!) else null
    }

    /** What was loaded is not kept (the app is in the background, or the player could not read it). The title stays. */
    fun drop() = synchronized(lock) { clear(); total = -1L }

    /** The viewer jumps: the places read until now are no longer in use. */
    fun jumped() = synchronized(lock) { windows.forEach { it.usedAt = 0L } }

    fun covers(url: String): Boolean = synchronized(lock) {
        if (file == null || file != ConnectionGateLogic.fileOf(url)) return false
        // T-725: the space was short or the storage hung a while ago; the player opens a connection anyway, so it costs none to try again
        if (off && offs < FilmReserveLogic.AGAIN && clock() - offAt >= FilmReserveLogic.AGAIN_MS) { clear(); off = false; note("Reserve: tried again") }
        !off
    }

    /** T-725: for the technical info: how it stands, bytes loaded ahead, bytes free on the device (asks the file system: not on the main thread). */
    fun look(): Triple<ReserveLook, Long, Long> {
        val stored = state().stored
        val (look, at) = synchronized(lock) { (if (!wanted) ReserveLook.NONE else if (!allowed) ReserveLook.SETTING else if (off) why else ReserveLook.ON) to dir }
        val free = if (look == ReserveLook.NONE) 0L else (at ?: folder())?.let(usable) ?: 0L
        return Triple(look, stored, free)
    }

    fun state(): FilmPatience.State = synchronized(lock) {
        val r = reader
        if (name == null || off || r == null) return FilmPatience.State(false)
        // Read at several places by turns: the one that was read most is the picture; all of them have to be there for the end
        val now = clock()
        val here = window(r.pos)
        val places = windows.filter { it !== here && it.usedAt > 0L && now - it.usedAt < SIDE_MS && it.read - it.start >= FilmReserveLogic.LOW }
        val main = places.maxByOrNull { it.read - it.start }?.takeIf { here == null || it.read - it.start > here.read - here.start }
        val from = main?.read ?: r.pos
        val done = total >= 0L && chainEnd(r.pos) >= total && places.all { chainEnd(it.read) >= total }
        FilmPatience.State(true, chainEnd(from) - from, total, rate.rate(), rate.knownMs, done, full, rate.recent())
    }

    /** Bytes per ms the film needs; from a good reserve on it loads calmly. 0 = not known. */
    fun needs(bytesPerMs: Double) = synchronized(lock) { pace = bytesPerMs }

    /** Still loading (false = all there, or no more fits). */
    val loading: Boolean get() = synchronized(lock) { !full && !parked && reader?.let { total < 0L || chainEnd(it.pos) < total } == true }

    /** Connections opened, drops the viewer did not see, bytes per ms. */
    fun facts(): Triple<Int, Int, Double?> = synchronized(lock) { Triple(opens, hidden, rate.rate()) }

    // ---------------------------------------------------------------- the player's loading thread

    fun reader() = Reader()

    private fun openReader(r: Reader, req: S, position: Long): Long = synchronized(lock) {
        if (off || file == null) return DIRECT.toLong()
        reader = r; r.pos = position; r.closed = false
        request = req; failure = null; parked = false
        (window(position) ?: windows.firstOrNull { it.end == position })?.let { it.visits++; it.usedAt = clock() }
        // The connection hangs: the player asks anew, so a new one is made; the old one ends by itself
        if (thread != null && lineAt >= 0L && !full && clock() - lastData > HANGS_MS) { leave(); lineAt = -1L }
        wake()
        while (true) {
            if (reader !== r || file == null) throw IOException(OVER)
            if (off) return DIRECT.toLong()
            if (window(position) != null || (openedAt == position && lineAt == position) || (total >= 0L && position == total)) break
            // Behind the end: the source itself knows the right error
            if (total >= 0L && position > total) return DIRECT.toLong()
            failure?.let { failure = null; throw it }
            wake()
            sleep(r)
        }
        if (total >= 0L) total - position else -1L
    }

    private fun readFor(r: Reader, buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        val n: Int
        val at: Long
        val piece: Piece
        synchronized(lock) {
            while (true) {
                if (reader !== r || file == null) throw IOException(OVER)
                val w = window(r.pos)
                if (w != null) {
                    piece = w.pieces[r.pos / FilmReserveLogic.PIECE] ?: throw IOException(OVER)
                    at = r.pos % FilmReserveLogic.PIECE
                    n = minOf(length.toLong(), w.end - r.pos, FilmReserveLogic.PIECE - at).toInt()
                    break
                }
                if (total >= 0L && r.pos >= total) return -1
                if (off) return DIRECT
                failure?.let { failure = null; throw it }
                if (writingSince > 0L && clock() - writingSince > WRITE_MS) { switchOff("the storage does not answer", ReserveLook.STORAGE); return DIRECT }
                wake()
                sleep(r)
            }
        }
        val began = clock()
        val got = synchronized(piece.read) { piece.read.seek(at); piece.read.read(buffer, offset, n) }
        readMs = maxOf(readMs, clock() - began)
        if (got <= 0) throw IOException(OVER)
        synchronized(lock) {
            window(r.pos)?.let { it.read = r.pos + got; it.usedAt = clock() }
            r.pos += got
            if (full) lock.notifyAll()
        }
        return got
    }

    private fun closeReader(r: Reader) = synchronized(lock) {
        r.closed = true
        if (reader === r) { leftAt = clock(); lock.notifyAll() }
    }

    private fun sleep(r: Reader) {
        r.waits = true
        lock.notifyAll()
        try { lock.wait(LOOK_MS) } catch (e: InterruptedException) { Thread.currentThread().interrupt(); throw InterruptedIOException() } finally { r.waits = false }
    }

    // ---------------------------------------------------------------- the loading thread

    /**
     * The loading thread is no longer wanted. T-726: it is woken as well: one that waited for a refusal to end (T-648) opened its connection for the film before
     * while the next one was already playing.
     */
    private fun leave() { run++; thread?.takeIf { it !== Thread.currentThread() }?.interrupt(); thread = null }

    private fun wake() {
        if (thread != null) { lock.notifyAll(); return }
        val n = run
        val before = last
        thread = Thread({ before?.let { runCatching { it.join(OLD_MS) } }; load(n) }, "film-reserve").apply { isDaemon = true; last = this; start() }
    }
    private var last: Thread? = null

    private fun load(mine: Int) {
        var l: ReserveLine<S>? = null
        var w: Window? = null
        var at = -1L
        var tries = 0
        var brought = 0L
        var empty = false   // the open connection has brought nothing yet
        var ticked = 0L   // since when the time counts for the arriving speed, 0 = it does not
        val buf = ByteArray(BLOCK)
        var calm = false
        fun shut() { l?.let { runCatching { it.close() } }; l = null; at = -1L }
        fun tick(bytes: Int) { val t = clock(); if (ticked > 0L) rate.add(t - ticked, bytes.toLong()); ticked = t }
        /** The connection ended. The player learns of it only when it has nothing left and the server brought nothing. */
        fun failed(e: IOException) {
            shut()
            synchronized(lock) {
                if (mine != run) return
                lineAt = -1L; openedAt = -1L
                if (brought >= GOOD_BYTES) tries = 0
                brought = 0L
                if (tries > 0 || opens == 0) {
                    if (reader?.waits == true) { failure = e; parked = true; tries = 0; ticked = 0L; lock.notifyAll(); return }
                }
                if (reader?.waits != true) hidden++
                val until = clock() + FilmReserveLogic.pauseMs(tries++)
                while (mine == run && !off && reader?.let { !it.waits && !it.closed } == true && clock() < until) lock.wait(minOf(LOOK_MS, until - clock()).coerceAtLeast(1L))
            }
        }
        /**
         * T-727: nothing came at [pos] although the length of the film is known. A busy server does that too, so it is believed only the third time;
         * before, one such answer counted as the end and cost the whole reserve. False = believed.
         */
        fun emptyAnswer(pos: Long): Boolean = synchronized(lock) {
            if (mine != run) return@synchronized true
            if (emptyAt != pos) { emptyAt = pos; empties = 0 }
            if (++empties >= EMPTIES) return@synchronized false
            shut(); lineAt = -1L; openedAt = -1L; hidden++; ticked = 0L
            val until = clock() + EMPTY_MS * empties
            while (mine == run && !off && clock() < until) lock.wait((until - clock()).coerceAtLeast(1L))
            true
        }
        try {
            while (true) {
                var fresh = false
                val pos: Long
                synchronized(lock) {
                    while (true) {
                        if (mine != run || off || file == null) return
                        val r = reader ?: return
                        if (r.closed && clock() - leftAt >= IDLE_MS) return
                        val t = if (parked) -1L else target(r, w, at)
                        if (t >= 0L) {
                            val open = appendable(w, t)
                            fresh = open?.pieces?.containsKey(t / FilmReserveLogic.PIECE) != true
                            if (!fresh || room(r)) { full = false; pos = t; break }
                            if (off) return
                            full = true
                        } else full = false
                        ticked = 0L
                        lock.wait(LOOK_MS)
                    }
                }
                if (l == null || at != pos) {
                    if (l != null) { shut(); synchronized(lock) { lineAt = -1L; openedAt = -1L } }
                    val next = line()
                    l = next
                    synchronized(lock) { lastData = clock() }
                    val rest = try { next.open(synchronized(lock) { request } ?: return, pos) } catch (e: IOException) { failed(e); continue }
                    if (rest == 0L && synchronized(lock) { total > pos }) {
                        if (emptyAnswer(pos)) continue
                        shut(); synchronized(lock) { if (mine == run) { total = pos; lineAt = -1L; openedAt = -1L; lock.notifyAll() } }
                        continue
                    }
                    synchronized(lock) {
                        if (mine != run) return
                        opens++
                        val all = if (rest >= 0L) pos + rest else -1L
                        if (total >= 0L && all >= 0L && all != total) {
                            // The server sends another file under the same address: nothing of the old one fits any more
                            note("Reserve: the server sends another file now"); val r = reader; clear(stop = false); total = all
                            if (r != null && r.pos != pos) { failure = IOException("another file"); parked = true }
                        } else if (all >= 0L) total = all
                        headers = next.headers; address = next.address
                        w = appendable(null, pos) ?: Window(pos).also { it.usedAt = clock(); windows.removeAll { o -> o.start == o.end && gone(o) }; windows.add(it) }
                        empty = true
                        at = pos; lineAt = pos; openedAt = pos; lastData = clock()
                        if (ticked == 0L) ticked = clock()
                        lock.notifyAll()
                    }
                }
                val into = w ?: continue
                if (!into.pieces.containsKey(pos / FilmReserveLogic.PIECE) && !newPiece(mine, into, pos)) return
                val n = try { l!!.read(buf, minOf(BLOCK.toLong(), FilmReserveLogic.PIECE - pos % FilmReserveLogic.PIECE).toInt()) } catch (e: IOException) { failed(e); continue }
                if (n < 0) {
                    if (empty && synchronized(lock) { total > pos } && emptyAnswer(pos)) continue
                    val ended = synchronized(lock) { if (total < 0L || empty) total = pos; lock.notifyAll(); pos >= total }   // empty: the file is shorter than announced
                    if (ended) { shut(); synchronized(lock) { lineAt = -1L; openedAt = -1L } } else failed(IOException("the connection ended early"))
                    continue
                }
                if (n == 0) continue
                val piece = synchronized(lock) { if (mine != run) return; writingSince = clock(); into.pieces[pos / FilmReserveLogic.PIECE] } ?: return
                val began = clock()
                try {
                    synchronized(piece.write) { piece.write.seek(pos % FilmReserveLogic.PIECE); piece.write.write(buf, 0, n) }
                } catch (e: IOException) {
                    shut()
                    synchronized(lock) { writingSince = 0L; if (mine == run) switchOff("the storage refuses (" + e.javaClass.simpleName + ")", ReserveLook.STORAGE) }
                    return
                }
                val wrote = clock() - began
                writeMs = maxOf(writeMs, wrote)
                brought += n; empty = false; emptyAt = -1L
                if (brought >= GOOD_BYTES) tries = 0
                synchronized(lock) {
                    writingSince = 0L
                    if (mine != run) return
                    if ((pos + n) % FilmReserveLogic.PIECE == 0L) piece.whole()
                    at = pos + n; into.end = at; lineAt = at; lastData = clock()
                    tick(n)
                    windows.removeAll { it !== into && it.start >= into.start && it.end <= into.end && it.end > it.start && gone(it) }
                    lock.notifyAll()
                    // Enough is there: load on at a steady pace, so that the decoder keeps its time
                    val r = reader
                    val ahead = if (pace > 0.0 && r != null) chainEnd(r.pos) - r.pos else 0L
                    val rests = ahead > pace * FilmReserveLogic.CALM_MS && ahead > 0L
                    // T-726: the picture goes first on the processor; without a good reserve the loading counts as much
                    if (rests != calm) { calm = rests; Thread.currentThread().priority = if (calm) Thread.NORM_PRIORITY - 1 else Thread.NORM_PRIORITY }
                    if (rests) {
                        // T-726: a storage that writes slowly gets as much time for the player's reads as it needed for the write
                        owed += maxOf(n / FilmReserveLogic.speed(pace, ahead, room), wrote.toDouble())
                        if (owed >= 20.0) { lock.wait(minOf(owed.toLong(), LOOK_MS)); owed = 0.0; ticked = clock() }
                    }
                }
            }
        } catch (e: InterruptedException) {
            // only the app itself could do that; the next read starts a new thread
        } catch (e: RuntimeException) {
            shut()
            synchronized(lock) { if (mine == run) { failure = IOException(e); parked = true; lock.notifyAll() } }
        } finally {
            shut()
            synchronized(lock) { if (mine == run) { lineAt = -1L; openedAt = -1L; full = false; if (thread === Thread.currentThread()) thread = null; lock.notifyAll() } }
        }
    }
    private var owed = 0.0

    /** Where the next bytes are wanted, -1 = nowhere. [w] and [at] = window and place of the open connection. */
    private fun target(r: Reader, w: Window?, at: Long): Long {
        val end = chainEnd(r.pos)
        val done = total in 0..end
        val ahead = end - r.pos
        if (w != null && at >= 0L && at != end && w in windows && (total < 0L || at < total)) {
            val there = w.end - maxOf(w.read, w.start)
            if (there < FilmReserveLogic.SIDE && (done || ahead >= FilmReserveLogic.LOW)) return at
            // By turns, and both places are empty: a part first, or every few kilobytes would cost a connection
            if (w.visits > 1 && w.usedAt > 0L && there < FilmReserveLogic.PART) return at
        }
        return if (done) -1L else end
    }

    /** The window that grows at [pos]. */
    private fun appendable(w: Window?, pos: Long): Window? = w?.takeIf { it in windows && it.end == pos } ?: windows.firstOrNull { it.end == pos }

    /** The window that holds [pos], the longest one. */
    private fun window(pos: Long): Window? { var best: Window? = null; for (w in windows) if (pos >= w.start && pos < w.end && (best == null || w.end > best.end)) best = w; return best }

    private fun chainEnd(pos: Long): Long { var p = pos; while (true) p = window(p)?.end ?: return p }

    internal val heldBytes: Long get() = held() * FilmReserveLogic.PIECE
    private fun held(): Int = windows.sumOf { it.pieces.size }

    /** Room for one more piece: other places first, the one unused for longest; then what was played. false = full. */
    private fun room(r: Reader): Boolean {
        val dir = place() ?: run { switchOff("no folder", ReserveLook.STORAGE); return false }
        val limit = FilmReserveLogic.limit(held() * FilmReserveLogic.PIECE, usable(dir))
        room = limit
        val back = FilmReserveLogic.back(limit)
        fun fits() = (held() + 1) * FilmReserveLogic.PIECE <= limit
        if (fits()) return true
        val now = clock()
        val chain = generateSequence(window(r.pos) ?: windows.firstOrNull { it.end == r.pos }) { window(it.end) }.toSet()
        val others = windows.filter { it !in chain }.sortedBy { it.usedAt }
        for (o in others) {
            if (now - o.usedAt < SIDE_MS && limit > 0L) continue
            // T-726: from its end, a piece at a time: after a jump by mistake the viewer comes back to what is left
            while (!fits() && o.pieces.isNotEmpty()) { val last = o.pieces.lastKey(); away(o.pieces.remove(last)!!); o.end = last * FilmReserveLogic.PIECE }
            if (o.end <= o.start) { gone(o); windows.remove(o) }
            if (fits()) return true
        }
        for (c in chain) while (!fits()) {
            val first = c.pieces.firstKey() ?: break
            val until = (first + 1) * FilmReserveLogic.PIECE
            if (until > r.pos - back || until > c.end) break
            away(c.pieces.remove(first)!!); c.start = until
        }
        if (fits()) return true
        // Nothing left for the player and no room to load it: it goes on without the storage
        if (chainEnd(r.pos) - r.pos < FilmReserveLogic.LOW) {
            for (o in windows.filter { it !in chain }) { gone(o); windows.remove(o) }
            if (!fits()) switchOff("not enough free space", ReserveLook.SPACE) else return true
        }
        return false
    }

    private var dir: File? = null
    private fun place(): File? = dir ?: folder()?.also { dir = it }

    private fun newPiece(mine: Int, w: Window, pos: Long): Boolean {
        val f = File(place() ?: return false, "r" + System.nanoTime())
        val p = try {
            f.parentFile?.mkdirs()
            val out = RandomAccessFile(f, "rw")
            try { Piece(out, RandomAccessFile(f, "r")) } catch (e: IOException) { out.close(); throw e }
        } catch (e: IOException) {
            synchronized(lock) { if (mine == run) switchOff("no file (" + e.javaClass.simpleName + ")", ReserveLook.STORAGE) }
            return false
        } finally { f.delete() }
        synchronized(lock) {
            if (mine != run || w !in windows) { p.close(); return mine == run }
            w.pieces.put(pos / FilmReserveLogic.PIECE, p)
            return true
        }
    }

    private fun switchOff(why: String, look: ReserveLook) {
        off = true; offAt = clock(); offs++; this.why = look; leave(); lineAt = -1L; full = false
        note("Reserve: off, $why")
        lock.notifyAll()
    }

    private fun gone(w: Window): Boolean { w.pieces.values.forEach { away(it) }; w.pieces.clear(); return true }

    /** Closing a large file without a name frees its blocks, which takes a moment on a slow storage: never on the caller's thread. */
    private fun away(p: Piece) { waste.add(p); if (waste.size == 1) Thread({ sweep() }, "film-reserve-free").apply { isDaemon = true }.start() }
    private val waste = ArrayList<Piece>()
    private fun sweep() { while (true) { val p = synchronized(lock) { waste.firstOrNull() } ?: return; p.close(); synchronized(lock) { waste.remove(p); if (waste.isEmpty()) return } } }

    private fun clear(stop: Boolean = true) {
        if (stop) { leave(); reader = null; lineAt = -1L; openedAt = -1L; full = false }
        windows.forEach { gone(it) }; windows.clear()
        failure = null; parked = false; writingSince = 0L
        lock.notifyAll()
    }

    companion object {
        /** Answer of a [Reader]: go on without the reserve. */
        const val DIRECT = -2
        private const val OVER = "the reserve belongs to another request"
        private const val BLOCK = 64 * 1024
        private const val GOOD_BYTES = 256 * 1024L
        private const val LOOK_MS = 500L
        private const val EMPTIES = 3
        private const val EMPTY_MS = 1_500L
        /** Nobody reads any more: the connection ends after this time. */
        const val IDLE_MS = 20_000L
        private const val HANGS_MS = 8_000L
        /** T-725: 8 s instead of 4: the storage of a cheap TV pauses for seconds, and leaving the reserve costs a new connection. */
        private const val WRITE_MS = 8_000L
        /** A new title waits this long at most until the connection of the one before has ended. */
        private const val OLD_MS = 2_000L
        /** A second place that was read this recently belongs to the film as it plays. */
        private const val SIDE_MS = 60_000L
    }
}
