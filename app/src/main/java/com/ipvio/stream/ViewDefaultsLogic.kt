package com.ipvio.stream

/**
 * T-643: what a new install, a new profile and "Reset" start with (decision of the owner of this fork). A stored choice always
 * wins. Pure logic without Android imports (JVM tests).
 */
object ViewDefaultsLogic {
    /** "Default view" of the movie and series lists: false = "Grid", true = "Cinema". */
    const val CINEMA = false
    /** "Movies and series straight to categories". */
    const val STRAIGHT_TO_CATEGORIES = true

    /** "Genre categories in Live TV" (T-644): false = only the provider's categories. */
    const val LIVE_GENRES = false

    /** Menu "Always with text". Not on a phone or tablet ([mobile]): its closed menu has the names below the icons already. */
    fun menuLabels(mobile: Boolean): Boolean = !mobile
}
