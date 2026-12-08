package com.ipvio.stream

/**
 * T-153: the title of an `#EXTINF` line. No Android imports (`M3uNameLogicTest`).
 *
 * Before, the parser took the text after the LAST comma, so "Twilight, chapitre 2 : Tentation" became
 * "chapitre 2 : Tentation". The title now starts after the first comma that is not inside a quoted attribute value.
 *
 * Identity stays as before: kind, season and episode, and the series key are still worked out from [legacyName], so
 * favorites, history, resume points and My list keep their ids. Only the shown title uses [title].
 */
object M3uNameLogic {
    /** The old rule: everything after the last comma, trimmed. */
    fun legacyName(line: String): String = line.substringAfterLast(',').trim()

    /**
     * The whole title of [line]. [legacy] = [legacyName] of the same line; it is returned (the same instance) when the title
     * has no comma or the line cannot be read safely (unclosed quote, attributes after the comma).
     */
    fun title(line: String, legacy: String = legacyName(line)): String {
        val first = line.indexOf(',')
        if (first < 0 || first == line.lastIndexOf(',')) return legacy
        var dq = false
        var sq = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                dq -> if (ch == '"') dq = false
                sq -> if (ch == '\'') sq = false
                ch == '"' -> dq = true
                // A single quote only opens a value right after "=" (an apostrophe elsewhere is text)
                ch == '\'' && i > 0 && line[i - 1] == '=' -> sq = true
                ch == ',' -> {
                    val t = line.substring(i + 1).trim()
                    // Attributes after the comma: not a title we can trust, keep the old rule
                    if (t.contains("=\"") || !t.endsWith(legacy)) return legacy
                    return if (t == legacy) legacy else t
                }
            }
            i++
        }
        return legacy
    }

    /**
     * Raw title of a series: the part of [title] in front of [legacy] plus [legacyPart] (the series name the old rule found
     * in [legacy], without season and episode). "Show, Part S01E02" with part "Part " gives "Show, Part ".
     */
    fun seriesTitle(title: String, legacy: String, legacyPart: String): String =
        if (title === legacy || !title.endsWith(legacy)) legacyPart
        else title.substring(0, title.length - legacy.length) + legacyPart
}
