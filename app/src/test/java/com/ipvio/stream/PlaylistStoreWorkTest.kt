package com.ipvio.stream

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** T-580: the real [PlaylistStore] with stored values in memory and a small local provider. */
class PlaylistStoreWorkTest {
    /** Requests as "path | User-Agent". [route] gives status and body; null = the request is never answered. */
    private class Server(val route: (String, String) -> Pair<Int, String>?) {
        private val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val base = "http://127.0.0.1:${socket.localPort}"
        val seen = CopyOnWriteArrayList<Pair<String, String>>()
        val waiting = CountDownLatch(1)

        init {
            thread(isDaemon = true) {
                while (!socket.isClosed) {
                    val s = runCatching { socket.accept() }.getOrNull() ?: break
                    thread(isDaemon = true) { runCatching { s.use {
                        val r = it.getInputStream().bufferedReader()
                        val head = generateSequence { r.readLine()?.takeIf { l -> l.isNotEmpty() } }.toList()
                        if (head.isEmpty()) return@use
                        val path = head[0].split(' ')[1]
                        val ua = head.firstOrNull { h -> h.startsWith("User-Agent:", true) }?.substringAfter(':')?.trim().orEmpty()
                        seen.add(path to ua)
                        val a = route(path, ua)
                        if (a == null) { waiting.countDown(); r.read(); return@use }
                        val b = a.second.toByteArray()
                        it.getOutputStream().apply {
                            write("HTTP/1.1 ${a.first} X\r\nContent-Length: ${b.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(b); flush()
                        }
                    } } }
                }
            }
        }

        fun stop() = socket.close()
    }

    /** Stored values in memory; notes the thread of every commit() that carries the playlists. */
    private class Prefs : SharedPreferences {
        val map = ConcurrentHashMap<String, Any>()
        /** true = the storage is full: like Android, the values are there until the app ends, but not on the disk. */
        @Volatile var full = false
        val listCommits = CopyOnWriteArrayList<Thread>()
        override fun getAll(): MutableMap<String, *> = HashMap(map)
        override fun getString(k: String, d: String?) = map[k] as? String ?: d
        @Suppress("UNCHECKED_CAST") override fun getStringSet(k: String, d: MutableSet<String>?) = map[k] as? MutableSet<String> ?: d
        override fun getInt(k: String, d: Int) = map[k] as? Int ?: d
        override fun getLong(k: String, d: Long) = map[k] as? Long ?: d
        override fun getFloat(k: String, d: Float) = map[k] as? Float ?: d
        override fun getBoolean(k: String, d: Boolean) = map[k] as? Boolean ?: d
        override fun contains(k: String) = map.containsKey(k)
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun edit() = object : SharedPreferences.Editor {
            private val put = LinkedHashMap<String, Any?>()
            private fun set(k: String, v: Any?): SharedPreferences.Editor { put[k] = v; return this }
            override fun putString(k: String, v: String?) = set(k, v)
            override fun putStringSet(k: String, v: MutableSet<String>?) = set(k, v)
            override fun putInt(k: String, v: Int) = set(k, v)
            override fun putLong(k: String, v: Long) = set(k, v)
            override fun putFloat(k: String, v: Float) = set(k, v)
            override fun putBoolean(k: String, v: Boolean) = set(k, v)
            override fun remove(k: String) = set(k, null)
            override fun clear(): SharedPreferences.Editor { map.clear(); return this }
            override fun apply() { for ((k, v) in put) if (v == null) map.remove(k) else map[k] = v }
            override fun commit(): Boolean { if ("lists" in put) listCommits.add(Thread.currentThread()); apply(); return !full }
        }
    }

    private class Ctx(val dir: File) : ContextWrapper(null) {
        val prefs = ConcurrentHashMap<String, Prefs>()
        override fun getApplicationContext(): Context = this
        override fun getFilesDir(): File = dir
        override fun getCacheDir(): File = dir
        override fun getSharedPreferences(name: String, mode: Int) = prefs.getOrPut(name) { Prefs() }
    }

    private val dir = Files.createTempDirectory("store").toFile()
    private val ctx = Ctx(dir)
    private val main get() = ctx.getSharedPreferences("ipvio", 0)
    private var server: Server? = null

    private fun serve(route: (String, String) -> Pair<Int, String>?) = Server(route).also { server = it }

