package com.ipvio.stream

/**
 * T-285e: the stored trending list (TMDB, the day's trending movies and series in TMDB's order, T-741). Kept on the device so the
 * trending rows have it at the start instead of waiting for six network requests at every start. Pure
 * logic without Android imports (JVM tests).
 */
object TrendingLogic {
    /** First line of the file; another value (older or newer app) means the file is not used. */
    const val HEADER = "trending-v2"
    /** Older than this the stored list is not used any more: the row says "Top 10 today". */
    const val MAX_AGE_MS = 48L * 60 * 60 * 1000
    /** Older than this it is fetched again in the background, for the next start. */
    const val REFRESH_MS = 6L * 60 * 60 * 1000
    /** Wait after the start before that background fetch (the first screens get the network and CPU first). */
    const val REFRESH_DELAY_MS = 15_000L

    /** First line: version, time, language of the names ([lang]). Then one line per title in its order: "m" or "s", year, names. */
    fun encode(savedAt: Long, lang: String, t: Trends): String =
        buildString {
            append(HEADER).append('\t').append(savedAt).append('\t').append(lang).append('\n')
            for (tv in listOf(false, true)) for (x in t.of(tv))
                append(if (tv) 's' else 'm').append('\t').append(x.year?.toString().orEmpty()).append('\t').append(x.names.joinToString("\t")).append('\n')
        }

    /** The time it was saved and the titles, or null when the text is not a stored list of this version with names in [lang]. */
    fun decode(text: String, lang: String): Pair<Long, Trends>? {
        val lines = text.split('\n')
        val head = lines.first().split('\t')
        if (head.size != 3 || head[0] != HEADER || head[2] != lang) return null
        val at = head[1].toLongOrNull() ?: return null
        val m = ArrayList<TrendTitle>(); val s = ArrayList<TrendTitle>()
        for (l in lines.drop(1)) {
            val p = l.split('\t')
            val names = p.drop(2).filter { it.isNotBlank() }
            if (names.isEmpty()) continue
            when (p[0]) { "m" -> m; "s" -> s; else -> continue }.add(TrendTitle(names, p[1].toIntOrNull()))
        }
        return Trends(m, s).takeIf { !it.isEmpty() }?.let { at to it }
    }

    /** One title of TMDB's answer; null without a name. [date] = "2026-03-01" or empty. */
    fun title(names: List<String>, date: String?): TrendTitle? =
        names.map { LibMatch.norm(it) }.filter { it.isNotEmpty() }.distinct().takeIf { it.isNotEmpty() }?.let { TrendTitle(it, date?.take(4)?.toIntOrNull()) }

    /** A stored list is used when it is younger than [MAX_AGE_MS]. A time in the future (clock set back) is used too. */
    fun usable(savedAt: Long, now: Long): Boolean = savedAt > 0 && now - savedAt <= MAX_AGE_MS

    /** True when the stored list should be fetched again (older than [REFRESH_MS], or saved "in the future"). */
    fun needsRefresh(savedAt: Long, now: Long): Boolean = now - savedAt !in 0..REFRESH_MS

    /** Number of titles in the big picture's slideshow. */
    const val HERO_MAX = 6

    /**
     * The titles of the big picture that stay when its candidate list changes (the full list replaces the cached rows, the
     * trending list arrives): all [shown] ones, in their order, when every one of them is still a candidate and they were shown
     * on the same tab ([sameTab]); otherwise none. Fewer than [HERO_MAX] kept: the caller looks up more and appends them. Before,
     * the picture was cleared and looked up again, so it vanished or switched to another title a moment after it appeared.
     */
    fun keepHero(shown: List<String>, candidates: List<String>, sameTab: Boolean = true): List<String> =
        if (!sameTab || shown.isEmpty() || !candidates.toHashSet().containsAll(shown)) emptyList() else shown.take(HERO_MAX)

    /**
     * T-285f: the first titles of the big picture, picked while the home rows are composed: the first [max] candidates (in
     * their order) for which [hasPicture] is true. The caller passes a memory-only check (the stored index), so the pick costs
     * no file read and no network and the picture is drawn in the same frame as the rows. The lookup afterwards takes the same
     * titles first, so the picture does not change when it ends.
     */
    fun <T> quickPick(candidates: List<T>, max: Int = HERO_MAX, hasPicture: (T) -> Boolean): List<T> {
        val out = ArrayList<T>(max)
        for (c in candidates) {
            if (out.size >= max) break
            if (hasPicture(c)) out.add(c)
        }
        return out
    }
}
