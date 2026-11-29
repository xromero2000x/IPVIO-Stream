package com.ipvio.stream

/** Which picture a movie, series or channel card shows (pure logic, no Android, covered by JVM tests). */
object PosterLogic {
    /**
     * T-081: [tmdbPoster] when known; otherwise the provider's picture ([logo], `tvg-logo`) right away. Before, a movie or
     * series card showed nothing until its TMDB search had finished, which after a playlist load could take minutes.
     * Live channels always show their logo.
     */
    fun cardImage(live: Boolean, logo: String?, tmdbPoster: String?): String? =
        if (live) logo else tmdbPoster ?: logo
}
