package com.ipvio.stream

/**
 * T-687: titles in the search of Movies and Series > Categories: the names of their two rows and the order of the hits.
 * No Android imports, covered by `FoundLogicTest`.
 */
object FoundLogic {
    const val MOVIES = "Filme gefunden"
    const val SERIES = "Serien gefunden"
    const val HINT = "Titel oder Kategorie"

    /** Titles are searched from this many characters on. */
    const val MIN = 2

    /** Pause in typing before the titles are searched: one search per word on a slow box, not one per letter. */
    const val PAUSE_MS = 400L

    /** Posters beside the row; the opened row shows every hit. */
    const val POSTERS = 120

    fun isFound(name: String): Boolean = name == MOVIES || name == SERIES

    fun wanted(area: Boolean, searching: Boolean, text: String): Boolean = area && searching && text.trim().length >= MIN

    /** Both rows, always at the same place, so nothing moves under the cursor when the hits arrive. The area's own kind first. */
    fun <T> rows(series: Boolean, movies: List<T>, shows: List<T>): List<Pair<String, List<T>>> {
        val m = MOVIES to movies; val s = SERIES to shows
        return if (series) listOf(s, m) else listOf(m, s)
    }

    /** 0 = the whole name, 1 = the name starts with the text, 2 = the text is inside, 3 = found in spite of a typing error. */
    private fun rank(name: String, text: String): Int = when {
        name == text -> 0
        name.startsWith(text) -> 1
        name.contains(text) -> 2
        else -> 3
    }

    /** Best hit first, otherwise the order of the playlist. [stop] may throw when the typing went on. */
    fun <T> best(items: List<T>, text: String, stop: () -> Unit = {}, name: (T) -> String): List<T> {
        val t = SearchIndex.norm(text)
        if (t.isEmpty() || items.size < 2) return items
        return items.mapIndexed { i, e -> if (i % 256 == 0) stop(); rank(SearchIndex.norm(name(e)), t) to e }
            .sortedBy { it.first }.map { it.second }
    }
}
