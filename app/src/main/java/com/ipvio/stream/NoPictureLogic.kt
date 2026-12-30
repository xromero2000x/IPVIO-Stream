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

    /**
     * T-663: the smaller version for a picture of [rank] that is too heavy, or null: the same language, not [tried], never as large or larger. A version
     * without a stated size counts only next to one that states Full HD or 4K. Within [cap] first, then the best picture, AVI last.
     */
    fun lighter(alts: List<Variant>, url: String, tried: Set<String>, rank: Int, cap: Int): Variant? {
        val cur = alts.firstOrNull { it.url == url } ?: return null
        return alts.filter {
            it.url != url && it.url !in tried && it.lang == cur.lang && QualityLogic.rank(it.quality) < rank && (it.quality != null || QualityLogic.rank(cur.quality) >= 3)
        }.sortedWith(compareBy({ QualityLogic.rank(it.quality) > cap }, { -QualityLogic.rank(it.quality) }, { ending(it.url) == "avi" })).firstOrNull()
    }

    /** T-663: the size of a picture as a rank of [QualityLogic]: the larger one of the [label] of the list and the real picture (0 = unknown). */
    fun rank(label: String?, width: Int, height: Int): Int = maxOf(QualityLogic.rank(label), if (height > 0) QualityLogic.rank(qualityName(maxOf(height, width * 9 / 16))) else 1)

    /** T-663: a picture with 10 bit or more per colour, from its codec string or its [depth] (0 or less = unknown). */
    fun tenBit(codecs: String?, depth: Int): Boolean {
        if (depth > 8) return true
        val p = codecs?.lowercase()?.substringBefore(',')?.trim()?.split('.') ?: return false
        return when (p[0]) {
            "avc1", "avc3" -> p.getOrNull(1)?.take(2) in setOf("6e", "7a", "f4")
            "hvc1", "hev1" -> p.getOrNull(1) == "2"
            "vp09" -> p.getOrNull(1) == "02" || p.getOrNull(1) == "03"
            "av01" -> (p.getOrNull(3)?.toIntOrNull() ?: 0) > 8
            else -> false
        }
    }

    /** T-663: enough of the film is here to show a picture: [aheadMs] loaded, or nothing more is being loaded. T-666: a channel arrives in real time only. */
    fun enough(aheadMs: Long, loading: Boolean, channel: Boolean = false): Boolean = aheadMs >= (if (channel) 2_000 else 5_000) || (!loading && aheadMs >= 500)

    fun hangLine(mime: String?, width: Int, height: Int, what: String): String =
        "Picture: the decoder shows nothing (" + format(mime).ifEmpty { "unknown" } + (if (width > 0) " ${width}x$height" else "") + "), " + what

    fun deepLine(mime: String?, codecs: String?, other: Boolean): String =
        "Picture: 10 bit, not named by the decoder (" + format(mime) + " " + codecs.orEmpty().take(24) + ")" + (if (other) ", another version is played" else "")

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
            "wmv" in m -> "WMV"
            "msmpeg4" in m -> "MPEG-4 V1"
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

    fun slowLine(mime: String?, shown: Int, seconds: Int, other: Boolean = false): String = "Picture: too slow, $shown pictures in $seconds s (" + format(mime).ifEmpty { "unknown" } + ")" +
        (if (other) ", a smaller version is played" else "")
}

/**
 * T-654: titles whose kind of file showed no picture here, until the app is closed: the next episode takes its other version at once.
 * T-663: also the stated quality, and the versions that were too heavy with the rank of their picture.
 */
