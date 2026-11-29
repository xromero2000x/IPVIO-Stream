package com.ipvio.stream

/**
 * #96: which automatic genre categories (Sport, Movies, ...) Live TV lists before the provider's categories
 * (pure logic, no Android). With the switch off there are none, so the provider's own categories follow "All channels".
 */
object LiveGenreLogic {
    fun visible(genreKeys: Collection<String>, hidden: Collection<String>, enabled: Boolean): List<String> =
        if (!enabled) emptyList() else genreKeys.filter { it !in hidden }

    /**
     * Rows of the Live TV start view when the genre categories are off (T-079): the provider's categories in [order]
     * (the order of the category column), without genre keys, [hidden] and adult categories, and without repeats.
     */
    fun <T> providerRows(order: List<String>, hidden: Collection<String>, groups: Map<String, List<T>>): Map<String, List<T>> {
        val hid = hidden.toHashSet()
        val out = LinkedHashMap<String, List<T>>()
        for (n in order) {
            if (n in out || n in hid || n.startsWith("GEN:") || ParentalLogic.isAdult(n, "")) continue
            groups[n]?.let { out[n] = it }
        }
        return out
    }
}