    /** The app as it starts with [urls] stored, the first one active. */
    private fun start(vararg urls: String) {
        main.map["lists"] = PlaylistListLogic.toJson(urls.mapIndexed { i, u -> PlaylistListLogic.Entry("List $i", u) })
        assertEquals(urls[0], PlaylistStore.savedUrl(ctx))
        main.listCommits.clear()
    }

    private fun reset() {
        PlaylistStore.lists.clear()
        PlaylistStore.active = 0
        for (f in listOf("inited", "initing")) PlaylistStore.javaClass.getDeclaredField(f).apply { isAccessible = true }.setBoolean(null, false)
        PlaylistStore.unreadable = false
        for (f in listOf("missedToken", "rescuedToken")) PlaylistStore.javaClass.getDeclaredField(f).apply { isAccessible = true }.set(null, null)
        Secrets.holdKey = false
        retrying(false)
    }

    /** true = the repeated reading of the start is not started (it needs the Android main thread). */
    private fun retrying(on: Boolean) = PlaylistStore.javaClass.getDeclaredField("retrying").apply { isAccessible = true }.setBoolean(null, on)

    @Before fun before() = reset()
    @After fun after() { server?.stop(); reset(); HostFailover.setGroups(emptyList()); dir.deleteRecursively() }

    private fun waitFor(ms: Long = 5_000, done: () -> Boolean): Boolean {
        val end = System.nanoTime() + ms * 1_000_000
        while (System.nanoTime() < end) { if (done()) return true; Thread.sleep(5) }
        return done()
    }

    private fun stored() = PlaylistListLogic.parse(main.getString("lists", null)).map { it.name }

    private fun order(url: String): Map<*, *> =
        PlaylistStore.javaClass.getDeclaredMethod("fetchOrder", Context::class.java, String::class.java).apply { isAccessible = true }.invoke(PlaylistStore, ctx, url) as Map<*, *>

    /** S2-15: the key press that renames or switches does not wait for the encryption and the storage. */
    @Test
    fun theListIsNotStoredOnTheThreadOfTheKeyPress() {
        start("http://a.example/1.m3u", "http://a.example/2.m3u")
        for (n in 1..20) { PlaylistStore.rename(ctx, 0, "Name $n"); PlaylistStore.activate(ctx, n % 2) }
        PlaylistStore.rename(ctx, 1, "Last")
        assertTrue(waitFor { stored() == listOf("Name 20", "Last") && main.getInt("active", -1) == 0 })
        assertFalse(Thread.currentThread() in main.listCommits)
    }

    private val copy get() = File(dir, "ipvio_lists.copy")

    /** T-633: the preferences are empty at the next start (damaged by a power cut): playlists and the active one come back. */
    @Test
    fun theListComesBackWhenThePreferencesWereLost() {
        start("http://a.example/1.m3u", "http://a.example/2.m3u")
        PlaylistStore.activate(ctx, 1)
        assertTrue(waitFor { copy.exists() && PlaylistListLogic.decodeCopy(copy.readText())?.active == 1 })
        main.map.clear(); reset()
        assertEquals("http://a.example/2.m3u", PlaylistStore.savedUrl(ctx))
        assertEquals(listOf("http://a.example/1.m3u", "http://a.example/2.m3u"), PlaylistStore.allUrls(ctx))
    }

    /** T-633: an older copy never brings a deleted playlist back while the preferences are there. */
    @Test
    fun theCopyIsNotUsedWhileTheListIsStored() {
        copy.writeText(PlaylistListLogic.encodeCopy(PlaylistListLogic.Copy(0, null, PlaylistListLogic.toJson(listOf(PlaylistListLogic.Entry("Old", "http://a.example/old.m3u"))))))
        main.map["lists"] = "[]"
        assertEquals(emptyList<String>(), PlaylistStore.allUrls(ctx))
    }

    /** T-633: a stored list that cannot be read is kept when another playlist is added, and counts as missing until then. */
    @Test
    fun anUnreadableListIsKeptWhenAPlaylistIsAdded() {
        main.map["lists_enc"] = "v1:unreadable"
        retrying(true)
        assertTrue(PlaylistStore.savedListMissing(ctx))
        PlaylistStore.importLists(ctx, org.json.JSONArray(PlaylistListLogic.toJson(listOf(PlaylistListLogic.Entry("New", "http://a.example/new.m3u")))))
        assertFalse(PlaylistStore.savedListMissing(ctx))
        assertEquals(listOf("v1:unreadable"), PlaylistListLogic.stashTokens(main.getString("lists_enc_stash", null)))
        assertEquals(listOf("New"), stored())
    }

