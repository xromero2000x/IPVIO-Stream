package com.ipvio.stream

/**
 * T-507: the posters beside the category list are sorted like the opened category. No Android imports, covered by
 * `CatPreviewLogicTest`.
 */
object CatPreviewLogic {
    /**
     * T-734: the posters beside the list go to the end of the category. Only a portal category that is partly in the database is
     * read in one go, newest first, up to this many.
     */
    const val PORTAL_MAX = 2_000

    /**
     * T-734: positions in [keys] whose key was there before: a film listed twice (same TMDB id) is shown once. A title without a
     * key (null) always stays. Same rule as `TopRatedLogic.collapse`.
     */
    fun repeated(keys: List<String?>): Set<Int> {
        val seen = HashSet<String>()
        return keys.indices.filterTo(HashSet()) { i -> keys[i]?.let { !seen.add(it) } ?: false }
    }

    /** T-734: [rows] without the [drop] positions, in the same order. */
    fun without(rows: IntArray, drop: Set<Int>): IntArray =
        if (drop.isEmpty()) rows else rows.filterIndexed { i, _ -> i !in drop }.toIntArray()

    /** Wait before a category that has no stored result is sorted, so holding Up or Down does not sort every category passed. */
    const val WAIT_MS = 120L

    /** Sorts that read the fetched film info (popularity, rating, year): their result can change while the app runs. */
    fun needsInfo(sort: Int): Boolean = sort in 1..5

    /**
     * A stored result made at info state [storedVer] can be shown at state [nowVer]. On the way back from a title ([restoring])
     * it is always kept, so the cursor finds the same poster at the same place.
     */
    fun usable(storedVer: Int, nowVer: Int, sort: Int, restoring: Boolean): Boolean =
        restoring || !needsInfo(sort) || storedVer == nowVer
}
