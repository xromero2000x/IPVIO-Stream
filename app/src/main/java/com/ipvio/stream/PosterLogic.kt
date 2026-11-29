package com.ipvio.stream

/** Which picture a movie, series or channel card shows (pure logic, no Android, covered by JVM tests). */
object PosterLogic {
    /**
     * Pictures to try for a card, in order (T-082). Movies and series: the provider's picture ([logo], `tvg-logo` of the
     * playlist) first, the TMDB poster only as a fallback when the provider has none or it does not load. Live channels:
     * their logo only. Blank and repeated addresses are left out; an empty list means "show the placeholder".
     */
    fun cardImages(live: Boolean, logo: String?, tmdbPoster: String?): List<String> {
        val own = logo?.trim()?.takeIf { it.isNotEmpty() }
        if (live) return listOfNotNull(own)
        val tmdb = tmdbPoster?.trim()?.takeIf { it.isNotEmpty() }
        return listOfNotNull(own, tmdb).distinct()
    }

    /**
     * T-083: playlist pictures of the [n] newest movies and the [n] newest series (same order as "Recently added"), in
     * turns, without blank and repeated addresses. They are loaded in the background right after a playlist load.
     */
    fun newestPictures(movies: List<Item>, series: List<Item>, n: Int): List<String> {
        val m = RecentSortLogic.newestN(movies, n) { it.added }
        val s = RecentSortLogic.newestN(series, n) { it.added }
        return RecentSortLogic.interleave(m, s).mapNotNull { it.logo?.trim()?.takeIf { u -> u.isNotEmpty() } }.distinct()
    }

    /** First picture of [cardImages], or null. */
    fun cardImage(live: Boolean, logo: String?, tmdbPoster: String?): String? = cardImages(live, logo, tmdbPoster).firstOrNull()
}
