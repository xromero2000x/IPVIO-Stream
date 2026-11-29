package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** T-081: movie and series cards show the provider's picture while TMDB is still being asked. */
class PosterLogicTest {
    @Test fun movie_withoutTmdbYet_showsProviderPicture() =
        assertEquals("http://p/logo.jpg", PosterLogic.cardImage(false, "http://p/logo.jpg", null))

    @Test fun movie_withTmdbPoster_prefersTmdb() =
        assertEquals("https://t/w342/a.jpg", PosterLogic.cardImage(false, "http://p/logo.jpg", "https://t/w342/a.jpg"))

    @Test fun movie_withoutAnyPicture_isNull() = assertNull(PosterLogic.cardImage(false, null, null))

    @Test fun live_alwaysShowsLogo() =
        assertEquals("http://p/ch.png", PosterLogic.cardImage(true, "http://p/ch.png", "https://t/w342/a.jpg"))
}
