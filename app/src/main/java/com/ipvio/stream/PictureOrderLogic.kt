package com.ipvio.stream

/**
 * T-660: the times of pictures in files that store none (AVI, and MKV files made from an AVI). They number the pictures in the order of the file, but a
 * "B" picture is stored behind the later picture it is built from. Taken as they are, the later picture comes too late at the decoder's exit and the
 * player drops it: 12 to 17 pictures a second instead of 25. Here a picture and the B pictures behind it share their times in the order they are shown.
 * Pure rules (no Android), covered by PictureOrderLogicTest; used by [AviPictureTrack].
 */
class PictureOrder(private val emit: (Picture, Long) -> Unit) {
    /**
     * A picture of the file: [start] and [size] in the bytes of the track. [rank] = null: a picture shown behind all before it; else it is shown
     * before the last such picture, the lower rank first.
     */
    class Picture(val start: Long, val size: Int, val flags: Int, val rank: Int? = null)

    private val group = ArrayList<Picture>()
    /** The time each picture had in the file. */
    private val own = ArrayList<Long>()
    private val slots = ArrayList<Long>()
    private var last = Long.MIN_VALUE
    private var step = 40_000L

    /** More pictures than times so far: two pictures stood in one piece, and an empty piece will follow for the second ("packed" files). */
    val owed: Boolean get() = group.size > slots.size

    fun reset() { group.clear(); own.clear(); slots.clear(); last = Long.MIN_VALUE }

    /** The pictures of one piece of the file, which has the time [timeUs]. None = only its time counts. */
    fun piece(timeUs: Long, pictures: List<Picture>) {
        if (last != Long.MIN_VALUE && timeUs > last) step = timeUs - last
        last = timeUs
        if (pictures.isEmpty()) { slots += timeUs; return }
        pictures.forEachIndexed { i, p ->
            if (p.rank == null || group.size >= MAX) flush()
            group += p
            own += timeUs
            if (i == 0) slots += timeUs
        }
    }

    /** A picture that cannot be judged: as in the file. */
    fun asItIs(timeUs: Long, picture: Picture) { flush(); last = timeUs; emit(picture, timeUs) }

    fun flush() {
        val n = group.size
        if (n > 0) {
            // Times that do not rise were set by somebody who knew the order: nothing to do
            val rising = (1 until slots.size).all { slots[it] > slots[it - 1] }
            while (slots.size < n) slots += slots.last() + step
            // Shown first: the pictures with a rank, lowest first; last the one the group began with
            val shown = group.indices.sortedWith(compareBy({ group[it].rank == null }, { group[it].rank ?: 0 }))
            val at = LongArray(n)
            shown.forEachIndexed { place, i -> at[i] = slots[place] }
            group.forEachIndexed { i, p -> emit(p, if (rising) at[i] else own[i]) }
        }
        group.clear(); own.clear(); slots.clear()
    }

    private companion object { const val MAX = 17 }
}

/** T-660: what the bytes of an MPEG-4 picture (XviD, DivX) say. */
object Mpeg4Logic {
    /** The kind of a picture from the byte behind its mark: 0 = whole picture, 1 = built on an earlier one, 2 = B, 3 = like 1. */
    fun kind(b: Byte): Int = (b.toInt() and 255) shr 6

    /** Place of the mark 00 00 01 [id], or -1. */
    fun find(b: ByteArray, len: Int, id: Int, from: Int = 0): Int {
        for (i in from..len - 5) if (b[i] == 0.toByte() && b[i + 1] == 0.toByte() && b[i + 2] == 1.toByte() && (b[i + 3].toInt() and 255) == id) return i
        return -1
    }

    /**
     * "Packed" file: the encoder's name in the header ends in "p" (DivX503b1393p). A picture and the B picture shown before it stand in one piece, and
     * an empty piece follows. Many decoders only take one picture from a piece.
     */
    fun packed(b: ByteArray, len: Int): Boolean {
        var i = find(b, len, USER_DATA)
        while (i >= 0) {
            val s = String(b, i + 4, minOf(32, len - i - 4), Charsets.ISO_8859_1)
            if (NAME.find(s) != null) return true
            i = find(b, len, USER_DATA, i + 4)
        }
        return false
    }

    const val PICTURE = 0xB6
    private const val USER_DATA = 0xB2
    private val NAME = Regex("^DivX\\d+(Build|b)\\d+p")
    /** An empty piece is not larger than this. */
    const val EMPTY = 19
}

/** T-660: order of H.264 pictures, from the number each one carries (it starts over at [max]). */
class H264Order(private val max: Int) {
    private var anchor = 0
    private var fresh = true

    /** The numbers before a jump say nothing about those behind it. */
    fun jumped() { fresh = true }

    /** null = shown behind all before it, else the rank for [PictureOrder]. */
    fun rank(number: Int, startsAnew: Boolean): Int? {
        var d = (number - anchor) and (max - 1)
        if (d >= max / 2) d -= max
        if (startsAnew || fresh || d > 0) { anchor = number; fresh = false; return null }
        return d
    }
}
