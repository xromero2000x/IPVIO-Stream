package com.ipvio.stream

import org.json.JSONArray
import org.json.JSONObject

/**
 * T-152: pure rules for the stored list of playlists (key `lists_enc` / `lists` in SharedPreferences `ipvio`).
 * No Android imports, so JVM tests cover it (`PlaylistListLogicTest`).
 *
 * Background: right after a box starts, the Android keystore is sometimes not ready yet. The encrypted list then cannot be
 * read, the app started with an empty list, never tried again, and adding a playlist overwrote the stored one. The rules
 * here make sure that an unreadable copy is never lost (it goes into a stash of copies) and that every copy that becomes
 * readable again is merged back.
 */
object PlaylistListLogic {
    /** One stored playlist: shown name and address (same fields as `PlaylistStore.PL`). */
    data class Entry(val name: String, val url: String)

    /**
     * Retry plan after an unreadable list at the start, in milliseconds between two attempts.
     * Sum: 59 s, so the app keeps trying for about one minute. Every return to the app tries again as well.
     */
    val RETRY_DELAYS_MS = listOf(2_000L, 4_000L, 8_000L, 15_000L, 30_000L)

    /**
     * Reads the stored JSON array. A damaged entry (not an object, no address) is skipped; the other entries are kept.
     * An entry without a name gets its address as name. Returns null when [json] is not a JSON array at all.
     */
    fun parse(json: String?): List<Entry>? {
        if (json.isNullOrBlank()) return null
        val a = try { JSONArray(json) } catch (e: Exception) { return null }
        val out = ArrayList<Entry>(a.length())
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val url = o.optString("url", "").trim()
            if (url.isEmpty()) continue
            if (out.any { it.url == url }) continue
            val name = o.optString("name", "").trim().ifEmpty { url }
            out.add(Entry(name, url))
        }
        return out
    }

    /** The JSON array that is stored (same format as before T-152). */
    fun encode(list: List<Entry>): String {
        val a = JSONArray()
        for (e in list) a.put(JSONObject().put("name", e.name).put("url", e.url))
        return a.toString()
    }

    /**
     * Merges a list that became readable again ([recovered]) with the list in use ([current]).
     * The recovered entries come first in their old order; entries added since then follow; an address is kept once.
     */
    fun merge(current: List<Entry>, recovered: List<Entry>): List<Entry> {
        val out = ArrayList<Entry>(recovered.size + current.size)
        for (e in recovered + current) if (out.none { it.url == e.url }) out.add(e)
        return out
    }

    /** Reads the stash of unreadable copies (JSON array of strings). Anything damaged gives an empty stash. */
    fun decodeStash(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(json)
            (0 until a.length()).mapNotNull { a.optString(it, "").takeIf { s -> s.isNotEmpty() } }.distinct()
        } catch (e: Exception) { emptyList() }
    }

    fun encodeStash(stash: List<String>): String = JSONArray(stash.distinct()).toString()

    /** Adds an unreadable copy to the stash. A copy that is already there is not added twice; nothing is ever dropped. */
    fun keep(stash: List<String>, token: String?): List<String> =
        if (token.isNullOrEmpty() || token in stash) stash else stash + token

    /**
     * Result of one recovery attempt over all candidate copies.
     * [merged] = the list to use; [stillUnreadable] = the copies that still cannot be read (they stay in the stash);
     * [changed] = [merged] differs from [current].
     */
    data class Recovery(val merged: List<Entry>, val stillUnreadable: List<String>, val changed: Boolean)

    /**
     * [current] = list in use, [candidates] = stored copies (encrypted tokens) that could not be read before,
     * [decrypt] returns the plain JSON of a token or null when it still cannot be read.
     */
    fun recover(current: List<Entry>, candidates: List<String>, decrypt: (String) -> String?): Recovery {
        // The copies are joined in their order first (the oldest copy first), then put in front of the list in use
        var back = emptyList<Entry>()
        val left = ArrayList<String>()
        for (t in candidates.distinct()) {
            val plain = decrypt(t)
            val parsed = if (plain != null) parse(plain) else null
            // A token that decrypts to something that is not a list is not a playlist list: it is kept, never dropped
            if (parsed == null) { left.add(t); continue }
            back = merge(parsed, back)
        }
        val merged = merge(current, back)
        return Recovery(merged, left, merged != current)
    }
}
