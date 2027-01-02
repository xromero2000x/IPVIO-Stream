package com.ipvio.stream

/**
 * T-730: the provider's own information comes first, TMDB only fills what is missing. Pure logic, no Android imports.
 */
object InfoFirstLogic {
    /** How long the provider may take before TMDB is asked as well. Its answer is then asked for again later. */
    const val PROVIDER_MS = 3_000L

    /**
     * [p] = what the provider says, [t] = the TMDB entry of the title: every value of the provider stays, the gaps come from TMDB.
     * Only the poster is TMDB's: cards take the one of the playlist anyway, and this one is there when that address is dead.
     */
    fun merge(p: Meta, t: Meta): Meta = t.copy(
        poster = t.poster ?: p.poster, backdrop = p.backdrop ?: t.backdrop, overview = p.overview ?: t.overview,
        rating = p.rating ?: t.rating, year = p.year ?: t.year, genres = p.genres.ifEmpty { t.genres }, runtime = p.runtime ?: t.runtime,
        trailerKey = p.trailerKey ?: t.trailerKey, trailerLang = if (p.trailerKey != null) p.trailerLang else t.trailerLang,
    )

    /** Enough for a card, the big picture and the billboard: TMDB is not asked. An opened title also wants the cast and similar titles. */
    fun enough(p: Meta): Boolean = p.overview != null && p.backdrop != null

    /** The playlist brings a picture for the card: no search at TMDB is needed to draw it. */
    fun hasPicture(logo: String?): Boolean = logo != null && (logo.startsWith("http://", true) || logo.startsWith("https://", true))

    private val TMDB_PICTURE = Regex("""(image\.tmdb\.org/t/p/)(original|w(\d+)[^/]*)/""")

    /** A picture address of TMDB, also one that came with the playlist, at most [width] wide; smaller ones and other servers stay. */
    fun narrowed(url: String, width: Int): String {
        val m = TMDB_PICTURE.find(url) ?: return url
        if ((m.groupValues[3].toIntOrNull() ?: Int.MAX_VALUE) <= width) return url
        return url.replaceRange(m.range, m.groupValues[1] + "w$width/")
    }

    /** A provider's title that is only "Episode 5" (any language) says less than the one of TMDB. */
    private val NUMBER_ONLY = Regex("""^\p{L}*[\s.#-]*\d+$""")
    fun named(title: String?): String? = title?.takeIf { !NUMBER_ONLY.matches(it.trim()) }

    /** The provider says everything a row of the episode list shows. */
    fun complete(e: EpInfo?): Boolean = e != null && named(e.title) != null && e.plot != null && e.image != null
}
