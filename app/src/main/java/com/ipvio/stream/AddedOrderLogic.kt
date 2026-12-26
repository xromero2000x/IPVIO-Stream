package com.ipvio.stream

/**
 * T-635: what "Recently added" sorts by. Pure logic, no Android imports.
 *
 * An Xtream list saved as M3U (`get.php`) has no added date. Its panel numbers every movie and episode in the order they are added,
 * and the number is in the address (`/movie/<user>/<password>/<number>.<ext>`). Without a date that number stands in for it. It is far
 * below any date in Unix seconds, so titles with a date stay in front. Never shown as a date.
 */
object AddedOrderLogic {
    /** Below any real date (Unix seconds, September 2001). */
    const val MAX_NUMBER = 1_000_000_000L

    /** The provider's date [date] when there is one, otherwise the number in [url], otherwise 0. */
    fun of(date: String?, url: String): Long = date?.toLongOrNull()?.takeIf { it > 0 } ?: streamNumber(url)

    /** The number of a movie or episode address of an Xtream panel; 0 for every other address. Runs once per entry, so no regex. */
    fun streamNumber(url: String): Long {
        val end = url.indexOfFirst { it == '?' || it == '|' || it == '#' }.let { if (it < 0) url.length else it }
        val file = url.lastIndexOf('/', end - 1)
        if (file <= 0) return 0L
        val pass = url.lastIndexOf('/', file - 1)
        val user = if (pass > 0) url.lastIndexOf('/', pass - 1) else -1
        if (user <= 0 || !(url.startsWith("/movie", user - 6) || url.startsWith("/series", user - 7))) return 0L
        // The placeholder of a series (API) holds the number of the series, which is counted on its own
        if (url.startsWith("." + XtreamLogic.LAZY_EXT, end - XtreamLogic.LAZY_EXT.length - 1)) return 0L
        var n = 0L
        var i = file + 1
        while (i < end && url[i] in '0'..'9') { n = n * 10 + (url[i] - '0'); if (n >= MAX_NUMBER) return 0L; i++ }
        return if (i == end || url[i] == '.') n else 0L
    }
}
