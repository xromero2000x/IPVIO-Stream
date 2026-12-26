package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistListLogicTest {

    @Test fun parseKeepsEntriesAfterADamagedOne() {
        val json = """[{"name":"A","url":"http://a"},"oops",{"name":"C"},{"name":"D","url":"http://d"}]"""
        assertEquals(listOf(PlaylistListLogic.Entry("A", "http://a"), PlaylistListLogic.Entry("D", "http://d")), PlaylistListLogic.parse(json))
    }
    @Test fun parseOfGarbageOrNullIsEmpty() {
        assertTrue(PlaylistListLogic.parse(null).isEmpty())
        assertTrue(PlaylistListLogic.parse("not json").isEmpty())
    }
    @Test fun parseUsesTheAddressWhenTheNameIsMissing() {
        assertEquals("http://a", PlaylistListLogic.parse("""[{"url":"http://a"}]""").single().name)
    }
    @Test fun mergeAddsOnlyUnknownAddresses() {
        val cur = listOf(PlaylistListLogic.Entry("New", "http://a"))
        val rec = listOf(PlaylistListLogic.Entry("Old A", "http://a "), PlaylistListLogic.Entry("B", "http://b"))
        assertEquals(listOf("http://a", "http://b"), PlaylistListLogic.merge(cur, rec).map { it.url })
        assertEquals("New", PlaylistListLogic.merge(cur, rec).first().name)
    }
    @Test fun stashKeepsEveryCopyOnce() {
        var s: String? = null
        s = PlaylistListLogic.stashAdd(s, "t1")
        s = PlaylistListLogic.stashAdd(s, "t2")
        s = PlaylistListLogic.stashAdd(s, "t1")
        assertEquals(listOf("t1", "t2"), PlaylistListLogic.stashTokens(s))
    }
    @Test fun stashRemoveGivesNullWhenEmpty() {
        val s = PlaylistListLogic.stashAdd(null, "t1")
        assertNull(PlaylistListLogic.stashRemove(s, "t1"))
        assertEquals(listOf("t1"), PlaylistListLogic.stashTokens(PlaylistListLogic.stashRemove(PlaylistListLogic.stashAdd(s, "t2"), "t2")))
    }
    @Test fun stashOfGarbageIsEmpty() = assertTrue(PlaylistListLogic.stashTokens("x").isEmpty())
    @Test fun toJsonRoundTrips() {
        val l = listOf(PlaylistListLogic.Entry("A", "http://a?x=1&y=2"), PlaylistListLogic.Entry("B", "http://b"))
        assertEquals(l, PlaylistListLogic.parse(PlaylistListLogic.toJson(l)))
    }

    // ---- T-548 (#367): the active playlist after a late keystore, after a removal ----

    private fun e(vararg n: String) = n.map { PlaylistListLogic.Entry(it, "http://$it") }

    @Test fun theStoredChoiceSurvivesALateKeystore() {
        // three playlists, the third one active; the list in memory was empty until the keystore was ready
        val stored = e("a", "b", "c")
        assertEquals(2, PlaylistListLogic.activeAfterRecovery(emptyList(), 0, stored, 2, PlaylistListLogic.merge(emptyList(), stored)))
    }
    @Test fun theStoredChoiceIsFoundByAddressWhenAnOlderCopyComesFirst() {
        val stored = e("b", "c")
        val merged = PlaylistListLogic.merge(e("a"), stored)   // "a" from an older copy that was kept
        assertEquals("http://c", merged[PlaylistListLogic.activeAfterRecovery(emptyList(), 0, stored, 1, merged)].url)
    }
    @Test fun aPlaylistAddedMeanwhileStaysActive() {
        val now = e("new")
        val merged = PlaylistListLogic.merge(now, e("a", "b"))
        assertEquals(0, PlaylistListLogic.activeAfterRecovery(now, 0, e("a", "b"), 1, merged))
    }
    @Test fun aStoredChoiceOutsideTheListIsCut() {
        assertEquals(1, PlaylistListLogic.activeAfterRecovery(emptyList(), 0, e("a", "b"), 7, e("a", "b")))
        assertEquals(0, PlaylistListLogic.activeAfterRecovery(emptyList(), 0, emptyList(), 3, emptyList()))
        assertEquals(0, PlaylistListLogic.activeAfterRecovery(emptyList(), 0, e("a"), -1, e("a")))
    }

    @Test fun removingAnotherPlaylistKeepsTheActiveOne() {
        for (size in 2..5) for (active in 0 until size) for (removed in 0 until size) {
            val before = (0 until size).toList()
            val after = before - removed
            val now = after[PlaylistListLogic.activeAfterRemoval(active, removed, after.size)]
            if (removed != active) assertEquals("size $size, active $active, removed $removed", active, now)
        }
    }
    @Test fun removingTheActivePlaylistGoesToTheNextOrTheLast() {
        assertEquals(1, PlaylistListLogic.activeAfterRemoval(1, 1, 2))   // a, B, c: c moves up
        assertEquals(1, PlaylistListLogic.activeAfterRemoval(2, 2, 2))   // a, b, C: b
        assertEquals(0, PlaylistListLogic.activeAfterRemoval(0, 0, 0))   // nothing left
    }

    @Test fun theStartTriesTwelveTimesTheReturnToTheAppOnce() {
        assertEquals(12, generateSequence(1) { it + 1 }.first { !PlaylistListLogic.retryAgain(false, long = true, tries = it) })
        assertEquals(1, generateSequence(1) { it + 1 }.first { !PlaylistListLogic.retryAgain(false, long = false, tries = it) })
        assertEquals(1, generateSequence(1) { it + 1 }.first { !PlaylistListLogic.retryAgain(true, long = true, tries = it) })
    }

    // ---- T-633: a stored list is never lost ----

    @Test fun aListMissedAtTheStartIsKeptAlsoWhenItIsReadableByNow() {
        // keystore late at the start, ready when the viewer adds a playlist: the older list must go to the stash
        assertTrue(PlaylistListLogic.keepBeforeOverwrite("old", missed = "old") { true })
        assertTrue(PlaylistListLogic.keepBeforeOverwrite("old", missed = null) { false })
    }
    @Test fun aListThatWasReadIsReplacedAsBefore() {
        assertFalse(PlaylistListLogic.keepBeforeOverwrite("new", missed = null) { true })
        assertFalse(PlaylistListLogic.keepBeforeOverwrite("new", missed = "old") { true })   // the second write after a late start
        assertFalse(PlaylistListLogic.keepBeforeOverwrite(null, missed = null) { false })
    }
    @Test fun theCopyRoundTrips() {
        val enc = PlaylistListLogic.Copy(2, "v1:a:b", null)
        val plain = PlaylistListLogic.Copy(0, null, PlaylistListLogic.toJson(e("a", "b")))
        assertEquals(enc, PlaylistListLogic.decodeCopy(PlaylistListLogic.encodeCopy(enc)))
        assertEquals(plain, PlaylistListLogic.decodeCopy(PlaylistListLogic.encodeCopy(plain)))
    }
    @Test fun aDamagedOrMissingCopyIsIgnored() {
        for (t in listOf(null, "", "x", "{\"enc\":", "{\"active\":1}")) assertNull(PlaylistListLogic.decodeCopy(t))
    }
    @Test fun theCopyIsUsedOnlyWhenNothingIsStored() {
        assertTrue(PlaylistListLogic.useCopy { false })
        for (k in PlaylistListLogic.STORED_KEYS) assertFalse(k, PlaylistListLogic.useCopy { it == k })
        assertTrue(PlaylistListLogic.useCopy { it == "active" })
    }
    @Test fun onlyAnUnreadableEmptyListCountsAsMissing() {
        assertTrue(PlaylistListLogic.savedListMissing(unreadable = true, inMemory = 0))
        assertFalse(PlaylistListLogic.savedListMissing(unreadable = true, inMemory = 1))
        assertFalse(PlaylistListLogic.savedListMissing(unreadable = false, inMemory = 0))
    }

    // ---- T-639: the rescue copy and the key that is held back ----

    @Test fun theRescueCopyRoundTrips() {
        for (r in listOf(
            PlaylistListLogic.Rescue(1, PlaylistListLogic.mark("v1:a:b"), e("a", "b")),
            PlaylistListLogic.Rescue(0, null, e("a")),
            PlaylistListLogic.Rescue(0, PlaylistListLogic.mark("v1:c:d"), emptyList())
        )) assertEquals(r, PlaylistListLogic.decodeRescue(PlaylistListLogic.encodeRescue(r)))
        for (t in listOf(null, "", "x", "{\"lists\":", "{\"active\":1}")) assertNull(PlaylistListLogic.decodeRescue(t))
    }
    @Test fun theMarkTellsWhichStoredListTheRescueCopyBelongsTo() {
        val r = PlaylistListLogic.Rescue(0, PlaylistListLogic.mark("v1:a:b"), e("a"))
        assertTrue(PlaylistListLogic.sameList(r, "v1:a:b"))
        assertFalse(PlaylistListLogic.sameList(r, "v1:a:c"))
        assertFalse(PlaylistListLogic.sameList(r, null))
        assertFalse(PlaylistListLogic.sameList(r.copy(mark = null), null))
        assertFalse(PlaylistListLogic.sameList(null, "v1:a:b"))
    }
    @Test fun aNewKeyIsHeldBackWhileAListWaitsButNotForever() {
        assertTrue(PlaylistListLogic.holdKey(listRead = false, waiting = true, misses = 0))
        assertTrue(PlaylistListLogic.holdKey(listRead = false, waiting = true, misses = PlaylistListLogic.KEY_STARTS - 1))
        assertFalse(PlaylistListLogic.holdKey(listRead = false, waiting = true, misses = PlaylistListLogic.KEY_STARTS))
        assertFalse(PlaylistListLogic.holdKey(listRead = true, waiting = true, misses = 0))
        assertFalse(PlaylistListLogic.holdKey(listRead = false, waiting = false, misses = 0))
    }
}
