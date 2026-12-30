package com.ipvio.stream

/**
 * T-717, T-718: "All channels" for French viewers in the order of French television: the national channels by their number (numbering
 * since June 2025), Canal+, beIN, Ligue 1+, RMC Sport and Eurosport, DAZN, other sport, then by theme (entertainment, cinema,
 * documentaries, kids, news, music, regions), channels that only carry events, round-the-clock channels, and at the end every channel
 * that is not French, as in the playlist. Applies when French is one of the viewer's languages ([LangMergeLogic.pref]). Pure logic,
 * no Android imports.
 */
object TntOrderLogic {
    /** Names of each number, as [LiveBundleLogic.baseName] writes them (lower case, no quality, no space after a letter). */
    private val NUMBERS: List<List<String>> = listOf(
        listOf("tf1"), listOf("france2"), listOf("france3"), listOf("france4"), listOf("france5"),
        listOf("m6"), listOf("arte"), listOf("lcp", "lcpan", "lcppublicsenat"), listOf("w9"), listOf("tmc"),
        listOf("tfx"), listOf("gulli"), listOf("bfmtv", "bfm"), listOf("cnews"), listOf("lci"),
        listOf("franceinfo"), listOf("cstar"), listOf("t18"), listOf("novo19"), listOf("tf1seriesfilms", "tf1seriesfilm"),
        listOf("lequipe", "lequipe21", "equipe21"), listOf("6ter"), listOf("rmcstory"), listOf("rmcdecouverte"), listOf("rmclife", "cherie25")
    )
    private val NUMBER: Map<String, Int> = HashMap<String, Int>().apply { NUMBERS.forEachIndexed { i, l -> l.forEach { put(it, i + 1) } } }

    // Start of each block
    const val CANAL = 1_000
    const val BEIN = 2_000
    const val LIGUE1 = 3_000
    const val SPORT = 3_500
    const val DAZN = 4_000
    const val MORE_SPORT = 4_500
    const val SHOWS = 5_000
    const val CINEMA = 6_000
    const val DOCS = 7_000
    const val KIDS = 7_500
    const val NEWS = 8_000
    const val MUSIC = 8_500
    const val REGIONS = 9_000
    const val EVENTS = 9_200
    const val ROUND_CLOCK = 9_700
    /** French, but neither the name nor the category says what it is. */
    const val OTHER_FRENCH = 9_900
    /** Every channel that is not French: keeps its place in the playlist. */
    const val REST = 10_000
    /** Inside a theme: channels without a place of their own follow those that have one. */
    private const val LATER = 400

    /** The Canal+ channels by what follows the name; others follow. */
    private val CANAL_NAMES = listOf("", "foot", "sport", "sport360", "360", "premierleague", "top14", "cinema", "cinemas", "boxoffice", "grandecran", "series", "docs", "kids")
    private val SHOW_NAMES = listOf("rtl9", "teva", "parispremiere", "tvbreizh", "13emerue", "serieclub", "warnertv", "warner", "syfy", "scifi", "ab1", "tv5monde", "comedie", "comedycentral", "polar")
    private val CINE_NAMES = listOf("cineocs", "cinepremier", "cinepremiere", "cinefrisson", "cineemotion", "cinefamiz", "cineclub", "cineclassic", "cinefestival")
    private val NEWS_NAMES = listOf("publicsenat", "france24", "bfmbusiness", "euronews", "euronewsfrench")

    private val IS_CANAL = Regex("""(?i)(?<![\p{L}0-9])canal\s?(\+|plus(?![\p{L}]))""")
    private val CANAL_LIVE = Regex("""^live(\d{1,2})$""")
    private val BEIN_NAME = Regex("""^beinsport(max)?(\d{1,2})?$""")
    private val LIGUE1_NAME = Regex("""^ligue1(?: (\d{1,2}))?$""")
    private val DAZN_NAME = Regex("""^dazn(\d{1,3})$""")
    private val EVENT_ONLY = Regex("""(?i)event\s?s?\s+only|only\s+on|live\s+only|\bfanseat\b|\bfff tv \d|\bucl \d|\bppv\b""")
    private val REGION_NAME = Regex("""^france3.+|^f3[a-z]+|1ere$|^bfm(?!tv$|business|2$)[a-z].*|^tv7bordeaux|^tl7$|^tv78$|telenantes|^lachaine32|^maurienne|antennereunion|^moselletv|^tvtours|^astv$|^tvpi$|^tntv$|^tvr$|^biptv$|montblanc|^tahitinui""")

