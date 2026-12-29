package com.ipvio.stream

/**
 * T-661: AVI files over 1 GB have further parts ("RIFF ... AVIX") behind the first one. Media3 reads the first only, so the film ended there and counted as
 * watched. Such files carry a list of small indexes for every stream in their header. Pure rules (no Android), covered by AviPartsLogicTest;
 * used by [AviPartsReader].
 */
object AviPartsLogic {
    /** One index of a stream: its place in the file, and how many ticks of the stream it covers. */
    class Entry(val offset: Long, val size: Int, val ticks: Long)

    /** A stream as its header describes it. Counted in units: pictures or pieces, with [sampleSize] > 0 bytes. */
    class Stream(val id: Int, val video: Boolean, private val scale: Long, private val rate: Long, val length: Long, val sampleSize: Int, val entries: List<Entry>) {
        private val perSecond = rate.toDouble() / scale * maxOf(1, sampleSize)
        fun timeUs(units: Long): Long = (units / perSecond * 1_000_000).toLong()
        fun units(timeUs: Long): Long = (timeUs / 1_000_000.0 * perSecond + 0.001).toLong()
        fun units(e: Entry): Long = e.ticks * maxOf(1, sampleSize)
        /** Some programs write the number of pieces where the ticks belong. Then every index before the place has to be read. */
        val reliable: Boolean = length > 0 && Math.abs(entries.sumOf { it.ticks } - length) <= length / 50 + 2
        val durationUs: Long get() = timeUs(maxOf(length, if (video) entries.sumOf { it.ticks } else 0L) * maxOf(1, sampleSize))
    }

    /** Places to begin at: [pos] = first byte of the piece, [units] before it. [total] = units in the whole index. */
    class Points(val pos: LongArray, val units: LongArray, val total: Long)

    /** The streams of a file with further parts, or null: one part, or no usable list of indexes. [len] valid bytes in [b]; [fileLength] -1 = unknown. */
    fun streams(b: ByteArray, len: Int, fileLength: Long): List<Stream>? {
        if (fileLength <= 0L || len < 12 || !AviIndexLogic.isId(b, 0, "RIFF")) return null
        val firstEnd = 8 + AviIndexLogic.u32(b, 4)
        if (firstEnd + 12 > fileLength) return null
        val out = ArrayList<Stream>()
        var p = 12L
        var id = -1
        var head = -1
        var entries: List<Entry> = emptyList()
        fun close() {
            val h = head
            head = -1
            if (h < 0) return
            val video = AviIndexLogic.isId(b, h, "vids")
            val scale = AviIndexLogic.u32(b, h + 20)
            val rate = AviIndexLogic.u32(b, h + 24)
            if ((video || AviIndexLogic.isId(b, h, "auds")) && scale > 0 && rate > 0)
                out += Stream(id, video, scale, rate, AviIndexLogic.u32(b, h + 32), if (video) 0 else AviIndexLogic.u32(b, h + 44).coerceIn(0, 1 shl 20).toInt(), entries)
        }
        while (p + 12 <= len) {
            val at = p.toInt()
            val size = AviIndexLogic.u32(b, at + 4)
            if (AviIndexLogic.isId(b, at, "LIST")) {
                if (AviIndexLogic.isId(b, at + 8, "movi")) break
                if (AviIndexLogic.isId(b, at + 8, "strl")) { close(); id++; entries = emptyList() }
                p += 12
                continue
            }
            if (AviIndexLogic.isId(b, at, "strh") && size >= 48 && at + 8 + 48 <= len) head = at + 8
            if (AviIndexLogic.isId(b, at, "indx") && at + 8 + 24 <= len) entries = list(b, at + 8, minOf(size, (len - at - 8).toLong()).toInt(), fileLength)
            p += 8 + size + (size and 1)
        }
        close()
        return out.takeIf { s -> s.all { it.entries.isNotEmpty() } && s.any { it.video && it.entries.any { e -> e.offset > firstEnd } } }
    }

