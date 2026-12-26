package com.ipvio.stream

/**
 * T-638: before, a series with a comma in its name was stored under the id of the text after its last comma ("s_la série" for
 * "Diane, la série"). This finds the id it has now, so favourites and progress can be copied over ([SeriesMove]). Pure logic,
 * no Android, covered by `SeriesMoveLogicTest`.
 */
object SeriesMoveLogic {
    /** The comma inside a series id (`XtreamLogic.name`, [M3uNameLogic.seriesName]). */
    const val COMMA = '‚'

    /** What the parser adds for a series split off from another one ([SeriesKeyLogic]): never the heir of an old id. */
    private val SPLIT_OFF = Regex("""~(?:vf|vostfr|(?:19|20)\d{2}|us|uk|au|nz|ca|g[0-9a-f]{1,8})$""")

    /** Id the series [id] had before; null = it had the same one, or it is a series split off. */
    fun oldId(id: String): String? {
        val at = id.lastIndexOf(COMMA)
        if (at < 0 || !id.startsWith("s_") || SPLIT_OFF.containsMatchIn(id)) return null
        val rest = M3uParser.trimEnds(id.substring(at + 1))
        return if (rest.isEmpty()) null else "s_$rest"
    }

    /** Series of the list that can be meant by the stored ids [wanted]: old id to the ids of today. */
    fun heirs(wanted: Set<String>, ids: Iterable<String>): Map<String, List<String>> {
        val out = HashMap<String, LinkedHashSet<String>>()
        if (wanted.isEmpty()) return emptyMap()
        for (id in ids) {
            val old = oldId(id) ?: continue
            if (old in wanted) out.getOrPut(old) { LinkedHashSet() }.add(id)
        }
        return out.mapValues { it.value.toList() }
    }

    /** End of an address without its header tags: the file of the episode ("12345.mkv"); login and server may have changed. */
    private fun fileOf(url: String): String = url.substringBefore('|').substringBefore('?').substringAfterLast('/')

    /** The one series among [heirs] that has the episode of the stored address [url]; null = none, or not clear. */
    fun byAddress(heirs: List<Item>, url: String): Item? {
        val f = fileOf(url)
        if (f.isEmpty()) return null
        return heirs.filter { s -> s.episodes.any { e -> fileOf(e.url) == f || e.variants.any { fileOf(it.url) == f } } }.singleOrNull()
    }

    /** [list] with the new id of every id in [moves] right behind it; the old one stays. The same list when nothing is added. */
    fun withNew(list: List<String>, moves: Map<String, String>): List<String> {
        val have = list.toHashSet()
        if (list.none { id -> moves[id].let { it != null && it !in have } }) return list
        val out = ArrayList<String>(list.size + moves.size)
        for (id in list) {
            out.add(id)
            moves[id]?.let { if (have.add(it)) out.add(it) }
        }
        return out
    }

    /** [list] cut to [limit]: the last ones that were copied ([copied]) go first, so no other title is lost for a copy. */
    fun <T> fit(list: List<T>, limit: Int, copied: (T) -> Boolean): List<T> {
        val out = list.toMutableList()
        var i = out.lastIndex
        while (out.size > limit && i >= 0) { if (copied(out[i])) out.removeAt(i); i-- }
        return out.take(limit)
    }

    /** Resume points with a copy for every moved series ([moves]: old id to id and title of today). */
    fun withNewEntries(list: List<Entry>, moves: Map<String, Pair<String, String>>): List<Entry> {
        val have = list.mapTo(HashSet()) { it.itemId }
        val out = ArrayList<Entry>(list.size + moves.size)
        for (e in list) {
            out.add(e)
            val (id, title) = moves[e.itemId] ?: continue
            if (!have.add(id)) continue
            val se = if (e.season == 0 && e.ep == 0) ResumeLogic.seasonEp(e.title) else e.season to e.ep
            out.add(e.copy(itemId = id, title = if (se == null) title else title + " S" + se.first + "E" + se.second))
        }
        return if (out.size == list.size) list else out
    }
}
