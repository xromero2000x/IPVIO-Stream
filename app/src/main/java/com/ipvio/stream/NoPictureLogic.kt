package com.ipvio.stream

/**
 * T-654: a title whose picture this device cannot show. Media3 leaves such a picture out and plays the sound, without an error, so the screen stayed
 * black without a word. Pure rules (no Android), covered by NoPictureLogicTest.
 */
object NoPictureLogic {
    enum class Verdict {
        FINE,
        /** There is a picture, but no decoder for it. */
        NO_DECODER,
        /** A movie or an episode without a picture the reader knows. */
        NO_TRACK
    }

    private val SOUND_FILES = setOf("mp3", "m4a", "aac", "ac3", "flac", "ogg", "opus", "wav", "wma")

    /**
     * [pictures] = whether each picture track can be tried here (also above the stated limits of the decoder). [channel] = Live TV and catch-up: a
     * channel without a picture track is a radio channel.
     */
    fun check(pictures: List<Boolean>, channel: Boolean, url: String): Verdict = when {
        pictures.any { it } -> Verdict.FINE
        pictures.isNotEmpty() -> Verdict.NO_DECODER
        channel || ending(url) in SOUND_FILES -> Verdict.FINE
        else -> Verdict.NO_TRACK
    }

    fun ending(url: String): String = url.substringBefore('|').substringBefore('?').substringAfterLast('/').substringAfterLast('.', "").lowercase()

    /**
     * The version to take instead, or null: the same language, not [tried], within what this device shows well ([cap], a rank of [QualityLogic]).
     * Another kind of file first and AVI last, then the best picture. Other than on stutter a larger picture is allowed.
     */
    fun other(alts: List<Variant>, url: String, tried: Set<String>, cap: Int): Variant? {
        val cur = alts.firstOrNull { it.url == url }
        return alts.filter { it.url != url && it.url !in tried && it.lang == cur?.lang && QualityLogic.rank(it.quality) <= cap }
            .sortedWith(compareBy({ ending(it.url) == "avi" }, { ending(it.url) == ending(url) }, { -QualityLogic.rank(it.quality) })).firstOrNull()
    }

    fun format(mime: String?): String {
        val m = mime?.lowercase() ?: return ""
        return when {
            "avc" in m -> "H.264"
            "hevc" in m -> "HEVC"
            "dolby-vision" in m -> "Dolby Vision"
            "av01" in m -> "AV1"
            "vp9" in m -> "VP9"
            "vp8" in m -> "VP8"
            "mpeg2" in m -> "MPEG-2"
            "mp4v" in m || "divx" in m -> "MPEG-4 / DivX"
            "mp42" in m || "mp43" in m -> "DivX 3"
            "wvc1" in m || "vc1" in m -> "VC-1"
            else -> m.substringAfter('/').take(16)
        }
    }

    fun text(mime: String?, channel: Boolean): String {
        val f = format(mime)
        return (if (channel) NO_PICTURE_CHANNEL else NO_PICTURE) + (if (f.isEmpty()) "" else " ($f)")
    }

    /** Lines for Diagnostics, without a name or an address. */
    fun line(v: Verdict, mime: String?, width: Int, height: Int, other: Boolean): String =
        "Picture: " + (if (v == Verdict.NO_DECODER) "no decoder for " + format(mime) + (if (width > 0) " ${width}x$height" else "") else "no picture track found") +
            (if (other) ", another version is played" else "")

    fun slowLine(mime: String?, shown: Int, seconds: Int): String = "Picture: too slow, $shown pictures in $seconds s (" + format(mime).ifEmpty { "unknown" } + ")"
}

/** T-654: titles whose kind of file showed no picture here, until the app is closed: the next episode takes its other version at once. */
class PictureMemory {
    private val bad = LinkedHashSet<String>()
    private fun key(id: String, url: String) = id + "|" + NoPictureLogic.ending(url)
    @Synchronized fun failed(id: String, url: String) { bad += key(id, url); if (bad.size > 200) bad.remove(bad.first()) }
    @Synchronized fun knows(id: String, url: String): Boolean = key(id, url) in bad

    companion object { val app = PictureMemory() }
}

/**
 * T-654: a decoder that is much too slow: the sound runs, the picture stands still most of the time. Looks at the count of shown pictures over
 * at least [WINDOW_MS] of playing without a jump or a pause. No picture at all means that nothing asks for one (screen off), so it does not count.
 */
class SlowPicture {
    private var at = 0L
    private var pos = 0L
    private var shown = 0
    /** Pictures and seconds of the last window. */
    var pictures = 0; private set
    var seconds = 0; private set

    fun reset() { at = 0L }

    /** [fps] of the film, 0 or less = unknown. True = too slow. */
    fun look(nowMs: Long, posMs: Long, shownPictures: Int, playing: Boolean, fps: Float): Boolean {
        if (!playing) { at = 0L; return false }
        val t = nowMs - at
        val moved = posMs - pos
        if (at == 0L || shownPictures < shown || moved < t * 7 / 10 || moved > t * 13 / 10) { at = nowMs; pos = posMs; shown = shownPictures; return false }
        if (t < WINDOW_MS) return false
        pictures = shownPictures - shown
        seconds = (t / 1000).toInt()
        at = nowMs; pos = posMs; shown = shownPictures
        val least = if (fps > 0f) minOf(8f, fps / 3) else 8f
        return pictures > 0 && pictures * 1000f / t < least
    }

    companion object { const val WINDOW_MS = 9_500L }
}
