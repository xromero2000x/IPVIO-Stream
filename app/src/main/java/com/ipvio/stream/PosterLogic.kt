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

    /** First picture of [cardImages], or null. */
    fun cardImage(live: Boolean, logo: String?, tmdbPoster: String?): String? = cardImages(live, logo, tmdbPoster).firstOrNull()
}