class PictureMemory {
    private val bad = LinkedHashSet<String>()
    private val heavy = LinkedHashMap<String, Int>()
    private val told = LinkedHashSet<String>()
    private val instead = LinkedHashMap<String, String>()
    private fun key(id: String, url: String, quality: String?) = id + "|" + NoPictureLogic.ending(url) + "|" + quality.orEmpty()
    @Synchronized fun failed(id: String, url: String, quality: String? = null) { bad += key(id, url, quality); if (bad.size > 200) bad.remove(bad.first()) }
    @Synchronized fun knows(id: String, url: String, quality: String? = null): Boolean = key(id, url, quality) in bad
    @Synchronized fun tooHeavy(id: String, quality: String?, rank: Int) { heavy[id + "|" + quality.orEmpty()] = rank; if (heavy.size > 200) heavy.remove(heavy.keys.first()) }
    /** The rank of the picture that was too heavy, or null. */
    @Synchronized fun heavyRank(id: String, quality: String?): Int? = heavy[id + "|" + quality.orEmpty()]
    /** T-666: channel [id]: [to] is played instead of the address [url]. Never a circle. */
    @Synchronized fun playInstead(id: String, url: String, to: String) {
        var u: String? = to
        while (u != null) { if (u == url) return; u = instead[id + "|" + u] }
        instead[id + "|" + url] = to
        if (instead.size > 200) instead.remove(instead.keys.first())
    }
    /** T-666: the address to play for [url] of the channel [id], or null when it is fine. */
    @Synchronized fun insteadOf(id: String, url: String): String? {
        var u = instead[id + "|" + url] ?: return null
        while (true) u = instead[id + "|" + u] ?: return u
    }
    private var h264Trouble = 0
    /** T-694: a movie in 4K with H.264 had to give way. HEVC in 4K goes on. */
    @Synchronized fun h264GaveWay() { h264Trouble++ }
    @Synchronized fun h264Again() { h264Trouble = 0 }
    @Synchronized fun h264TooHeavy(): Boolean = h264Trouble >= LargePictureLogic.TRIES
    /** True the first time only: a series is told once. */
    @Synchronized fun tell(id: String): Boolean = told.add(id).also { if (told.size > 200) told.remove(told.first()) }

    companion object { val app = PictureMemory() }
}

/**
 * T-654: a decoder that is much too slow: the sound runs, the picture stands still most of the time. Looks at the count of shown pictures over
 * at least [WINDOW_MS] of playing without a jump or a pause. T-663: it must still be slow at the last look, because a short load of the device
 * passes. No picture at all counts only after a real film ([RAN] pictures) and when none is skipped: with the screen off they are skipped.
 * T-677: a decoder that finished nothing at the last look is not slow, it stands: [FrozenPicture] opens it anew first.
 */
class SlowPicture {
    private var at = 0L
    private var pos = 0L
    private var shown = 0
    private var skipped = 0
    private var lastAt = 0L
    private var lastShown = 0
    private var lastDropped = 0
    /** Pictures and seconds of the last window. */
    var pictures = 0; private set
    var seconds = 0; private set

    /** T-666: a new window begins (or began just now): the time for other counters to start with it. */
    var fresh = false; private set

    fun reset() { at = 0L }

    /** [fps] of the film, 0 or less = unknown. True = too slow. */
    fun look(nowMs: Long, posMs: Long, shownPictures: Int, playing: Boolean, fps: Float, skippedPictures: Int = 0, droppedPictures: Int = 0): Boolean {
        fresh = false
        if (!playing) { at = 0L; return false }
        val t = nowMs - at
        val moved = posMs - pos
        fun anew() { fresh = true; at = nowMs; pos = posMs; shown = shownPictures; skipped = skippedPictures }
        val piece = nowMs - lastAt
        val inPiece = shownPictures - lastShown
        val stands = inPiece == 0 && droppedPictures == lastDropped
        lastAt = nowMs; lastShown = shownPictures; lastDropped = droppedPictures
        if (at == 0L || shownPictures < shown || moved < t * 7 / 10 || moved > t * 13 / 10) { anew(); return false }
        if (t < WINDOW_MS) return false
        pictures = shownPictures - shown
        seconds = (t / 1000).toInt()
        val off = pictures == 0 && (shownPictures < RAN || skippedPictures > skipped)
        anew()
        val least = if (fps > 0f) minOf(8f, fps / 3) else 8f
        return !off && !stands && pictures * 1000f / t < least && inPiece * 1000f / piece.coerceAtLeast(1) < least
    }

    companion object { const val WINDOW_MS = 14_500L; const val RAN = 48 }
}

/** T-663: the film is loaded, but the decoder brings no first picture. [look] is true once after [WAIT_MS] in which it finished nothing at all. */
class HungPicture {
    private var at = 0L
    private var done = 0
    /** The first picture since the title opened or the viewer jumped is there. */
    @Volatile var shown = false

    /** T-666: the decoder has had enough data for a while and brought nothing yet: not the network. */
    val watching: Boolean get() = at != 0L

    fun reset() { at = 0L; shown = false }

    /** [waiting] = the player waits although enough is loaded; [finished] = pictures the decoder showed, skipped or dropped so far. */
    fun look(nowMs: Long, waiting: Boolean, finished: Int): Boolean {
        if (!waiting || shown) { at = 0L; return false }
        if (at == 0L || finished != done) { at = nowMs; done = finished; return false }
        if (nowMs - at < WAIT_MS) return false
        at = 0L
        return true
    }

    companion object { const val WAIT_MS = 9_500L }
}
