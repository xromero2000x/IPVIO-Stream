package com.ipvio.stream

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * T-638: favourites, My list, history, resume points, watched marks and choices of a series whose id was made from the end of its
 * name are copied to its id of today ([SeriesMoveLogic]). The old entries stay (older app versions, old backups). Each old id is
 * handled once per profile, so a favourite the user removes later does not come back.
 */
object SeriesMove {
    /** New key in the "ipvio_lib" file of the profile: the old ids already handled, one per line. */
    private const val DONE = "series_moved"
    private fun lib(c: Context) = Profiles.sp(c, "ipvio_lib")
    private fun done(c: Context): Set<String> = (lib(c).getString(DONE, "") ?: "").split("\n").filterTo(HashSet()) { it.isNotBlank() }

    /** Files that hold one entry per title id. */
    private val PER_TITLE = listOf("ipvio_eprog", "ipvio_variants", "ipvio_tracks")

    private fun stored(c: Context): Set<String> {
        val s = HashSet<String>()
        s.addAll(Library.favs.toList()); s.addAll(Library.watch.toList()); s.addAll(History.ids.toList()); s.addAll(Boomer.vod.toList())
        for (e in WatchStore.entries.toList()) s.add(e.itemId)
        s.addAll(ImportedLists.allIds(c))
        for (f in PER_TITLE) Profiles.sp(c, f).all.keys.mapTo(s) { it.removePrefix(EpisodePicturesLogic.key("")) }
        s.removeAll { !it.startsWith("s_") }
        return s
    }

    /**
     * Copies what belongs to a series of [items] (every loaded title) or of the playlist database [cat]. Background thread; the
     * stores are written on the main thread, like everywhere else. Returns true when something was copied.
     */
    suspend fun run(c: Context, items: List<Item>, cat: Catalog?, hidden: Set<String>): Boolean {
        val wanted = withContext(Dispatchers.Main) { stored(c) } - done(c)
        if (wanted.isEmpty()) return false
        val series = items.filter { it.kind == Kind.SERIES }
        val here = HashSet<String>()
        for (s in series) if (s.id in wanted) here.add(s.id)
        val ids = series.map { it.id } + (cat?.commaSeries() ?: emptyList())
        var heirs = SeriesMoveLogic.heirs(wanted - here, ids)
        if (heirs.isEmpty()) return false
        // an old id that is still a series of the list belongs to that one
        val still = cat?.byIds(heirs.keys.toList())?.mapTo(HashSet()) { it.id } ?: emptySet<String>()
        heirs = heirs.filterKeys { it !in still }
        val byId = HashMap<String, Item>()
        val need = heirs.values.flatten().toHashSet()
        for (s in series) if (s.id in need) byId.putIfAbsent(s.id, s)
        cat?.byIdsShown(need - byId.keys, hidden)?.forEach { byId.putIfAbsent(it.id, it) }

        val one = HashMap<String, Item>()                 // old id: the only series it can mean
        val several = HashMap<String, List<Item>>()
        for ((old, l) in heirs) {
            val found = l.mapNotNull { byId[it] }
            if (found.size == 1) one[old] = found[0] else if (found.size > 1) several[old] = found
        }
        if (one.isEmpty() && several.isEmpty()) return false
        withContext(Dispatchers.Main) { copy(c, one, several) }
        Diag.note("Series ids: ${one.size} of your series copied to their full name, ${several.size} not clear")
        return true
    }

    private fun copy(c: Context, one: Map<String, Item>, several: Map<String, List<Item>>) {
        val moves = one.mapValues { it.value.id }
        val resume = one.mapValuesTo(HashMap()) { it.value.id to it.value.title }
        // several shows had this id: the stored address of the resume point says which one was watched
        for (e in WatchStore.entries.toList()) several[e.itemId]?.let { l -> SeriesMoveLogic.byAddress(l, e.url)?.let { resume[e.itemId] = it.id to it.title } }
        Library.copyIds(c, moves)
        History.copyIds(c, moves)
        WatchStore.copyIds(c, resume)
        ImportedLists.copyIds(c, moves)
        SeriesMoveLogic.withNew(Boomer.vod.toList(), moves).let { if (it.size != Boomer.vod.size) Boomer.setVod(c, it) }
        for (f in PER_TITLE) {
            val p = Profiles.sp(c, f)
            val e = p.edit()
            for ((old, new) in moves) for ((from, to) in listOf(old to new, EpisodePicturesLogic.key(old) to EpisodePicturesLogic.key(new))) {
                val v = p.all[from] as? String ?: continue
                if (!p.contains(to)) e.putString(to, v)
            }
            e.apply()
        }
        EpProgress.reload()
        lib(c).edit().putString(DONE, (done(c) + one.keys + several.keys).sorted().joinToString("\n")).apply()
    }
}
