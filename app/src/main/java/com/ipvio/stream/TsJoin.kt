package com.ipvio.stream

/**
 * T-722: joins the MPEG-TS of a new connection to the one before it, so that the player sees one stream. The clock in the stream (PCR) tells where the
 * old connection ended: what the server sends again is dropped, up to the very packet. No Android imports, covered by TsJoinTest. One loading thread.
 *
 * - The same clock value comes again: goes on with the packet after the last one that was given out. Nothing is missing, nothing twice.
 * - The new connection begins later: the missing time is told ([hole]); sound goes on at once, the picture with its next complete picture.
 * - Another clock (the server counts anew): nothing is dropped, the picture waits for a complete one; [TsSpliceLogic] joins the times.
 */
class TsJoin(private val now: () -> Long, private val hole: (Long) -> Unit = {}) {
    private enum class Mode { FIRST, SEEK, KEY, RUN }

    private val part = ByteArray(PACKET)
    private var have = 0
    private var out = ByteArray(64 * 1024)
    private var from = 0
    private var to = 0

    /** false = what comes is no MPEG-TS: given out as it is, never joined. */
    var ts = true
        private set
    /** The new connection does not carry the picture under the known number any more: it can not be joined. */
    var broken = false
        private set
    /** Packets given out since the last [begin]. */
    @Volatile var given = 0L
        private set

    private var mode = Mode.FIRST
    private var clockPid = -1
    private var clock = -1L
    private var since = 0
    private var skip = 0
    private var skipping = false
    private var dropped = false
    private var began = -1L
    private var picture = -1
    private var pictureSeen = false

    /** Bytes that wait to be taken. */
    val waiting get() = to - from

    /** A new connection follows. */
    fun begin() {
        have = 0; given = 0; skipping = false; dropped = false; pictureSeen = false; began = -1L
        mode = if (clock >= 0) Mode.SEEK else Mode.KEY
    }

    fun take(b: ByteArray, offset: Int, length: Int): Int {
        val n = minOf(length, to - from)
        System.arraycopy(out, from, b, offset, n)
        from += n
        return n
    }

    fun put(b: ByteArray, n: Int) {
        if (from == to) { from = 0; to = 0 }
        if (!ts) return write(b, 0, n)
        var i = 0
        while (i < n) {
            if (have == 0 && !startsPacket(b, i, n)) {
                // Some servers begin in the middle of a packet
                if (mode == Mode.FIRST && (0 until minOf(PACKET, n - PACKET)).none { startsPacket(b, it, n) }) { ts = false; return write(b, i, n - i) }
                i++; continue   // damaged: on to the next packet
            }
            val k = minOf(PACKET - have, n - i)
            System.arraycopy(b, i, part, have, k)
            have += k; i += k
            if (have == PACKET) { have = 0; packet() }
        }
    }

    private fun startsPacket(b: ByteArray, i: Int, n: Int) = b[i] == SYNC && (i + PACKET >= n || b[i + PACKET] == SYNC)

    private fun packet() {
        if (began < 0) began = now()   // the first packet, not the answer: a server may think for a while
        val pid = ((part[1].toInt() and 0x1F) shl 8) or (part[2].toInt() and 0xFF)
        val c = if (clockPid < 0 || pid == clockPid) clockOf(part) else -1L
        when (mode) {
            Mode.FIRST -> mode = Mode.RUN
            Mode.SEEK -> if (!seek(c)) return
            else -> {}
        }
        if (skipping) {
            if (skip == 0) { skipping = false; mode = Mode.RUN } else { skip--; return }
        }
        if (mode == Mode.KEY && waitsForKey(pid)) { if (c >= 0) { clock = c; since = 0 }; return }
        if (c >= 0) { clockPid = pid; clock = c; since = 0 } else since++
        if (picture < 0 && startsPicture()) picture = pid
        write(part, 0, PACKET)
        given++
    }

