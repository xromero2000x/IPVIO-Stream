package com.ipvio.stream

/** A title of TMDB's trending list: its [names] (the app's language and the original, each as [LibMatch.norm]) and the year of release. */
data class TrendTitle(val names: List<String>, val year: Int?)

/** T-741: TMDB's trending titles of the day, each list in TMDB's order (the first is number 1). */
class Trends(val movies: List<TrendTitle>, val series: List<TrendTitle>) {
    val size: Int get() = movies.size + series.size
    fun isEmpty(): Boolean = size == 0
    fun of(tv: Boolean): List<TrendTitle> = if (tv) series else movies

    companion object { val EMPTY = Trends(emptyList(), emptyList()) }
}

/**
 * T-741: finds TMDB's trending titles in a playlist. Providers write "FR \u2605 Title 2026" or "FR \u2605 Title - 2026": the mark and the year are
 * part of [Item.title]. Instead of taking every name of the playlist apart, all ways a provider may write a trending title are built
 * ([keys]) and compared with the title key ([LibMatch.norm]), which the database has an index for. Pure logic, no Android imports.
 */
object TopLogic {
    /** Titles in the row of Home. */
    const val ROW = 10
    /** Fewer titles than this are no ranking: no row. */
    const val MIN = 3
    private const val MARKS_MAX = 16
    private const val MARK_SAMPLE = 3_000

    /** The marks in front of the names ("FR \u2605" gives "fr", two marks are one), the most frequent first, and always "" (no mark). */
    fun marks(vararg lists: List<Item>): List<String> {
        val count = HashMap<String, Int>()
        for (l in lists) {
            val step = maxOf(1, l.size / MARK_SAMPLE)
            for (i in l.indices step step) {
                var rest = l[i].title
                var mark = ""
                while (mark.length < 12) { val m = MatchLogic.symbolMark(rest) ?: break; mark += LibMatch.norm(m.code); rest = rest.substring(m.end) }
                if (mark.isNotEmpty()) count.merge(mark, 1, Int::plus)
            }
        }
        return listOf("") + count.entries.sortedWith(compareBy({ -it.value }, { it.key })).take(MARKS_MAX).map { it.key }
    }

    /** Every title key a provider may use for [t]: with each of [marks], without a year and with the year of release, one before and one after. */
    fun keys(t: TrendTitle, marks: List<String>): List<String> {
        val years = listOf("") + (t.year?.let { y -> listOf("$y", "${y - 1}", "${y + 1}") } ?: emptyList())
        return t.names.flatMap { n -> marks.flatMap { m -> years.map { y -> m + n + y } } }
    }

    /** All [keys] of a list with the place of their title (0 = number 1). The better place wins where two titles share a name. */
    fun places(trend: List<TrendTitle>, marks: List<String>): Map<String, Int> {
        val out = HashMap<String, Int>()
        trend.forEachIndexed { i, t -> keys(t, marks).forEach { out.putIfAbsent(it, i) } }
        return out
    }

    /**
     * The titles of [list] that are in [trend], in TMDB's order, one per trending title. Of several entries the one in the viewer's language
     * comes first ([langs], best first), then the first of the playlist. A title with another year is another film of the same name.
     */
    fun ranked(list: List<Item>, trend: List<TrendTitle>, marks: List<String>, langs: List<String>): List<Item> {
        if (trend.isEmpty() || list.isEmpty()) return emptyList()
        val places = places(trend, marks)
        val best = arrayOfNulls<Item>(trend.size)
        fun lang(i: Item) = langs.indexOfFirst { it.equals(i.lang, true) }.let { if (it < 0) langs.size else it }
        for (i in list) {
            val at = places[LibMatch.norm(i.title)] ?: continue
            val y = trend[at].year
            if (y != null && i.year != null && kotlin.math.abs(i.year - y) > 1) continue
            val have = best[at]
            if (have == null || lang(i) < lang(have)) best[at] = i
        }
        return best.filterNotNull().distinctBy { it.id }
    }
}
