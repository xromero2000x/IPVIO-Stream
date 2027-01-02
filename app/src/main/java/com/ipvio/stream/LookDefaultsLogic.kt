package com.ipvio.stream

/**
 * T-126, T-740: which colours a start gets (no Android imports, so a JVM test can cover it). The stored choice is user data
 * (CLAUDE.md section 5): only the untouched earlier defaults move to the new ones, once.
 */
object LookDefaultsLogic {
    /** Number of "Cinema red" in `Look` (behind the custom colour, which is 12). */
    const val NEW_DEFAULT_ACCENT = 13
    /** Index of "Cinema black" (#080808) in `Look.BGS`. */
    const val NEW_DEFAULT_BG = 15
    /** Index of "IPVIO Navy", the default before T-126. */
    const val LEGACY_BG = 0
    /** Index of "Deep blue", the default from T-126 to T-740. */
    const val BLUE_BG = 4
    private const val GREEN = 0
    /** `look_ver` with the new default colours. */
    const val VERSION = 7

    fun isFreshInstall(hasAccent: Boolean, hasBg: Boolean, hasVersion: Boolean): Boolean = !hasAccent && !hasBg && !hasVersion

    fun startBg(fresh: Boolean): Int = if (fresh) NEW_DEFAULT_BG else LEGACY_BG

    /**
     * T-740: once, a profile with the earlier default colours (IPVIO green on "Deep blue" or "IPVIO Navy", standard [style]) moves to red on
     * black. Every other colour theme, background or style was chosen by hand and stays.
     */
    fun movesToCinema(accent: Int, bg: Int, style: Int): Boolean =
        accent == GREEN && style == StyleLogic.IPVIO && (bg == LEGACY_BG || bg == BLUE_BG || bg == NEW_DEFAULT_BG)
}