    private val rescue get() = File(dir, "ipvio_lists.rescue")
    private fun rescueOf(token: String, active: Int, vararg names: String) = rescue.writeText(PlaylistListLogic.encodeRescue(
        PlaylistListLogic.Rescue(active, PlaylistListLogic.mark(token), names.map { PlaylistListLogic.Entry(it, "http://a.example/$it.m3u") })))
    private fun names() = PlaylistStore.lists.map { it.name }
    private fun rescuedNames() = PlaylistListLogic.decodeRescue(rescue.takeIf { it.exists() }?.readText())?.entries?.map { it.name }

    /** T-639: the secure key is gone: the playlists and the active one are there at once, and no new key is made yet. */
    @Test
    fun theRescueCopyShowsThePlaylistsWithoutTheKey() {
        main.map["lists_enc"] = "v1:unreadable"; main.map["active"] = 1
        rescueOf("v1:unreadable", 1, "A", "B")
        assertEquals("http://a.example/B.m3u", PlaylistStore.savedUrl(ctx))
        assertEquals(listOf("A", "B"), names())
        assertFalse(PlaylistStore.savedListMissing(ctx))
        assertFalse(PlaylistStore.hasUnreadable(ctx))
        assertTrue(Secrets.holdKey)
    }

    /** T-639: a playlist deleted while the key is missing stays deleted: the unreadable list is not kept for later. */
    @Test
    fun aPlaylistDeletedAfterTheRescueStaysDeleted() {
        main.map["lists_enc"] = "v1:unreadable"
        rescueOf("v1:unreadable", 0, "A", "B")
        PlaylistStore.savedUrl(ctx)
        PlaylistStore.remove(ctx, 0)
        assertTrue(waitFor { stored() == listOf("B") && rescuedNames() == listOf("B") })
        assertFalse(main.contains("lists_enc_stash"))
        reset()
        PlaylistStore.savedUrl(ctx)
        assertEquals(listOf("B"), names())
    }

    /** T-639: an older rescue copy (its last write failed) is shown, and the newer unreadable list is still waited for and kept. */
    @Test
    fun anOlderRescueCopyDoesNotReplaceTheUnreadableList() {
        main.map["lists_enc"] = "v1:newer"
        rescueOf("v1:older", 0, "A")
        retrying(true)
        PlaylistStore.savedUrl(ctx)
        assertEquals(listOf("A"), names())
        assertTrue(PlaylistStore.hasUnreadable(ctx))
        PlaylistStore.rename(ctx, 0, "A2")
        assertTrue(waitFor { stored() == listOf("A2") })
        assertEquals(listOf("v1:newer"), PlaylistListLogic.stashTokens(main.getString("lists_enc_stash", null)))
    }

    /** T-639: preferences and second copy are both gone. */
    @Test
    fun theRescueCopyIsTheLastWayBack() {
        start("http://a.example/1.m3u", "http://a.example/2.m3u")
        PlaylistStore.activate(ctx, 1)
        assertTrue(waitFor { PlaylistListLogic.decodeRescue(rescue.takeIf { it.exists() }?.readText())?.active == 1 })
        main.map.clear(); copy.delete(); reset()
        assertEquals("http://a.example/2.m3u", PlaylistStore.savedUrl(ctx))
        assertEquals(2, PlaylistStore.lists.size)
    }

    /** T-639: without any rescue copy the key is held back for three starts, then it counts as lost. */
    @Test
    fun theKeyIsHeldBackForThreeStarts() {
        main.map["lists_enc"] = "v1:unreadable"
        val end = PlaylistStore.javaClass.getDeclaredMethod("keyWaitEnded", Context::class.java).apply { isAccessible = true }
        repeat(PlaylistListLogic.KEY_STARTS) {
            reset(); retrying(true)
            assertTrue(PlaylistStore.savedListMissing(ctx))
            assertTrue(Secrets.holdKey)
            end.invoke(PlaylistStore, ctx)
        }
        assertFalse(Secrets.holdKey)
        reset(); retrying(true); PlaylistStore.savedUrl(ctx)
        assertFalse(Secrets.holdKey)
        assertEquals("v1:unreadable", main.getString("lists_enc", null))
    }

