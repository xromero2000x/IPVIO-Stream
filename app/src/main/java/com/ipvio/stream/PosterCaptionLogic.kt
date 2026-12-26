package com.ipvio.stream

/**
 * T-640: the text under a movie or series poster. Many providers write "FR ★ Title - 2023": on a narrow card the mark and the
 * year would take the room of the name, so they stand in the second line ("FR · 2023"). Only the text shown on the card;
 * the stored title, the search and the keys of favourites and metadata stay as they are. Pure logic, no Android imports.
 */
object PosterCaptionLogic {
    class Caption(val title: String, val line: String)

    /** [year] = the year known for the title (metadata or playlist); without one the year at the end of the name counts. */
    fun of(name: String, year: String?): Caption {
        val mark = MatchLogic.symbolMark(name)
        val rest = if (mark == null) name.trim() else name.substring(mark.end)
        val dashed = MatchLogic.dashYear(rest)
        val y = year?.takeIf { it.isNotBlank() } ?: dashed?.second?.toString()
        return Caption(dashed?.first ?: rest, listOfNotNull(mark?.code, y).joinToString(" · "))
    }
}
