package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** T-082: movie and series cards try the playlist picture first, the TMDB poster last. */
class PosterLogicTest {
    @Test fun movie_playlistPictureFirst_tmdbLast() =
        assertEquals(listOf("http://p/logo.jpg", "https://t/w342/a.jpg"), PosterLogic.cardImages(false, "http://p/logo.jpg", "https://t/w342/a.jpg"))

    @Test fun movie_withoutPlaylistPicture_usesTmdb() =
        assertEquals(listOf("https://t/w342/a.jpg"), PosterLogic.cardImages(false, null, "https://t/w342/a.jpg"))

    @Test fun movie_blankPlaylistPicture_isSkipped() =
        assertEquals(listOf("https://t/w342/a.jpg"), PosterLogic.cardImages(false, "  ", "https://t/w342/a.jpg"))

    @Test fun movie_samePictureTwice_isTriedOnce() =
        assertEquals(listOf("https://t/a.jpg"), PosterLogic.cardImages(false, "https://t/a.jpg", "https://t/a.jpg"))

    @Test fun movie_withoutAnyPicture_isEmpty() {
        assertEquals(emptyList<String>(), PosterLogic.cardImages(false, null, null))
        assertNull(PosterLogic.cardImage(false, null, null))
    }

    @Test fun movie_firstPicture_isThePlaylistOne() =
        assertEquals("http://p/logo.jpg", PosterLogic.cardImage(false, "http://p/logo.jpg", "https://t/w342/a.jpg"))

    @Test fun live_usesOnlyItsLogo() =
        assertEquals(listOf("http://p/ch.png"), PosterLogic.cardImages(true, "http://p/ch.png", "https://t/w342/a.jpg"))
}
