package com.ipvio.stream

import java.text.Normalizer

/**
 * T-716: categories for new releases, recognised by their name ("FR ★ NOUVEAUTES 2026", "ES NUEVO", "Latest movies"). The list has no
 * release year, and "recently added" holds old movies too, so the name is the only sign. The year in the name does not count: it
 * would be wrong next year. Movies and series only. Pure logic, no Android imports.
 */
object NewReleaseLogic {
    private val WORDS = setOf(
        "new", "latest", "nouveau", "nouveaux", "nouveaute", "nouveautes", "nouvelles",
        "nuevo", "nuevos", "nueva", "nuevas", "novedad", "novedades", "estreno", "estrenos",
        "novita", "novidade", "novidades", "nieuw", "nieuwe"
    )
    /** After "new" these make a name of something else. */
    private val NOT_AFTER_NEW = setOf("zealand", "york", "orleans", "england", "wave", "age", "world")
    private val MARKS = Regex("\\p{M}+")
    private val SPLIT = Regex("[^\\p{L}]+")

    fun isNew(category: String): Boolean {
        val w = Normalizer.normalize(category, Normalizer.Form.NFKD).replace(MARKS, "").lowercase().split(SPLIT)
        return w.indices.any { w[it] in WORDS && !(w[it] == "new" && w.getOrNull(it + 1) in NOT_AFTER_NEW) }
    }

    /** Remembers the answer for each category name: a list has few names and many titles. One thread. */
    class Names {
        private val known = HashMap<String, Boolean>()
        fun isNew(category: String): Boolean = known.getOrPut(category) { NewReleaseLogic.isNew(category) }
    }

    /** Places of a title when not everything fits in memory, the last one goes first: [REST], [ENGLISH], [OWN], [OWN_NEW]. */
    const val REST = 0
    const val ENGLISH = 1
    const val OWN = 2
    const val OWN_NEW = 3

    /** The place of a title in [lang]; [own] = the viewer's languages, empty = no order by language (everything [REST]). */
    fun rank(lang: String, own: Set<String>, new: Boolean): Int = when {
        own.isEmpty() -> REST
        lang in own -> if (new) OWN_NEW else OWN
        lang == "en" -> ENGLISH
        else -> REST
    }

    /** The row on Home from [list] (newest first): the viewer's languages ([pref]); English ones follow only while places are free. */
    fun <T> row(list: List<T>, pref: List<String>, n: Int, lang: (T) -> String): List<T> {
        val own = pref.toSet()
        val by = list.groupBy { rank(lang(it), own, false) }
        return (by[OWN].orEmpty() + by[ENGLISH].orEmpty()).take(n)
    }

    /** The titles the big picture chooses from: new releases ([rel]); while there are fewer than [min], the latest additions follow. */
    fun <T> banner(rel: List<T>, added: List<T>, min: Int): List<T> = if (rel.size >= min) rel else rel + added

    /** The category behind "Show all" of the row: the one most of its titles are in. */
    fun <T> mainCategory(row: List<T>, category: (T) -> String): String? = row.groupingBy(category).eachCount().maxByOrNull { it.value }?.key
}