    // Categories of the provider, without accents and in lower case; the first that fits counts
    private val CATEGORIES = listOf(
        Regex("""24/7|pluto|rakuten|samsung tv""") to ROUND_CLOCK,
        Regex("""\bppv\b|\bevents?\b|evenement|champions league""") to EVENTS + LATER,
        Regex("""sport|\bfoot|\bligue|dazn|rugby|tennis""") to MORE_SPORT,
        Regex("""\bcine|\bfilms?\b|movie|\bseries?\b""") to CINEMA + LATER,
        Regex("""decouverte|docu""") to DOCS,
        Regex("""jeunesse|enfant|\bkids?\b|junior""") to KIDS,
        Regex("""\binfo|news|actualite""") to NEWS + LATER,
        Regex("""musi[cq]""") to MUSIC,
        Regex("""\bdom[ -]?tom|region|\blocal|outre[ -]?mer""") to REGIONS + 100,
        Regex("""divertiss|entertain""") to SHOWS + LATER
    )
    // For a channel whose category names no theme ("General", "France HD")
    private val HINTS = listOf(
        Regex("""disney|nickelodeon|boing|cartoon|boomerang|teletoon|^tiji|^piwi|^babytv""") to KIDS,
        Regex("""discovery|natgeo|nationalgeo|histoire|^science|ushuaia|^planete|^animaux|museum""") to DOCS,
        Regex("""^mcm|^mtv|mezzo|^melody|music|musique|^trace|nrjhits|^rfm|cstarhits""") to MUSIC,
        Regex("""sport|equidia|automoto|^golf""") to MORE_SPORT,
        Regex("""meteo|figaro|news""") to NEWS + LATER,
        Regex("""^cine|cinema$""") to CINEMA + LATER
    )
    private val GENERAL = Regex("""general|france|\btnt\b|\bfr\b""")

    /** A country mark with a sign behind it, as in "FR \u2605 TF1"; [LiveBundleLogic.baseName] knows only "FR:", "[FR]" and "FR -". */
    private val MARK = Regex("""^\s*[A-Za-z]{2,3}\s*[^\p{L}0-9\s+&'./-]+\s*(?=\S)""")
    /** Remark of the provider behind the name, as in "CANAL+ SPORT {BK}". */
    private val REMARK = Regex("""\{[^}]*\}""")

    /** [title] without the country mark. "LCI \u25C9 HD" keeps its name: three letters that are a channel are no country. */
    internal fun unmark(title: String): String {
        val m = MARK.find(title) ?: return title
        return if (m.value.filter { it.isLetter() }.lowercase() in NUMBER) title else title.substring(m.range.last + 1)
    }

    internal fun nameOf(title: String): String =
        LiveBundleLogic.baseName(unmark(if (title.indexOf('{') < 0) title else REMARK.replace(title, " ")))

    /** Place that the name alone decides, or null. */
    private fun named(name: String, title: String): Int? {
        NUMBER[name]?.let { return it }
        if (name.startsWith("canal") && IS_CANAL.containsMatchIn(title)) {
            val rest = name.removePrefix("canal").removePrefix("plus")
            val i = CANAL_NAMES.indexOf(rest)
            if (i >= 0) return CANAL + i
            CANAL_LIVE.find(rest)?.let { return EVENTS + it.groupValues[1].toInt() }
            return if (rest.startsWith("boxoffice")) ROUND_CLOCK else CANAL + 100
        }
        BEIN_NAME.find(name)?.let { return BEIN + (if (it.groupValues[1].isEmpty()) 0 else 100) + (it.groupValues[2].toIntOrNull() ?: 0) }
        LIGUE1_NAME.find(name)?.let { return LIGUE1 + (it.groupValues[1].toIntOrNull() ?: 0) }
        if (EVENT_ONLY.containsMatchIn(title)) return EVENTS + LATER
        when (name) {
            "rmcsport1" -> return SPORT + 1
            "rmcsport2" -> return SPORT + 2
            "eurosport1" -> return SPORT + 100
            "eurosport2" -> return SPORT + 101
        }
        if (name.startsWith("rmcsport") || name == "rmctalksport") return SPORT + 50
        if (name.startsWith("lequipelive") || name.startsWith("elequipelive")) return SPORT + 200
        if (name.startsWith("dazn")) {
            val n = DAZN_NAME.find(name)?.groupValues?.get(1)?.toInt()
            return when {
                n != null -> if (n <= 2) DAZN + n else EVENTS + 100 + n
                name.startsWith("daznlaliga") -> DAZN + 200
                name.startsWith("daznseriea") -> DAZN + 201
                else -> DAZN + 202
            }
        }
        SHOW_NAMES.indexOf(name).let { if (it >= 0) return SHOWS + it }
        CINE_NAMES.indexOf(name).let { if (it >= 0) return CINEMA + it }
        NEWS_NAMES.indexOf(name).let { if (it >= 0) return NEWS + it }
        return if (REGION_NAME.containsMatchIn(name)) REGIONS else null
    }

