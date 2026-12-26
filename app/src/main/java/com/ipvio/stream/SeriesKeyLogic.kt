package com.ipvio.stream

/**
 * When two playlist entries with the same cleaned series name are one series, and when they are two (T-067).
 * Pure logic, no Android, testable.
 *
 * The parser merges entries by the cleaned name. On Xtream and Stalker logins (one placeholder per provider series) that
 * merged separate provider series into one: the same name in two categories ("Dark" in "Netflix DE" and "Netflix EN"),
 * "The Office (US)" and "(UK)", "Battlestar Galactica (1978)" and "(2004)". The second one then existed only as a hidden
 * variant and was missing from its category.
 *
 * The first entry of a name keeps its old key, title and year, so its ID ("s_" + key), the user's progress and lists and
 * its stored TMDB data stay the same. Only the series split off get a new key and their year or country.
 *
 * T-638: the entries of one key can still be several shows or versions ("Charmed" and "Charmed (2018)", VF and VOSTFR). The
 * parser notes year, country and version per entry and [split] decides at the end, when all episodes are known.
 */
object SeriesKeyLogic {
    private val DIST = Regex("""[\(\[]\s*((?:19|20)\d{2}|US|UK|AU|NZ|CA)\s*[\)\]]""", RegexOption.IGNORE_CASE)
    private val YEAR = Regex("""^(?:19|20)\d{2}$""")

    /** Year or country in brackets in the original name ("(2004)", "[UK]"), upper case; null = none. */
    fun distinguisher(rawName: String): String? = DIST.find(rawName)?.groupValues?.get(1)?.uppercase()

    /** The year if [dist] is one, otherwise null. */
    fun yearOf(dist: String?): Int? = dist?.takeIf { YEAR.matches(it) }?.toInt()

    /** Placeholder of a series whose episodes are loaded on opening: one entry per provider series (Xtream or Stalker). */
    fun isPlaceholder(url: String): Boolean =
        url.endsWith("." + XtreamLogic.LAZY_EXT) || (url.startsWith("stalker://") && url.contains("/series/"))

    /**
     * Is the new entry a different series than the one already collected under the same name?
     * Only placeholders are split: each one is a whole provider series. Two of them in different categories, or with a
     * different year or country, are two series. Lists with episode lines (plain M3U) merge exactly as before: their
     * episodes may spread over season categories or carry the year of the season ("Show (2019) S03E01").
     */
    fun differs(prevGroup: String, prevDist: String?, prevPlaceholder: Boolean, group: String, dist: String?, placeholder: Boolean): Boolean {
        if (!placeholder || !prevPlaceholder) return false
        return prevGroup != group || (prevDist != null && dist != null && prevDist != dist)
    }

    const val VF = "VF"
    const val VOSTFR = "VOSTFR"
    private val VERSION = Regex("""\b(?:(VOSTFR|VOST)|VF[FQI]?)\b""")
    private val IN_BRACKETS = Regex("""[\(\[][^\)\]]*[\)\]]""")

    /** T-638: French dubbing or subtitles ([VF], [VOSTFR]) named in [text]; null = none or both. */
    private fun versionIn(text: String): String? {
        val m = VERSION.findAll(text).mapTo(HashSet()) { if (it.groupValues[1].isEmpty()) VF else VOSTFR }
        return m.singleOrNull()
    }

    /** T-638: version of a category, from any word of its name ("FR | ANIME [VF]"). */
    fun versionOfGroup(group: String): String? = if (group.indexOf('V') < 0) null else versionIn(group)

    /** T-638: version in the brackets of a series name; a bare word stays part of the name, as it always was. */
    fun versionOfName(rawName: String): String? {
        if (rawName.indexOf('V') < 0 || (rawName.indexOf('(') < 0 && rawName.indexOf('[') < 0)) return null
        return versionIn(IN_BRACKETS.findAll(rawName).joinToString(" ") { it.value })
    }

    /** T-638: entries of one key with the same year or country [dist] and version [ver]; [episodes] = season and number of each. */
    class Part(val dist: String?, val ver: String?, val episodes: Set<Int>)

    /** T-638: one series after [split]: the numbers of its parts, what is added to the key, and what tells it apart. */
    class Cluster(val parts: List<Int>, val suffix: String, val dist: String?, val ver: String?)

    /**
     * T-638: which [parts] of one key are series of their own.
     * - Year and country: a part is another show when it has an episode that the others have as well. Parts that only complete
     *   each other stay one series (the season's year in the name: "Show (2019) S03E01", "Show (2020) S04E01", T-067).
     * - Version: subtitled entries (VOSTFR) are never mixed with other ones; dubbed (VF) and unmarked ones only when no episode is
     *   in both.
     * The part without a year, country or version keeps the key; without one, the lowest year and VOSTFR (what played before).
     * The result does not depend on the order of the list.
     */
    fun split(parts: List<Part>): List<Cluster> {
        class Show(val dist: String?, val parts: MutableList<Int>, val episodes: HashSet<Int>)
        val shows = ArrayList<Show>()
        for (d in parts.map { it.dist }.distinct().sortedWith(compareBy(nullsFirst()) { it })) {
            val own = parts.indices.filter { parts[it].dist == d }
            val eps = own.flatMapTo(HashSet()) { parts[it].episodes }
            val hit = shows.firstOrNull { s -> eps.none { it in s.episodes } }
            if (hit == null) shows.add(Show(d, own.toMutableList(), eps)) else { hit.parts.addAll(own); hit.episodes.addAll(eps) }
        }
        val out = ArrayList<Cluster>()
        for ((n, s) in shows.withIndex()) {
            val dist = if (n == 0) null else s.dist
            val key = if (dist == null) "" else "~" + dist.lowercase()
            val vers = s.parts.map { parts[it].ver }.toSet()
            fun of(v: String?) = s.parts.filter { parts[it].ver == v }.flatMapTo(HashSet()) { parts[it].episodes }
            if (vers.size == 1 || (VOSTFR !in vers && of(null).let { plain -> of(VF).none { it in plain } })) { out.add(Cluster(s.parts.sorted(), key, dist, null)); continue }
            val keeps = if (null in vers) null else VOSTFR
            for (v in vers.sortedByDescending { it == keeps })
                out.add(Cluster(s.parts.filter { parts[it].ver == v }.sorted(), if (v == keeps) key else key + "~" + v!!.lowercase(), dist, v))
        }
        return out
    }

    /** Key for a series that differs from the first one of its name; letters, digits and "~" only besides the name. */
    fun altKey(base: String, group: String, dist: String?, byGroup: Boolean): String {
        val sb = StringBuilder(base)
        if (dist != null) sb.append('~').append(dist.lowercase())
        if (byGroup) sb.append("~g").append(Integer.toHexString(group.lowercase().hashCode()))
        return sb.toString()
    }
}
