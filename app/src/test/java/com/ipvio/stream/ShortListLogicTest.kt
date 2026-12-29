package com.ipvio.stream

import com.ipvio.stream.PlaylistCountLogic.TypeCounts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-683 and T-684. */
class ShortListLogicTest {
    private val full = TypeCounts(12_000, 40_000, 9_000)
    private val good = ShortListLogic.State(7L, full)
    private val hour = 3_600_000L

    @Test fun onlyALargeLossOfOneKindCounts() {
        assertTrue(ShortListLogic.muchShorter(full, TypeCounts(1, 0, 0)))
        assertTrue(ShortListLogic.muchShorter(full, TypeCounts(12_000, 40_000, 0)))
        assertTrue(ShortListLogic.muchShorter(TypeCounts(60, 0, 0), TypeCounts(1, 0, 0)))
        assertFalse(ShortListLogic.muchShorter(full, TypeCounts(6_000, 20_000, 4_500)))
        assertFalse(ShortListLogic.muchShorter(TypeCounts(40, 0, 0), TypeCounts(1, 0, 0)))
        assertFalse(ShortListLogic.muchShorter(full, TypeCounts(20_000, 90_000, 20_000)))
    }

    @Test fun nothingIsRefusedWithoutAnEqualComparison() {
        assertNull(ShortListLogic.refused(null, 7L, TypeCounts(1, 0, 0), 0L))
        assertNull(ShortListLogic.refused(good, 8L, TypeCounts(1, 0, 0), 0L))
        assertNull(ShortListLogic.refused(good, 7L, full, 0L))
    }

    @Test fun manyStartsOnOneDayDoNotAcceptIt() {
        var s = good
        for (i in 0..23) s = ShortListLogic.refused(s, 7L, TypeCounts(1, 0, 0), i * hour)!!
        assertEquals(24, s.times)
        assertEquals(full, s.good)
        assertNull(ShortListLogic.refused(s, 7L, TypeCounts(2, 0, 0), 24 * hour))
    }

    @Test fun twoAlikeListsAreNotEnoughAndAnotherOneBeginsAnew() {
        val one = ShortListLogic.refused(good, 7L, TypeCounts(12_000, 0, 0), 0L)!!
        val two = ShortListLogic.refused(one, 7L, TypeCounts(12_000, 0, 0), 48 * hour)!!
        assertEquals(2, two.times)
        val other = ShortListLogic.refused(two, 7L, TypeCounts(100, 0, 0), 49 * hour)!!
        assertEquals(1, other.times); assertEquals(49 * hour, other.since)
    }

    @Test fun aClockThatWentBackBeginsAnew() {
        val s = ShortListLogic.refused(good, 7L, TypeCounts(1, 0, 0), 100 * hour)!!.copy(times = 5)
        assertEquals(1, ShortListLogic.refused(s, 7L, TypeCounts(1, 0, 0), hour)!!.times)
    }

    @Test fun theStoredFormIsReadBack() {
        assertEquals(good, ShortListLogic.decode(ShortListLogic.encode(good)))
        val s = ShortListLogic.refused(good, 7L, TypeCounts(1, 0, 0), 5L)
        assertEquals(s, ShortListLogic.decode(ShortListLogic.encode(s!!)))
        for (bad in listOf(null, "", "1;2", "x;1,2,3;;0;0", "1;1,2;;0;0", "1;1,2,3;a;0;0")) assertNull(ShortListLogic.decode(bad))
    }

    @Test fun picturesGoOnlyWhenTheStorageIsFull() {
        var cleared = 0
        assertTrue(ListWriteLogic.store({ true }, { 0L }) { cleared++ }); assertEquals(0, cleared)
        assertFalse(ListWriteLogic.store({ false }, { ListWriteLogic.LOW_BYTES }) { cleared++ }); assertEquals(0, cleared)
        assertTrue(ListWriteLogic.store({ cleared == 1 }, { 0L }) { cleared++ }); assertEquals(1, cleared)
    }

    @Test fun textsAreTranslated() {
        val rows = DictT683.trim().lines().map { it.split('\u00a6') }
        for (k in listOf(ShortListLogic.MSG, ShortListLogic.NOTICE, ListWriteLogic.MSG)) assertNotNull(rows.firstOrNull { it[0] == k && it.size == 16 && it.none(String::isBlank) })
    }

    /** A refused list ends the streamed load like the provider's own error, without a second download. */
    @Test fun aRefusedListIsNotDownloadedAgain() {
        val e = PlaylistError(ShortListLogic.MSG, incomplete = true)
        val r = runCatching { XtreamPipe.orNull(stop = {}, cancelled = { false }, note = {}) { throw e } }
        assertEquals(e, r.exceptionOrNull())
        assertNull(XtreamPipe.orNull(stop = {}, cancelled = { false }, note = {}) { throw PlaylistError("storage") })
    }
}
