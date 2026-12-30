package com.ipvio.stream

/**
 * T-717: "All channels" for French viewers in the order of French television: the national channels by their number (numbering since
 * June 2025), then the Canal+ channels, then every other channel as in the playlist. Only channels in French are moved. Applies when
 * French is one of the viewer's languages ([LangMergeLogic.pref]). Pure logic, no Android imports.
 */
object TntOrderLogic {
    /** Names of each number, as [LiveBundleLogic.baseName] writes them (lower case, no quality, no space after a letter). */
    private val NUMBERS: List<List<String>> = listOf(
        listOf("tf1"), listOf("france2"), listOf("france3"), listOf("france4"), listOf("france5"),
        listOf("m6"), listOf("arte"), listOf("lcp", "lcpan", "publicsenat", "lcppublicsenat"), listOf("w9"), listOf("tmc"),
        listOf("tfx"), listOf("gulli"), listOf("bfmtv", "bfm"), listOf("cnews"), listOf("lci"),
        listOf("franceinfo"), listOf("cstar"), listOf("t18"), listOf("novo19"), listOf("tf1seriesfilms", "tf1seriesfilm"),
        listOf("lequipe", "lequipe21", "equipe21"), listOf("6ter"), listOf("rmcstory"), listOf("rmcdecouverte"), listOf("rmclife", "cherie25")
    )
    private val NUMBER: Map<String, Int> = HashMap<String, Int>().apply { NUMBERS.forEachIndexed { i, l -> l.forEach { put(it, i + 1) } } }

    /** The Canal+ channels by what follows the name. Others follow, then the event channels ("LIVE 1", "BOX OFFICE 1") by number. */
    private val CANAL = listOf("", "foot", "sport", "sport360", "360", "premierleague", "top14", "cinema", "cinemas", "boxoffice", "grandecran", "series", "docs", "kids")
    private val IS_CANAL = Regex("""(?i)(?<![\p{L}0-9])canal\s?(\+|plus(?![\p{L}]))""")
    private val EVENT = Regex("""^(live|boxoffice)\s?(\d+)$""")

    private const val CANAL_START = 1_000
    /** Every channel that keeps its place in the playlist. */
    const val REST = 10_000

    /** Place of the channel [title]: 1 to 25, from 1,000 on Canal+, [REST] for all others. */
    fun place(title: String): Int = placeNow(title).takeIf { it != REST }
        ?: MARK.find(title)?.let { placeNow(title.substring(it.range.last + 1)) } ?: REST

    /** A country mark with a sign behind it, as in "FR \u2605 TF1"; [LiveBundleLogic.baseName] knows only "FR:", "[FR]" and "FR -". */
    private val MARK = Regex("""^\s*[A-Za-z]{2,3}\s*[^\p{L}0-9\s]+\s*(?=[\p{L}0-9])""")

    private fun placeNow(title: String): Int {
        val base = LiveBundleLogic.baseName(title)
        val name = base.replace(" ", "")
        NUMBER[name]?.let { return it }
        if (!name.startsWith("canal") || !IS_CANAL.containsMatchIn(title)) return REST
        val rest = name.removePrefix("canal").removePrefix("plus")
        val i = CANAL.indexOf(rest)
        if (i >= 0) return CANAL_START + i
        val e = EVENT.find(rest) ?: return CANAL_START + 100
        return CANAL_START + (if (e.groupValues[1] == "live") 200 else 400) + (e.groupValues[2].toIntOrNull()?.coerceAtMost(199) ?: 199)
    }

    /** [list] in this order; channels with the same place stay in their order. [list] itself when nothing moves. */
    fun <T> sort(list: List<T>, lang: (T) -> String, title: (T) -> String): List<T> {
        val at = IntArray(list.size) { i -> list[i].let { if (lang(it) == "fr") place(title(it)) else REST } }
        if ((1 until at.size).none { at[it] < at[it - 1] }) return list
        return list.indices.sortedBy { at[it] }.map { list[it] }
    }

    fun active(pref: List<String>): Boolean = "fr" in pref
}

/** T-717: the sorted lists of the last screens, by list object. */
internal object TntOrder {
    private val cache = LastResults<List<Item>>(max = 3)

    private fun on(list: List<Item>) = list.size > 1 && TntOrderLogic.active(LangVersions.pref())

    fun get(list: List<Item>): List<Item> = if (!on(list)) list else cache.get(list) { TntOrderLogic.sort(list, { it.lang }, { it.title }) }

    /** The result when it is known (or nothing is to be sorted), else null: safe while composing. */
    fun peek(list: List<Item>): List<Item>? = if (!on(list)) list else cache.peek(list)

    fun clear() = cache.clear()
}
