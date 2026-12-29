package com.ipvio.stream

/**
 * T-640: the text under a movie or series poster. Many providers write "FR ★ Title - 2023": on a narrow card the mark and the
 * year would take the room of the name, so they stand in the second line ("FR · 2023"). Only the text shown on the card, the detail page and in the search (T-681);
 * the stored title, the search and the keys of favourites and metadata stay as they are. Pure logic, no Android imports.
 */
object PosterCaptionLogic {
    class Caption(val title: String, val line: String, val mark: String = "", val nameYear: String? = null)

    /** [year] = the year known for the title (metadata or playlist); without one the year at the end of the name counts. */
    fun of(name: String, year: String?): Caption {
        val marks = ArrayList<String>()
        var rest = name.trim()
        // T-681: some names carry two marks ("FR ★ EN ★ Title")
        while (marks.size < 3) { val m = MatchLogic.symbolMark(rest) ?: break; marks.add(m.code); rest = rest.substring(m.end) }
        val dashed = MatchLogic.dashYear(rest)
        val y = year?.takeIf { it.isNotBlank() } ?: dashed?.second?.toString()
        return Caption(dashed?.first ?: rest, (marks.distinct() + listOfNotNull(y)).joinToString(" · "), marks.distinct().joinToString(" · "), dashed?.second?.toString())
    }

    /** T-681: the name of [item] for the screen; a channel keeps its whole name. */
    fun name(item: Item): String = if (item.kind == Kind.LIVE) item.title else of(item.title, null).title

    /** T-681: the year of a title without metadata: the one of the list, or the one the name ends with. */
    fun year(item: Item): String? = item.year?.toString() ?: if (item.kind == Kind.LIVE) null else of(item.title, null).nameYear
}