    /** S4-13: the category order is asked for with the identifier of the playlist. */
    @Test
    fun theCategoryOrderUsesTheIdentifierOfThePlaylist() {
        val s = serve { p, _ -> 200 to """[{"category_name":"${p.substringAfter("action=")} B"},{"category_name":"${p.substringAfter("action=")} A"}]""" }
        val url = s.base + "/get.php?username=u&password=p"
        start(url)
        assertEquals(6, order(url).size)
        assertEquals(setOf(PlaylistUaLogic.VLC), s.seen.map { it.second }.toSet())
        s.seen.clear()
        PlaylistStore.setNativeUa(ctx, url, true)
        assertEquals(6, order(url).size)
        assertEquals(setOf(PlaylistUaLogic.pick(true, BuildConfig.VERSION_NAME)), s.seen.map { it.second }.toSet())
    }

    /** S4-13: a provider that accepts only the value sent until now still gives its order, with one request more. */
    @Test
    fun aProviderThatKnowsOnlyTheOldIdentifierStillGivesTheOrder() {
        val s = serve { _, ua -> if (ua.startsWith("Mozilla/")) 200 to """[{"category_name":"A"}]""" else 403 to "no" }
        val url = s.base + "/get.php?username=u&password=p"
        start(url)
        assertEquals(mapOf("A" to 0), order(url))
        assertEquals(4, s.seen.size)
    }

    /** S4-13: the subscription end of another playlist is asked for with that playlist's identifier, not the active one's. */
    @Test
    fun anotherPlaylistIsAskedWithItsOwnIdentifier() {
        val s = serve { _, _ -> 200 to """{"user_info":{"auth":1,"status":"Active","exp_date":"1900000000"}}""" }
        val first = s.base + "/get.php?username=one&password=p"
        val second = s.base + "/get.php?username=two&password=p"
        start(first, second)
        PlaylistStore.setNativeUa(ctx, second, true)
        val own = PlaylistUaLogic.pick(true, BuildConfig.VERSION_NAME)
        assertNotNull(PlaylistStore.xtreamApi(ctx).expiry(XtreamLogic.fromUrl(second)!!))
        assertNotNull(PlaylistStore.xtreamApi(ctx).expiry(XtreamLogic.fromUrl(first)!!))
        assertEquals(listOf(own, PlaylistUaLogic.VLC), s.seen.map { it.second })
    }

    /** S4-21: "Cancel" ends the request the portal does not answer (before: up to 60 s until it timed out). */
    @Test
    fun cancelEndsTheRunningPortalRequest() = runBlocking {
        val s = serve { p, _ -> if ("action=get_all_channels" in p) null else 200 to """{"js":{"token":"abc"}}""" }
        val url = StalkerLogic.source(s.base + "/portal.php", "00:1A:79:00:00:01")!!.encode()
        start(url)
        val load = async(Dispatchers.Default) { runCatching { PlaylistStore.refreshCacheOnly(ctx, url) } }
        assertTrue(s.waiting.await(10, TimeUnit.SECONDS))
        PlaylistStore.cancel()
        assertNotNull(withTimeoutOrNull(5_000) { load.await() })
        assertFalse(PlaylistStore.loadRunning)
    }

    /** S4-24: what a load that was ended with the app left behind goes, a file of today stays. */
    @Test
    fun oldPartFilesAreRemovedWhenALoadStarts() {
        val tmp = File(System.getProperty("java.io.tmpdir")!!)
        val old = listOf(File(tmp, "ipvio_vod1580.part"), File(tmp, "ipvio_ser1580.part"))
        val today = File(tmp, "ipvio_vod1581.part")
        val other = File(tmp, "other1580.part")
        try {
            for (f in old + today + other) { f.writeText("x"); if (f != today) f.setLastModified(System.currentTimeMillis() - 2 * 86_400_000L) }
            val s = serve { _, _ -> 200 to """{"user_info":{"auth":1,"status":"Active"}}""" }
            runCatching { XtreamApi(Net.base, "x").write(XtreamLogic.Acct(s.base, "u", "p"), java.io.StringWriter()) }
            assertEquals(listOf(false, false, true, true), (old + today + other).map { it.exists() })
        } finally {
            (old + today + other).forEach { it.delete() }
        }
    }

    /** T-684: storage full: the app says so, and stores the playlists as soon as there is room. */
    @Test
    fun aFullStorageIsNotSilent() {
        start("http://a.example/1.m3u")
        main.full = true
        PlaylistStore.rename(ctx, 0, "New")
        assertTrue(waitFor { PlaylistStore.notStored })
        main.full = false
        PlaylistStore.rename(ctx, 0, "Newer")
        assertTrue(waitFor { !PlaylistStore.notStored })
    }
}