    /** Looks for the place where the old connection ended. true = this packet belongs to what follows. */
    private fun seek(c: Long): Boolean {
        if (now() - began > SEEK_MS && dropped) {   // the server is behind and sends in real time: shown twice is better than a stop
            mode = Mode.KEY; began = now(); return true
        }
        if (c < 0) { if (now() - began > SEEK_MS) broken = true; return false }   // the clock is not where it was
        val d = ahead(c, clock)
        when {
            d == 0L -> { skip = since; skipping = true; mode = Mode.RUN; return false }   // this one is known, and [since] more
            d in -FAR until 0L -> { dropped = true; return false }
            d in 1L until FAR -> {
                val ms = d / TICKS_MS
                if (ms <= SMALL_MS || dropped) mode = Mode.RUN
                else { mode = Mode.KEY; began = now(); hole((ms - PACE_MS) * 1000L) }
            }
            else -> { mode = Mode.KEY; began = now() }
        }
        return true
    }

    /** true = this packet of the picture is left out, a complete picture has not begun yet. */
    private fun waitsForKey(pid: Int): Boolean {
        if (picture < 0) { mode = Mode.RUN; return false }
        val late = now() - began > KEY_MS
        if (pid == picture) {
            pictureSeen = true
            if (late || startsKey()) { mode = Mode.RUN; return false }
            return true
        }
        if (late && !pictureSeen) broken = true
        return false
    }

    private fun payload(): Int = when ((part[3].toInt() shr 4) and 3) { 1 -> 4; 3 -> 5 + (part[4].toInt() and 0xFF); else -> PACKET }
    private fun u(i: Int) = part[i].toInt() and 0xFF
    private fun begins() = part[1].toInt() and 0x40 != 0

    private fun startsPicture(): Boolean {
        val p = payload()
        return begins() && p + 9 < PACKET && u(p) == 0 && u(p + 1) == 0 && u(p + 2) == 1 && u(p + 3) in 0xE0..0xEF
    }

    /** A complete picture begins: the mark of the stream, or H.264 / HEVC parameter sets or key picture, or an MPEG-2 sequence. */
    private fun startsKey(): Boolean {
        if (!startsPicture()) return false
        if (part[3].toInt() and 0x20 != 0 && u(4) > 0 && u(5) and 0x40 != 0) return true
        var i = payload(); i += 9 + u(i + 8)
        var first = -1
        while (i + 3 < PACKET) {
            if (u(i) == 0 && u(i + 1) == 0 && u(i + 2) == 1) {
                val x = u(i + 3)
                if (first < 0) first = x
                if (first == 0xB3 || first == 0xB8) return true
                if (first == 0) return false   // MPEG-2 picture without a sequence
                if (x and 0x80 == 0 && (x and 0x1F == 7 || x and 0x1F == 5 && x and 0x60 != 0 || (x shr 1).let { it in 16..21 || it in 32..33 } && u(i + 4) == 1)) return true
                i += 3
            }
            i++
        }
        return false
    }

    private fun write(b: ByteArray, offset: Int, n: Int) {
        if (to + n > out.size) out = out.copyOf(maxOf(out.size * 2, to + n))
        System.arraycopy(b, offset, out, to, n)
        to += n
    }

    companion object {
        const val PACKET = 188
        private const val SYNC: Byte = 0x47
        /** The clock counts 27 million a second and starts anew after 26.5 hours. */
        const val TICKS_MS = 27_000L
        const val WRAP = (1L shl 33) * 300L
        /** Further apart than this is another clock, not the same channel a little earlier or later. */
        const val FAR = 60_000L * TICKS_MS
        /** So long the repeated part may take to arrive; a server sends it at once. */
        const val SEEK_MS = 2_500L
        /** So long the picture waits for a complete one. */
        const val KEY_MS = 4_000L
        /** The clock comes at least every 100 ms: a step up to this is no hole. */
        const val SMALL_MS = 300L
        private const val PACE_MS = 40L

        /** How far [a] is ahead of [b], over the start of the count. */
        fun ahead(a: Long, b: Long): Long { val d = ((a - b) % WRAP + WRAP) % WRAP; return if (d >= WRAP / 2) d - WRAP else d }

        /** The clock in a packet, -1 = none. */
        fun clockOf(p: ByteArray): Long {
            if (p[3].toInt() and 0x20 == 0 || p[4].toInt() and 0xFF < 7 || p[5].toInt() and 0x10 == 0) return -1L
            fun u(i: Int) = p[i].toLong() and 0xFFL
            val base = (u(6) shl 25) or (u(7) shl 17) or (u(8) shl 9) or (u(9) shl 1) or (u(10) shr 7)
            return base * 300L + (((u(10) and 1L) shl 8) or u(11))
        }
    }
}
