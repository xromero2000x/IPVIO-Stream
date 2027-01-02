package com.ipvio.stream

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-734: the posters beside the category list reach the last title. */
class CatPreviewPagesTest {
    @Test fun aFilmListedTwiceIsShownOnce() {
        assertEquals(setOf(2, 5), CatPreviewLogic.repeated(listOf("movie:1", null, "movie:1", null, "movie:2", "movie:2")))
        assertEquals(emptySet<Int>(), CatPreviewLogic.repeated(listOf(null, null)))
    }

    @Test fun theOtherRowsKeepTheirOrder() {
        assertArrayEquals(intArrayOf(9, 7, 5), CatPreviewLogic.without(intArrayOf(9, 8, 7, 6, 5), setOf(1, 3)))
        val rows = intArrayOf(3, 2, 1)
        assertSame(rows, CatPreviewLogic.without(rows, emptySet()))
    }

    @Test fun sameRuleAsTheListInMemory() {
        val keys = List(500) { if (it % 7 == 0) null else "movie:" + (it * 31 % 90) }
        val kept = CatPreviewLogic.without(IntArray(keys.size) { it }, CatPreviewLogic.repeated(keys)).toList()
        val seen = HashSet<String>()
        assertEquals(keys.indices.filter { i -> keys[i]?.let { seen.add(it) } ?: true }, kept)
    }

    /** Down through the whole list: every row on screen is read, and never more than the cache holds. */
    @Test fun everyRowOfALongCategoryIsReadOnTheWayDown() {
        val total = 9_973
        val kept = HashSet<Int>()
        for (first in 0 until total step 5) {
            val last = minOf(first + 14, total - 1)
            val wanted = BrowseDbLogic.pagesFor(first, total, lastFocus = last)
            kept.addAll(wanted)
            kept.removeAll(BrowseDbLogic.evict(kept, first, wanted).toSet())
            assertTrue((first..last).all { it / BrowseDbLogic.PAGE in kept })
            assertTrue(kept.size <= BrowseDbLogic.MAX_PAGES)
        }
    }
}
