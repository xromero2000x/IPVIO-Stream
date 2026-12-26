package com.ipvio.stream

/**
 * T-175 (issue #255, topic 3): the display title of an #EXTINF line. The title starts after the first comma that is not inside
 * a quoted attribute (`tvg-name="A, B"`), so a title that contains commas stays whole ("Twilight, chapitre 2 : Tentation").
 * No Android imports.
 */
object M3uNameLogic {
    /** Text after the first comma outside double quotes, trimmed; null when there is no such comma or the text is empty. */
    fun titleOf(info: String): String? {
        var inQuote = false
        for (i in info.indices) {
            val c = info[i]
            if (c == '"') inQuote = !inQuote
            else if (c == ',' && !inQuote) return info.substring(i + 1).trim().ifEmpty { null }
        }
        return null
    }

    /**
     * T-638: name of a series entry: the whole title like [displayTitle], with "‚" for a comma as in the generated lists of the
     * Xtream API ([XtreamLogic.name]), so a series has the same id on both ways. [cut] = the text after the last comma, returned
     * unchanged (the same object) when the title has no comma.
     */
    fun seriesName(info: String, cut: String): String {
        // the first comma outside quotes, found from quote to quote; nearly always it is also the last one
        val last = info.lastIndexOf(',')
        var at = info.indexOf(',')
        var open = info.indexOf('"')
        while (open in 0 until at) {
            val close = info.indexOf('"', open + 1)
            if (close < 0) return cut
            if (at < close) at = info.indexOf(',', close + 1)
            open = info.indexOf('"', close + 1)
        }
        if (at < 0 || at == last) return cut
        return info.substring(at + 1).trim().replace(',', '‚')
    }

    /** Title for display: the whole text after the first unquoted comma, otherwise [old] (the text after the last comma). */
    fun displayTitle(info: String, old: String): String = titleOf(info) ?: old
}
