package com.ipvio.stream

/**
 * T-715: titles in the viewer's languages first (audio languages, then the app language: [LangMergeLogic.pref]). The rows
 * "Recently added" on Home and the banner made of them show only these, as long as there are enough; the pages behind "Show all", the
 * categories and the search keep every language. Pure logic, no Android imports.
 */
object LangFirstLogic {
    /** The languages the row is limited to; empty = no limit, because fewer than [n] titles are in them. */
    fun limit(pref: List<String>, counts: Map<String, Int>, n: Int): Set<String> {
        val own = pref.toSet()
        return if (own.sumOf { counts[it] ?: 0 } >= n) own else emptySet()
    }

    /** [list] limited to the languages of [pref] in the same order; [list] itself when fewer than [n] titles are in them. */
    fun <T> only(list: List<T>, pref: List<String>, n: Int, lang: (T) -> String): List<T> {
        val own = pref.toSet()
        val out = list.filter { lang(it) in own }
        return if (out.size >= n) out else list
    }
}
