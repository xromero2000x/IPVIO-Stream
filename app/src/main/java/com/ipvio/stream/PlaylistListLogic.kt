package com.ipvio.stream

import org.json.JSONArray
import org.json.JSONObject

/**
 * T-175 (issue #255, topic 2): reading, merging and keeping the stored playlist list when the Android keystore is not ready
 * right after a box start. Uses org.json only (available in JVM tests through the test dependency; no Android classes).
 */
object PlaylistListLogic {
    /** Name and address of one stored playlist. */
    data class Entry(val name: String, val url: String)

    /** Entries of a stored list. A damaged entry is skipped, the entries after it are kept. A damaged array gives an empty list. */
    fun parse(json: String?): List<Entry> {
        if (json == null) return emptyList()
        val a = try { JSONArray(json) } catch (e: Exception) { return emptyList() }
        val out = ArrayList<Entry>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val name = o.optString("name", "")
            val url = o.optString("url", "")
            if (url.isNotBlank()) out.add(Entry(name.ifBlank { url }, url))
        }
        return out
    }

    /** [current] followed by the recovered entries whose address is not in it yet (same address = same playlist). */
    fun merge(current: List<Entry>, recovered: List<Entry>): List<Entry> {
        val seen = HashSet<String>()
        current.forEach { seen.add(it.url.trim()) }
        val out = ArrayList(current)
        for (r in recovered) if (seen.add(r.url.trim())) out.add(r)
        return out
    }

    /** Stored copies that could not be read: a JSON array of tokens. */
    fun stashTokens(stash: String?): List<String> {
        if (stash == null) return emptyList()
        val a = try { JSONArray(stash) } catch (e: Exception) { return emptyList() }
        return (0 until a.length()).mapNotNull { a.optString(it, "").ifEmpty { null } }
    }

    /** [token] added to the stash text; a token that is in it already is not added twice. */
    fun stashAdd(stash: String?, token: String): String {
        val l = stashTokens(stash)
        return JSONArray(if (token in l) l else l + token).toString()
    }

    /** The stash text without [token]; null when nothing is left. */
    fun stashRemove(stash: String?, token: String): String? {
        val l = stashTokens(stash).filter { it != token }
        return if (l.isEmpty()) null else JSONArray(l).toString()
    }

    /**
     * T-548 (#367): index of the active playlist after recovered playlists joined. [current] = the list in memory before that. When it
     * has entries, its active playlist stays ([active]). When it was empty (keystore late at the start), the stored choice counts:
     * [storedActive] is an index into [stored], the list saved last. Before, it was cut to 0 and the first playlist became the active one.
     */
    fun activeAfterRecovery(current: List<Entry>, active: Int, stored: List<Entry>, storedActive: Int, merged: List<Entry>): Int {
        val old = if (current.isNotEmpty()) current.getOrNull(active) else stored.getOrNull(storedActive)
        val at = if (old == null) -1 else merged.indexOfFirst { it.url.trim() == old.url.trim() }
        return if (at >= 0) at else (if (current.isNotEmpty()) active else storedActive).coerceIn(0, maxOf(merged.size - 1, 0))
    }

    /** Is playlist [i] on screen next to the main one? Then the screen has to be rebuilt when it changes or goes. */
    fun <K> shownBesideMain(i: Int, active: Int, key: K, shown: Set<K>): Boolean = i != active && key in shown

    /**
     * T-548: index of the active playlist after entry [removed] was taken out and [left] playlists are left. The same playlist stays
     * active; when it was the removed one, the next one follows (the last one when there is none).
     */
    fun activeAfterRemoval(active: Int, removed: Int, left: Int): Int =
        (if (removed < active) active - 1 else active).coerceIn(0, maxOf(left - 1, 0))

    /** T-548: does [PlaylistStore.retryUnreadable] try again? [done] = every copy was read or none is left, [long] = the retries of the start. */
    fun retryAgain(done: Boolean, long: Boolean, tries: Int): Boolean = !done && long && tries < RETRIES

    /** Tries at the start, 5 s apart. */
    const val RETRIES = 12

    /**
     * T-633: must the stored list [prev] be kept before a new one is written over it? Yes when it cannot be read now, and also when
     * it could not be read at the start ([missed]): its playlists are not in memory then, even if the keystore works by now.
     */
    fun keepBeforeOverwrite(prev: String?, missed: String?, readable: (String) -> Boolean): Boolean =
        prev != null && (prev == missed || !readable(prev))

    /** T-633: the playlists in memory are none, but only because the stored ones could not be read. A backup of this would hold none. */
    fun savedListMissing(unreadable: Boolean, inMemory: Int): Boolean = unreadable && inMemory == 0

    /** T-633: the second copy of the stored list: exactly what the preferences hold ([enc] encrypted, or [plain] without a keystore). */
    data class Copy(val active: Int, val enc: String?, val plain: String?)

    fun encodeCopy(c: Copy): String = JSONObject().put("active", c.active).putOpt("enc", c.enc).putOpt("plain", c.plain).toString()

    /** Null for a missing or damaged copy. */
    fun decodeCopy(text: String?): Copy? = try {
        val o = JSONObject(text ?: "")
        val enc = o.optString("enc", "").ifEmpty { null }
        val plain = o.optString("plain", "").ifEmpty { null }
        if (enc == null && plain == null) null else Copy(o.optInt("active", 0), enc, plain)
    } catch (e: Exception) { null }

    /** T-633: preference keys that show that a playlist list was stored (also an empty one, after the last playlist was deleted). */
    val STORED_KEYS = listOf("lists_enc", "lists", "url", "lists_enc_stash", "lists_enc_unreadable")

    /** The copy is used only when the preferences lost the list. A deleted playlist never comes back from it. */
    fun useCopy(stored: (String) -> Boolean): Boolean = STORED_KEYS.none(stored)

    /**
     * T-639: the rescue copy, readable without the secure key of the device. [mark] = fingerprint of the encrypted text stored with it
     * (null = stored as plain text), so the start knows whether both hold the same list.
     */
    data class Rescue(val active: Int, val mark: String?, val entries: List<Entry>)

    fun mark(token: String?): String? = token?.let { t ->
        java.security.MessageDigest.getInstance("SHA-256").digest(t.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
    }

    fun encodeRescue(r: Rescue): String =
        JSONObject().put("active", r.active).putOpt("mark", r.mark).put("lists", JSONArray(toJson(r.entries))).toString()

    /** Null for a missing or damaged file. */
    fun decodeRescue(text: String?): Rescue? = try {
        val o = JSONObject(text ?: "")
        Rescue(o.optInt("active", 0), o.optString("mark", "").ifEmpty { null }, parse(o.getJSONArray("lists").toString()))
    } catch (e: Exception) { null }

    /** T-639: the rescue copy holds exactly the list of the encrypted text [token]. */
    fun sameList(r: Rescue?, token: String?): Boolean = r != null && token != null && r.mark == mark(token)

    /** T-639: starts (each with a full minute of tries) without a readable list and without a rescue copy, then the key counts as lost. */
    const val KEY_STARTS = 3

    /** T-639: is a new secure key held back at this start? Not when the list was read, nor after [KEY_STARTS] starts in vain ([misses]). */
    fun holdKey(listRead: Boolean, waiting: Boolean, misses: Int): Boolean = !listRead && waiting && misses < KEY_STARTS

    /** Serialised list, as stored before encryption. */
    fun toJson(entries: List<Entry>): String {
        val a = JSONArray()
        for (e in entries) a.put(JSONObject().put("name", e.name).put("url", e.url))
        return a.toString()
    }
}
