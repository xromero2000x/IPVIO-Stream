package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-082 to T-084: which picture a card shows, when it asks TMDB, picture sizes, newest pictures first. */
class PosterLogicTest {
    // ---- pick (T-082, T-084)
    @Test fun movie_playlistPictureFirst() =
        assertEquals("http://p/logo.jpg", PosterLogic.pick(false, "http://p/logo.jpg", false, "https://t/w342/a.jpg", false))

    @Test fun movie_playlistPictureFailed_usesTmdb() =
        assertEquals("https://t/w342/a.jpg", PosterLogic.pick(false, "http://p/logo.jpg", true, "https://t/w342/a.jpg", false))

    @Test fun movie_withoutPlaylistPicture_usesTmdb() =
        assertEquals("https://t/w342/a.jpg", PosterLogic.pick(false, null, false, "https://t/w342/a.jpg", false))

    @Test fun movie_bothFailed_isPlaceholder() =
        assertNull(PosterLogic.pick(false, "http://p/logo.jpg", true, "https://t/w342/a.jpg", true))

    @Test fun movie_tmdbSameAsFailedPlaylistPicture_isNotRetried() =
        assertNull(PosterLogic.pick(false, "https://t/a.jpg", true, "https://t/a.jpg", false))

    @Test fun live_logoOnly() {
        assertEquals("http://p/ch.png", PosterLogic.pick(true, "http://p/ch.png", false, "https://t/w342/a.jpg", false))
        assertNull(PosterLogic.pick(true, "http://p/ch.png", true, "https://t/w342/a.jpg", false))
    }

    // ---- needsTmdb (T-084)
    @Test fun tmdb_onlyWithoutWorkingPlaylistPicture() {
        assertFalse(PosterLogic.needsTmdb(false, "http://p/logo.jpg", false))
        assertTrue(PosterLogic.needsTmdb(false, "http://p/logo.jpg", true))
        assertTrue(PosterLogic.needsTmdb(false, null, false))
        assertTrue(PosterLogic.needsTmdb(false, "  ", false))
        assertFalse(PosterLogic.needsTmdb(true, null, false))
    }

    // ---- cardSize / own (T-084)
    @Test fun cardSize_largeTmdbPictureIsAskedInCardSize() {
        assertEquals("https://image.tmdb.org/t/p/w342/abc.jpg", PosterLogic.cardSize("https://image.tmdb.org/t/p/original/abc.jpg", false))
        assertEquals("https://image.tmdb.org/t/p/w342/abc.jpg", PosterLogic.cardSize("https://image.tmdb.org/t/p/w600_and_h900_bestv2/abc.jpg", false))
        assertEquals("http://image.tmdb.org/t/p/w185/abc.jpg", PosterLogic.cardSize("http://image.tmdb.org/t/p/w500/abc.jpg", true))
    }

    @Test fun cardSize_smallTmdbPicturesAndOtherServersUnchanged() {
        assertEquals("https://image.tmdb.org/t/p/w185/abc.jpg", PosterLogic.cardSize("https://image.tmdb.org/t/p/w185/abc.jpg", false))
        assertEquals("http://p/img/original/abc.jpg", PosterLogic.cardSize("http://p/img/original/abc.jpg", false))
        assertEquals("https://image.tmdb.org/t/p/", PosterLogic.cardSize("https://image.tmdb.org/t/p/", false))
    }

    @Test fun own_blankIsNull() {
        assertNull(PosterLogic.own(" ", false))
        assertNull(PosterLogic.own(null, false))
        assertEquals("http://p/a.jpg", PosterLogic.own(" http://p/a.jpg ", false))
    }

    // ---- newestPictures (T-083)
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

    @Test fun newestPictures_useCardSize() {
        val movies = listOf(vod("a", Kind.MOVIE, "https://image.tmdb.org/t/p/original/a.jpg", 1))
        assertEquals(listOf("https://image.tmdb.org/t/p/w185/a.jpg"), PosterLogic.newestPictures(movies, emptyList(), 5, small = true))
    }

    // ---- T-085: retries and diagnostics text
    @Test fun retry_twiceThenGiveUp() {
        assertEquals(1_500L, PosterLogic.retryDelayMs(0))
        assertEquals(5_000L, PosterLogic.retryDelayMs(1))
        assertNull(PosterLogic.retryDelayMs(2))
    }

    @Test fun failureNote_namesHttpCodeOrErrorWithoutAddress() {
        assertEquals("Picture not loaded: HTTP 403", PosterLogic.failureNote(403, "HttpException"))
        assertEquals("Picture not loaded: SocketTimeoutException", PosterLogic.failureNote(null, "SocketTimeoutException"))
        assertEquals("Picture not loaded: unknown error", PosterLogic.failureNote(null, null))
    }
}
