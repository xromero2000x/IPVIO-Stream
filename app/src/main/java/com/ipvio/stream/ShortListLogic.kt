package com.ipvio.stream

import kotlin.math.abs
import kotlin.math.max

/**
 * T-683: the provider sent a valid list that is much shorter than the last good one (subscription over, server overloaded). It must
 * not take the place of the stored titles. Compared per kind and only under the same conditions ([State.scope]: languages, content
 * types, categories). A list that stays that short is accepted after a while: then the provider really has less.
 * No Android imports.
 */
object ShortListLogic {
    /** Fewer lost entries than this are never a loss: small lists change a lot in percent. */
    const val MIN_LOST = 50
    /** So many alike short lists in a row, over at least [ACCEPT_MS], count as the provider's new list. */
    const val ACCEPT_TIMES = 3
    const val ACCEPT_MS = 24 * 3_600_000L

    /** [good] = the last list that was stored; [short] = the short one refused since [since], [times] in a row. */
    data class State(
        val scope: Long, val good: PlaylistCountLogic.TypeCounts,
        val short: PlaylistCountLogic.TypeCounts? = null, val times: Int = 0, val since: Long = 0L
    )

    fun encode(s: State): String = listOf(
        s.scope.toString(), PlaylistCountLogic.encode(s.good), s.short?.let { PlaylistCountLogic.encode(it) }.orEmpty(), s.times.toString(), s.since.toString()
    ).joinToString(";")

    /** null if missing or broken: then nothing is refused. */
    fun decode(s: String?): State? {
        val p = s?.split(';') ?: return null
        if (p.size != 5) return null
        return State(
            p[0].toLongOrNull() ?: return null, PlaylistCountLogic.decode(p[1]) ?: return null,
            if (p[2].isEmpty()) null else PlaylistCountLogic.decode(p[2]) ?: return null, p[3].toIntOrNull() ?: return null, p[4].toLongOrNull() ?: return null
        )
    }

    /** One kind (channels, movies or series) lost more than half and at least [MIN_LOST] entries. */
    fun muchShorter(good: PlaylistCountLogic.TypeCounts, now: PlaylistCountLogic.TypeCounts): Boolean =
        pairs(good, now).any { (g, n) -> g - n >= MIN_LOST && n.toLong() * 2 < g }

    private fun alike(a: PlaylistCountLogic.TypeCounts, b: PlaylistCountLogic.TypeCounts): Boolean =
        pairs(a, b).all { (x, y) -> abs(x - y) <= max(20, max(x, y) / 10) }

    private fun pairs(a: PlaylistCountLogic.TypeCounts, b: PlaylistCountLogic.TypeCounts) =
        listOf(a.live to b.live, a.movies to b.movies, a.series to b.series)

    /** null = the list is taken; otherwise it is refused and this is the state to remember. */
    fun refused(before: State?, scope: Long, now: PlaylistCountLogic.TypeCounts, nowMs: Long): State? {
        if (before == null || before.scope != scope || !muchShorter(before.good, now)) return null
        // A clock that was wrong and went back (box without a network at its start) begins the time anew
        val again = before.short != null && alike(before.short, now) && nowMs >= before.since
        val s = if (again) before.copy(short = now, times = before.times + 1) else before.copy(short = now, times = 1, since = nowMs)
        return if (s.times >= ACCEPT_TIMES && nowMs - s.since >= ACCEPT_MS) null else s
    }

    /** German texts are translation keys. */
    const val MSG = "Der Anbieter hat eine unvollständige Liste geliefert. Die bisherige Liste bleibt. Soll die neue trotzdem gelten: „Playlist komplett neu laden“."
    const val NOTICE = "Unvollständige Liste vom Anbieter. Die bisherige Liste bleibt."
}

/** T-684: the saved playlists could not be written (storage full). No Android imports. */
object ListWriteLogic {
    /** Below this much free storage the pictures are given up for the playlists. */
    const val LOW_BYTES = 20L * 1024 * 1024
    const val MSG = "Speicher voll: Die Playlists konnten nicht gespeichert werden. Bitte auf dem Gerät Platz schaffen."

    /** [write] gets true for the second try. True when it is stored. */
    fun store(write: (again: Boolean) -> Boolean, free: () -> Long, makeRoom: () -> Unit): Boolean {
        if (write(false)) return true
        if (free() < LOW_BYTES) makeRoom()
        return write(true)
    }
}
