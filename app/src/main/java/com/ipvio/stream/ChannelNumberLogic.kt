package com.ipvio.stream

/**
 * T-719: channel numbers as on a French set-top box, made from the order of [TntOrderLogic]. Up to 99 a channel that is recognised by
 * its name always has the same number: 1-25 national channels, 30-49 Canal+, 51-60 beIN, 61-71 Ligue 1+, 72-79 RMC Sport, Eurosport and
 * L'Equipe Live, 81-99 DAZN. From 100 on each theme starts at a full hundred and counts up, so these numbers can move when the provider
 * adds channels. All versions of a channel share its number. Pure logic, no Android imports.
 */
object ChannelNumberLogic {
    /** Four digits can be typed; channels behind that have no number. */
    const val MAX = 9_999
    private const val THEMES = 100

    private val THEME_STARTS = with(TntOrderLogic) { intArrayOf(SHOWS, CINEMA, DOCS, KIDS, NEWS, MUSIC, REGIONS, EVENTS, ROUND_CLOCK, OTHER_FRENCH, REST) }

    /** Numbers by channel name, and the first channel of each number in the sorted [list]. */
    class Numbers<T> internal constructor(val list: List<T>, private val byName: Map<String, Int>, private val first: Map<Int, T>) {
        /** Number of a channel, 0 = none. */
        fun of(title: String, lang: String): Int = byName[key(title, lang)] ?: 0
        fun channel(number: Int): T? = first[number]
    }

    /** [list] in the order of the numbers. [numbers] is null when the list has no channel below 100, i.e. no known French one. */
    class Result<T>(val list: List<T>, val numbers: Numbers<T>?)

    /** What all versions of a channel have in common. */
    internal fun key(title: String, lang: String): String =
        if (lang == "fr") TntOrderLogic.nameOf(title).ifEmpty { title } else lang + "|" + LiveBundleLogic.baseName(title).ifEmpty { title }

    /** The number that belongs to a place in the order, or 0. */
    private fun fixed(place: Int): Int = with(TntOrderLogic) {
        when (place) {
            in 1..25 -> place
            in CANAL..CANAL + 13 -> 30 + place - CANAL
            in BEIN + 1..BEIN + 3 -> 50 + place - BEIN
            in BEIN + 104..BEIN + 110 -> 50 + place - BEIN - 100
            LIGUE1 -> 61
            in LIGUE1 + 2..LIGUE1 + 10 -> 60 + place - LIGUE1
            LIGUE1 + 1 -> 71   // beside "Ligue 1+", which is the main channel
            SPORT + 1, SPORT + 2 -> 71 + place - SPORT
            SPORT + 100, SPORT + 101 -> 74 + place - SPORT - 100
            DAZN + 1, DAZN + 2 -> 80 + place - DAZN
            else -> 0
        }
    }

    /** Free numbers of the same block, for its channels without a number of their own. */
    private fun room(place: Int): IntRange = with(TntOrderLogic) {
        when (place) {
            in CANAL until BEIN -> 44..49
            in SPORT until DAZN -> 76..79
            in DAZN until MORE_SPORT -> 83..99
            else -> IntRange.EMPTY
        }
    }

    fun <T> assign(list: List<T>, lang: (T) -> String, title: (T) -> String, group: (T) -> String): Result<T> {
        val at = TntOrderLogic.places(list, lang, title, group)
        val order = list.indices.sortedBy { at[it] }
        val byName = HashMap<String, Int>()
        val used = HashSet<Int>()
        val number = IntArray(list.size)
        var next = THEMES
        var theme = -1
        for (i in order) {
            val key = key(title(list[i]), lang(list[i]))
            number[i] = byName.getOrPut(key) {
                val place = at[i]
                val own = fixed(place)
                // Two names of one national channel (BFM, BFM TV) share its number
                if (own > 0 && (own <= 25 || own !in used)) return@getOrPut own.also { used.add(it) }
                room(place).firstOrNull { it !in used }?.let { used.add(it); return@getOrPut it }
                val t = THEME_STARTS.indexOfLast { place >= it }   // -1 = sport, also what found no room below 100
                if (t != theme) { theme = t; next = maxOf((next + 99) / 100 * 100, THEMES * (t + 2)) }
                if (next > MAX) 0 else next++
            }
        }
        if (used.isEmpty()) return Result(if ((1 until at.size).none { at[it] < at[it - 1] }) list else order.map { list[it] }, null)
        val byNumber = order.sortedBy { if (number[it] == 0) Int.MAX_VALUE else number[it] }
        val sorted = if (byNumber.indices.all { byNumber[it] == it }) list else byNumber.map { list[it] }
        val first = HashMap<Int, T>()
        for (i in byNumber) if (number[i] > 0 && number[i] !in first) first[number[i]] = list[i]
        return Result(sorted, Numbers(sorted, byName, first))
    }

    private val QUALITY = Regex("""(?i)(?<![\p{L}0-9])(8k|4k|uhd|fhd|full\s?hd|hd|sd)(?![\p{L}0-9])(\+(?=\W|$))?""")
    private val EVENTS_ONLY = Regex("""(?i)(?<=\bbein\b.{0,30})\s*-?\s*events?\s+only\s*$""")
    private val SIGNS = Regex("""\p{So}+""")
    private val SPACES = Regex("""\s{2,}""")

    /** "FR \u2605 TF1 FHD \u25C9" as "TF1". [dropQuality]: only where the quality stands beside the name. */
    fun name(title: String, dropQuality: Boolean): String {
        var t = SIGNS.replace(TntOrderLogic.unmark(title), " ")
        if (dropQuality) t = QUALITY.replace(t, " ")
        t = EVENTS_ONLY.replace(t, "")
        t = SPACES.replace(t, " ").trim().trimEnd('-', '|', ':').trim()
        return t.ifEmpty { title }
    }

    private val FRENCH_MARK = Regex("""^\s*FR\s*[^\p{L}0-9\s+&'./-]+\s*(?=\S)""")

    /** "FR \u2756 SPORTS" as "SPORTS"; the mark of another country stays, or two categories would look the same. */
    fun category(name: String): String = FRENCH_MARK.replaceFirst(name, "").trim().ifEmpty { name }

    /** Row of the channel that was watched last: [history] is newest first; [versions] = ids behind a row. 0 = none known: the first channel. */
    fun <T> startRow(history: List<String>, rows: List<T>, idOf: (T) -> String, versions: (T) -> List<T>, skip: (T) -> Boolean): Int {
        val rank = HashMap<String, Int>()
        history.forEachIndexed { i, id -> rank.putIfAbsent(id, i) }
        var best = Int.MAX_VALUE
        var row = 0
        if (rank.isEmpty()) return 0
        rows.forEachIndexed { i, r ->
            val own = minOf(rank[idOf(r)] ?: Int.MAX_VALUE, versions(r).minOfOrNull { rank[idOf(it)] ?: Int.MAX_VALUE } ?: Int.MAX_VALUE)
            if (own < best && !skip(r)) { best = own; row = i }
        }
        return row
    }
}
