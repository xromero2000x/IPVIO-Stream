package com.ipvio.stream

/** Which picture a movie, series or channel card shows (pure logic, no Android, covered by JVM tests). */
object PosterLogic {
    private val TMDB_IMG = Regex("""^(https?://image\.tmdb\.org/t/p/)([^/]+)(/.+)$""", RegexOption.IGNORE_CASE)
    private val SMALL_SIZES = setOf("w92", "w154", "w185")

    /**
     * T-084: many providers give a TMDB picture in a large size (`original`, `w600_and_h900_bestv2`, often 1 to 3 MB) as the
     * playlist picture. For a card it is asked in card size: w342, or w185 with [small] ("Weak device"). Pictures that
     * are already small and addresses of other servers stay unchanged.
     */
    fun cardSize(url: String, small: Boolean): String {
        val m = TMDB_IMG.find(url.trim()) ?: return url
        val size = m.groupValues[2].lowercase()
        if (size in SMALL_SIZES) return url
        val target = if (small) "w185" else "w342"
        return if (size == target) url else m.groupValues[1] + target + m.groupValues[3]
    }

    /** The playlist picture of a card in card size, or null when the playlist has none. */
    fun own(logo: String?, small: Boolean): String? = logo?.trim()?.takeIf { it.isNotEmpty() }?.let { cardSize(it, small) }

    /**
     * T-084: a movie or series card asks TMDB only when its playlist picture is missing or did not load. Cards with a
     * working playlist picture cause no TMDB traffic. Live channels never ask.
     */
    fun needsTmdb(live: Boolean, logo: String?, ownFailed: Boolean): Boolean =
        !live && (logo.isNullOrBlank() || ownFailed)

    /**
     * T-082/T-084: picture a card shows. Movies and series: the playlist picture ([own], already in card size) unless it
     * failed, then the TMDB poster unless that failed too; null = placeholder. Live channels: their logo unless it failed.
     */
    fun pick(live: Boolean, own: String?, ownFailed: Boolean, tmdbPoster: String?, tmdbFailed: Boolean): String? {
        if (own != null && !ownFailed) return own
        if (live) return null
        val t = tmdbPoster?.trim()?.takeIf { it.isNotEmpty() && it != own }
        return if (t != null && !tmdbFailed) t else null
    }

    /**
     * T-085: wait before the next try of a playlist picture that did not load (first try = 0), or null = give up and fall
     * back. A second try often works: image servers of providers refuse or drop requests when many arrive at once.
     */
    fun retryDelayMs(attempt: Int): Long? = when (attempt) {
        0 -> 1_500L
        1 -> 5_000L
        else -> null
    }

    /** T-085: short text for the diagnostics log, without the address (Diag stores no addresses). */
    fun failureNote(httpCode: Int?, error: String?): String =
        "Picture not loaded: " + (if (httpCode != null) "HTTP $httpCode" else (error?.takeIf { it.isNotBlank() } ?: "unknown error"))

    /**
     * T-083: playlist pictures of the [n] newest movies and the [n] newest series (same order as "Recently added"), in
     * turns, in card size ([small]), without blank and repeated addresses. Loaded in the background after a playlist load.
     */
    fun newestPictures(movies: List<Item>, series: List<Item>, n: Int, small: Boolean = false): List<String> {
        val m = RecentSortLogic.newestN(movies, n) { it.added }
        val s = RecentSortLogic.newestN(series, n) { it.added }
        return RecentSortLogic.interleave(m, s).mapNotNull { own(it.logo, small) }.distinct()
    }
}