    private fun category(group: String): Int? {
        val g = LiveBundleLogic.plain(group.lowercase())
        return CATEGORIES.firstOrNull { it.first.containsMatchIn(g) }?.second
    }

    private fun guess(name: String, group: String): Int =
        HINTS.firstOrNull { it.first.containsMatchIn(name) }?.second
            ?: if (GENERAL.containsMatchIn(group.lowercase())) SHOWS + LATER else OTHER_FRENCH

    /** Place of one French channel, without looking at its other versions. */
    fun place(title: String, group: String = ""): Int {
        val name = nameOf(title)
        return named(name, title) ?: category(group) ?: guess(name, group)
    }

    /**
     * [list] in this order; channels with the same place stay in their order, and [list] itself comes back when nothing moves. All
     * versions of a channel share one place: the name decides first, then a category with a theme, then a guess, so that the HEVC
     * version in "France HEVC" does not pull a documentary channel out of its theme.
     */
    fun <T> sort(list: List<T>, lang: (T) -> String, title: (T) -> String, group: (T) -> String): List<T> {
        val at = places(list, lang, title, group)
        if ((1 until at.size).none { at[it] < at[it - 1] }) return list
        return list.indices.sortedBy { at[it] }.map { list[it] }
    }

    /** The place of every channel of [list]. */
    internal fun <T> places(list: List<T>, lang: (T) -> String, title: (T) -> String, group: (T) -> String): IntArray {
        val groups = HashMap<String, Int?>()
        val names = arrayOfNulls<String>(list.size)
        val best = HashMap<String, Int>()   // name -> strength * STEP + place, the lowest counts
        for (i in list.indices) {
            val x = list[i]
            if (lang(x) != "fr") continue
            val t = title(x)
            val g = group(x)
            val name = nameOf(t).ifEmpty { t }
            names[i] = name
            val known = best[name]
            if (known != null && known < STEP) continue
            val own = named(name, t)
            val cat = if (own != null) null else groups.getOrPut(g) { category(g) }
            val v = own ?: cat?.let { STEP + it } ?: (2 * STEP + guess(name, g))
            if (known == null || v < known) best[name] = v
        }
        return IntArray(list.size) { i -> names[i]?.let { best.getValue(it) % STEP } ?: REST }
    }

    private const val STEP = 100_000

    fun active(pref: List<String>): Boolean = "fr" in pref
}

/** T-717: the sorted lists of the last screens, by list object; T-719: with their channel numbers. */
internal object TntOrder {
    private val cache = LastResults<ChannelNumberLogic.Result<Item>>(max = 3)

    /** French is one of the viewer's languages: Live TV works like a set-top box (T-719). */
    fun active(): Boolean = TntOrderLogic.active(LangVersions.pref())

    private fun on(list: List<Item>) = list.size > 1 && active()

    private fun result(list: List<Item>) = cache.get(list) { ChannelNumberLogic.assign(list, { it.lang }, { it.title }, { it.group }) }

    fun get(list: List<Item>): List<Item> = if (!on(list)) list else result(list).list

    /** The result when it is known (or nothing is to be sorted), else null: safe while composing. */
    fun peek(list: List<Item>): List<Item>? = if (!on(list)) list else cache.peek(list)?.list

    /** T-719: the channel numbers of [list], or null when there are none. Off the main thread. */
    fun numbers(list: List<Item>): ChannelNumberLogic.Numbers<Item>? = if (!on(list)) null else result(list).numbers

    fun clear() = cache.clear()
}