    private fun list(b: ByteArray, at: Int, size: Int, fileLength: Long): List<Entry> {
        // four numbers per entry, "index of indexes"
        if (b[at].toInt() != 4 || b[at + 1].toInt() != 0 || b[at + 3].toInt() != 0) return emptyList()
        val n = minOf(AviIndexLogic.u32(b, at + 4), ((size - 24) / 16).toLong()).toInt()
        return (0 until n).mapNotNull { i ->
            val e = at + 24 + i * 16
            val offset = AviIndexLogic.u32(b, e) or (AviIndexLogic.u32(b, e + 4) shl 32)
            val bytes = AviIndexLogic.u32(b, e + 8)
            if (offset <= 0L || bytes !in 32..MAX_INDEX || offset + 32 > fileLength) null else Entry(offset, bytes.toInt(), AviIndexLogic.u32(b, e + 12))
        }
    }

    /** An index as it stands in the file, with its own 8 bytes of head. null = not understood. Kept: whole pictures; of the sound one place per half second. */
    fun points(b: ByteArray, len: Int, s: Stream): Points? {
        if (len < 32 || b[0] != 'i'.code.toByte() || b[1] != 'x'.code.toByte() || b[11].toInt() != 1) return null
        val stride = (b[8].toInt() or (b[9].toInt() shl 8)) * 4
        if (stride < 8) return null
        val n = minOf(AviIndexLogic.u32(b, 12), ((len - 32) / stride).toLong()).toInt()
        val base = AviIndexLogic.u32(b, 20) or (AviIndexLogic.u32(b, 24) shl 32)
        val pos = LongArray(n)
        val units = LongArray(n)
        var kept = 0
        var total = 0L
        val apart = s.units(500_000L)
        for (i in 0 until n) {
            val e = 32 + i * stride
            val size = AviIndexLogic.u32(b, e + 4)
            val key = size and 0x80000000L == 0L
            if (if (s.video) key else kept == 0 || total - units[kept - 1] >= apart) { pos[kept] = base + AviIndexLogic.u32(b, e) - 8; units[kept] = total; kept++ }
            total += if (s.sampleSize > 0) size and 0x7FFFFFFFL else 1L
        }
        return Points(pos.copyOf(kept), units.copyOf(kept), total)
    }

    /** A place to begin: first byte and units before it. */
    data class Place(val pos: Long, val units: Long)

    /** [need] = index to read first; else [place]. */
    class Found(val need: Int = -1, val place: Place? = null)

    /** Where stream [s] begins for [timeUs]: the last known place at or before it. [known] = the indexes read so far. */
    fun find(s: Stream, known: Array<Points?>, timeUs: Long): Found {
        val want = s.units(timeUs)
        var before = 0L
        var i = 0
        val starts = LongArray(known.size)
        while (i < known.size) {
            starts[i] = before
            val k = known[i]
            if (k == null && !s.reliable) return Found(i)
            val u = k?.total ?: s.units(s.entries[i])
            if (before + u > want || i == known.size - 1) break
            before += u
            i++
        }
        while (i >= 0) {
            val k = known[i] ?: return Found(i)
            val at = k.units.indexOfLast { starts[i] + it <= want }
            if (at >= 0) return Found(place = Place(k.pos[at], starts[i] + k.units[at]))
            i--
        }
        return Found(place = Place(0L, 0L))
    }

    /** What a piece of the film data is: the number of its stream, or -1 = something else to pass, -2 = no AVI any more. */
    fun streamOf(b: ByteArray): Int {
        if ((0..3).any { b[it] !in 32..126 }) return -2
        val d = (0..1).map { b[it] - '0'.code }
        val kind = String(b, 2, 2, Charsets.ISO_8859_1)
        return if (d.all { it in 0..9 } && kind in setOf("dc", "db", "wb")) d[0] * 10 + d[1] else -1
    }

    const val MAX_INDEX = 8L * 1024 * 1024
}
