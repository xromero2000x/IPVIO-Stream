package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-730 to T-733: the provider's information first, TMDB fills the gaps; the clean-up of old files; the pace of Home. */
class InfoFirstLogicTest {
    private val L = InfoFirstLogic
    private val tmdb = Meta(7, false, "t-poster", "t-back", "t-text", 8.0, "2020", listOf("Drama"), 100, "t-trailer", "tt1", genreIds = listOf(18), votes = 900, countries = listOf("FR"), trailerLang = "fr")
    private fun provider(text: String?) = Meta(0, false, "p-poster", null, text, 6.5, null, listOf("Action"), null)

    @Test fun theProviderKeepsItsValuesAndTmdbFillsTheGaps() {
        val m = L.merge(provider("p-text"), tmdb)
        assertEquals(listOf("p-text", 6.5, listOf("Action")), listOf(m.overview, m.rating, m.genres))
        assertEquals(listOf("t-back", "2020", 100, "t-trailer", "fr"), listOf(m.backdrop, m.year, m.runtime, m.trailerKey, m.trailerLang))
        assertEquals("the numbers of TMDB stay for genres, cast and similar titles", listOf(7, listOf(18), 900, listOf("FR"), "tt1"), listOf(m.tmdbId, m.genreIds, m.votes, m.countries, m.imdbId))
        assertEquals("t-text", L.merge(provider(null), tmdb).overview)
        assertEquals("merging twice changes nothing", m, L.merge(provider("p-text"), m))
    }

    @Test fun cardsNeedTmdbOnlyWithoutAPictureOrText() {
        assertFalse(L.enough(provider("p-text")))
        assertTrue(L.enough(provider("p-text").copy(backdrop = "b")))
        assertTrue(L.hasPicture("http://p.example/a.jpg")); assertTrue(L.hasPicture("HTTPS://p.example/a.jpg"))
        for (none in listOf(null, "", "n/a", "/a.jpg")) assertFalse(L.hasPicture(none))
    }

    @Test fun tmdbPicturesOfThePlaylistAreAskedForInTheSizeOfACard() {
        val big = "https://image.tmdb.org/t/p/w600_and_h900_bestv2/a.jpg"
        assertEquals("https://image.tmdb.org/t/p/w342/a.jpg", DevicePerfLogic.cardPoster(big, false))
        assertEquals("http://image.tmdb.org/t/p/w185/a.jpg", DevicePerfLogic.cardPoster("http://image.tmdb.org/t/p/original/a.jpg", true))
        assertEquals("a smaller one stays", "https://image.tmdb.org/t/p/w92/a.jpg", DevicePerfLogic.cardPoster("https://image.tmdb.org/t/p/w92/a.jpg", true))
        assertEquals("http://p.example/w500/a.jpg", DevicePerfLogic.cardPoster("http://p.example/w500/a.jpg", true))
    }

    @Test fun anEpisodeNameThatIsOnlyANumberIsNoName() {
        for (n in listOf("Episode 5", "\u00c9pisode 12", "E05", "7", "Folge.3")) assertEquals(null, L.named(n))
        for (n in listOf("Pilot", "Apollo 13 and more", "The 100 days")) assertEquals(n, L.named(n))
        assertTrue(L.complete(EpInfo("Pilot", "text", "http://p/i.jpg"))); assertFalse(L.complete(EpInfo("Episode 1", "text", "http://p/i.jpg"))); assertFalse(L.complete(null))
    }

    @Test fun onlyTheOldestFilesAboveTheLimitGo() {
        val files = (1..10).map { "f$it" to (100L - it) }
        assertEquals(listOf("f10", "f9", "f8"), MetaRefreshLogic.tooMany(files, 7)); assertEquals(emptyList<String>(), MetaRefreshLogic.tooMany(files, 10))
        assertFalse(MetaRefreshLogic.expired(1_000, 500, 10)); assertTrue(MetaRefreshLogic.expired(0, MetaRefreshLogic.CAST_MS + 1, MetaRefreshLogic.CAST_MS))
    }

    @Test fun homeStepsLessOftenOnlyOnAWeakDeviceDuringTheDetection() {
        assertTrue(CalmLogic.homeWaits(true, true, 45_000)); assertFalse(CalmLogic.homeWaits(true, true, 300_000))
        assertFalse(CalmLogic.homeWaits(true, false, 45_000)); assertFalse(CalmLogic.homeWaits(false, true, 45_000))
    }
}
