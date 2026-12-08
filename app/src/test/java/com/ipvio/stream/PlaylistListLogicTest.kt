package com.ipvio.stream

import com.ipvio.stream.PlaylistListLogic.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-152: stored playlist list, unreadable copies and their recovery. */
class PlaylistListLogicTest {
    private val a = Entry("A", "http://a.example/get.php?u=1")
    private val b = Entry("B", "http://b.example/list.m3u")
    private val c = Entry("C", "http://c.example/list.m3u")

    @Test fun encodeAndParseRoundTrip() {
        assertEquals(listOf(a, b), PlaylistListLogic.parse(PlaylistListLogic.encode(listOf(a, b))))
    }

    @Test fun damagedEntryDoesNotLoseTheOthers() {
        val json = """[{"name":"A","url":"${a.url}"}, 42, {"name":"no address"}, {"url":"${b.url}"}, {"name":"C","url":"${c.url}"}]"""
        assertEquals(listOf(a, Entry(b.url, b.url), c), PlaylistListLogic.parse(json))
    }

    @Test fun notAListGivesNull() {
        assertNull(PlaylistListLogic.parse("v1:garbage"))
        assertNull(PlaylistListLogic.parse(null))
        assertEquals(emptyList<Entry>(), PlaylistListLogic.parse("[]"))
    }

    @Test fun mergeKeepsOldOrderFirstAndEachAddressOnce() {
        assertEquals(listOf(a, b, c), PlaylistListLogic.merge(current = listOf(c, a), recovered = listOf(a, b)))
    }

    @Test fun stashKeepsEveryCopyOnce() {
        var st = PlaylistListLogic.keep(emptyList(), "t1")
        st = PlaylistListLogic.keep(st, "t2")
        st = PlaylistListLogic.keep(st, "t1")
        st = PlaylistListLogic.keep(st, null)
        assertEquals(listOf("t1", "t2"), st)
        assertEquals(st, PlaylistListLogic.decodeStash(PlaylistListLogic.encodeStash(st)))
        assertEquals(emptyList<String>(), PlaylistListLogic.decodeStash("{broken"))
    }

    @Test fun unreadableCopyStaysAndListIsUnchanged() {
        val r = PlaylistListLogic.recover(listOf(c), listOf("t1")) { null }
        assertEquals(listOf(c), r.merged)
        assertEquals(listOf("t1"), r.stillUnreadable)
        assertFalse(r.changed)
    }

    @Test fun readableCopiesComeBackAfterAPlaylistWasAddedAgain() {
        // Start after boot: list unreadable, the user added C; later the keystore is ready again
        val plain = mapOf("t1" to PlaylistListLogic.encode(listOf(a, b)), "t2" to PlaylistListLogic.encode(listOf(b)))
        val r = PlaylistListLogic.recover(listOf(c), listOf("t1", "t2", "t1")) { plain[it] }
        assertEquals(listOf(a, b, c), r.merged)
        assertTrue(r.stillUnreadable.isEmpty())
        assertTrue(r.changed)
    }

    @Test fun partlyReadableKeepsOnlyTheUnreadableCopy() {
        val r = PlaylistListLogic.recover(emptyList(), listOf("ok", "bad", "notalist")) {
            when (it) { "ok" -> PlaylistListLogic.encode(listOf(a)); "notalist" -> "hello"; else -> null }
        }
        assertEquals(listOf(a), r.merged)
        assertEquals(listOf("bad", "notalist"), r.stillUnreadable)
        assertTrue(r.changed)
        assertTrue(PlaylistListLogic.RETRY_DELAYS_MS.sum() in 45_000L..75_000L)
    }
}
