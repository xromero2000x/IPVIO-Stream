package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Test

/** T-635: "Recently added" for Xtream lists saved as M3U, which have no dates. */
class AddedOrderLogicTest {
    private val base = "http://host.example:8080"

    @Test fun theStreamNumberStandsInForAMissingDate() {
        assertEquals(1444647L, AddedOrderLogic.of(null, "$base/movie/u/p/1444647.mkv"))
        assertEquals(22309L, AddedOrderLogic.of("", "$base/series/u/p/22309.mp4?x=1"))
        assertEquals(7L, AddedOrderLogic.of("0", "$base/movie/u/p/7"))
    }
    @Test fun aRealDateWinsAndStaysInFront() {
        assertEquals(1_700_000_000L, AddedOrderLogic.of("1700000000", "$base/movie/u/p/5.mkv"))
        assertEquals(0L, AddedOrderLogic.streamNumber("$base/movie/u/p/1700000000.mkv"))
    }
    @Test fun otherAddressesHaveNoNumber() {
        for (u in listOf("", "/", "x", "$base/u/p/12.ts", "$base/live/u/p/12.ts", "$base/films/2024/12.mp4", "$base/movie/u/p/12a.mkv",
            "$base/movie/u/p/film.mkv", "$base/movie/12.mkv", "$base/series/u/p/12.${XtreamLogic.LAZY_EXT}")) assertEquals(u, 0L, AddedOrderLogic.streamNumber(u))
    }

    private fun movie(name: String, group: String, id: Int) = "#EXTINF:-1 tvg-id=\"\" tvg-name=\"$name\" group-title=\"$group\",$name\n$base/movie/u/p/$id.mkv\n"
    private fun episode(name: String, id: Int) = "#EXTINF:-1 tvg-name=\"$name\" group-title=\"Series\",$name\n$base/series/u/p/$id.mkv\n"

    @Test fun theNewestTitlesComeFirstWhateverTheOrderOfTheFile() {
        val text = "#EXTM3U\n" + movie("Middle", "A", 200) + movie("Newest", "A", 300) + movie("Oldest", "A", 100) + movie("Other", "B", 250) +
            episode("Old Show S01 E01", 10) + episode("New Show S01 E01", 400) + episode("Old Show S01 E02", 500)
        val items = M3uParser.parse(text)
        fun order(k: Kind) = RecentSortLogic.newestFirst(items.filter { it.kind == k }) { it.added }.map { it.title }
        assertEquals(listOf("Newest", "Other", "Middle", "Oldest"), order(Kind.MOVIE))
        // A series counts by its newest episode
        assertEquals(listOf("Old Show", "New Show"), order(Kind.SERIES))
    }
}
