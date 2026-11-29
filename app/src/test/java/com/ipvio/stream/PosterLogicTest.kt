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

    // T-083: pictures of the newest titles are loaded first
    private fun vod(id: String, kind: Kind, logo: String?, added: Long) =
        Item(id, kind, id, null, "http://h/$id", logo, "g", added = added)

    @Test fun newestPictures_newestFirstInTurnsWithoutBlanksOrRepeats() {
        val movies = listOf(vod("m1", Kind.MOVIE, "http://p/m1.jpg", 100), vod("m2", Kind.MOVIE, "http://p/m2.jpg", 300),
            vod("m3", Kind.MOVIE, " ", 200), vod("m4", Kind.MOVIE, "http://p/m2.jpg", 50))
        val series = listOf(vod("s1", Kind.SERIES, "http://p/s1.jpg", 10), vod("s2", Kind.SERIES, null, 20))
        assertEquals(listOf("http://p/m2.jpg", "http://p/s1.jpg", "http://p/m1.jpg"), PosterLogic.newestPictures(movies, series, 3))
    }

    @Test fun newestPictures_withoutDates_lastPlaylistEntriesFirst() {
        val movies = listOf(vod("a", Kind.MOVIE, "http://p/a.jpg", 0), vod("b", Kind.MOVIE, "http://p/b.jpg", 0))
        assertEquals(listOf("http://p/b.jpg"), PosterLogic.newestPictures(movies, emptyList(), 1))
    }
}
