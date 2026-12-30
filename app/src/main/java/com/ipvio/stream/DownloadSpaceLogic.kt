package com.ipvio.stream

/**
 * T-703: does a download fit? The question before the start and the look at the free space while it loads. Pure logic without Android, covered by
 * DownloadSpaceLogicTest.
 *
 * The app itself needs room: the playlists, the settings and the pictures stand on the same storage. So [KEEP] always stays free there. On an SD card or a USB
 * stick only a little stays free.
 */
object DownloadSpaceLogic {
    private const val MB = 1024L * 1024
    const val KEEP = 1024 * MB
    const val KEEP_CARD = 100 * MB
    /** Less than this free afterwards: the device can become slow. */
    const val TIGHT = 2048 * MB
    /** An answer smaller than this is no film (an error page, a short notice of the provider). */
    private const val FILM = MB
    /** So many episodes are asked for their size, one after the other; the rest is estimated. */
    const val ASK = 3

    enum class Verdict { FITS, TIGHT, TOO_BIG, UNKNOWN }

    /** [need] = size of all chosen titles, 0 = not known. [left] = free space afterwards, waiting downloads counted. [each] = expected size of one title. */
    data class Room(val verdict: Verdict, val need: Long, val free: Long, val left: Long, val keep: Long, val each: Long, val estimated: Boolean, val waiting: Boolean)

    fun keep(card: Boolean): Long = if (card) KEEP_CARD else KEEP

    /** The length a server names, 0 = none that can be believed. */
    fun size(length: Long, type: String?): Long = if (length < FILM || type?.startsWith("text/", true) == true) 0L else length

    /** Which of [count] episodes are asked: the first, the middle and the last one. */
    fun toAsk(count: Int): List<Int> = if (count <= ASK) (0 until count).toList() else listOf(0, count / 2, count - 1)

    /** [sizes] = answers for some of [count] titles, 0 = no answer. [free] = free bytes now, [reserved] = what the waiting downloads still take of it. */
    fun room(sizes: List<Long>, count: Int, free: Long, reserved: Long, card: Boolean): Room {
        val known = sizes.filter { it > 0L }
        val each = if (known.isEmpty()) 0L else known.sum() / known.size
        val need = if (known.size == count) known.sum() else each * count
        val left = free - reserved - need
        val keep = keep(card)
        val v = when {
            left < keep -> Verdict.TOO_BIG
            need <= 0L -> Verdict.UNKNOWN
            !card && left < TIGHT -> Verdict.TIGHT
            else -> Verdict.FITS
        }
        return Room(v, need, free, left, keep, each, need > 0L && (known.size < count), reserved > 0L)
    }

    /** What a download still takes: [length] of the file (0 or less = not known), else the size [asked] before the start. */
    fun rest(length: Long, asked: Long, loaded: Long): Long = ((if (length > 0L) length else asked) - loaded).coerceAtLeast(0L)

    enum class Stop { NO, /** this one does not fit */ TOO_BIG, /** the storage is nearly full */ FULL }

    /** While it loads. A quarter of [keep] is play for whatever else the device writes, so a download that was let in is not thrown out for a few pictures. */
    fun stop(free: Long, length: Long, loaded: Long, card: Boolean): Stop = when {
        free <= 0L -> Stop.NO   // the place does not answer (a stick was pulled out); a really full one ends the download with an error
        length <= 0L -> if (free < keep(card)) Stop.FULL else Stop.NO
        free - rest(length, 0L, loaded) < keep(card) / 4 * 3 -> Stop.TOO_BIG
        else -> Stop.NO
    }
}
