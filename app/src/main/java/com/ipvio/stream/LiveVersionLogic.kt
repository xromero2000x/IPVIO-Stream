package com.ipvio.stream

/**
 * Which version of a live channel suits the device (T-665) and which one follows when its picture cannot be shown or is too heavy (T-666).
 * Pure rules (no Android), covered by LiveVersionLogicTest. Ranks are those of [LiveBundleLogic.rank]: 8K = 8, 4K = 7, Full HD = 5, HD = 4,
 * unmarked = 3, SD = 2.
 */
object LiveVersionLogic {
    const val NO_LIMIT = 8
    const val FULL_HD = 5
    const val HD = 4

    /**
     * The largest version a row of the channel list opens by itself. [pref] = setting "With several sources", [deviceMax] = [QualityLogic.deviceMax],
     * [weak] = a weak device (see [weak]). Never below Full HD unless the viewer chose it: a wrong guess would cost picture for nothing.
     */
    fun limit(pref: Int, deviceMax: Int, weak: Boolean): Int = when (pref) {
        QualityLogic.HIGHEST -> NO_LIMIT
        QualityLogic.MAX_FHD -> FULL_HD
        QualityLogic.MAX_HD -> HD
        else -> if (weak || deviceMax < 4) FULL_HD else NO_LIMIT
    }

    /** The same rule as for the live preview on Home (T-651): chosen by hand, or little memory. A box with 2 GB cannot be told from a fast one. */
    fun weak(mode: Int, tier: Int, totalMb: Long): Boolean = !DevicePerfLogic.homePreviewDefault(mode, tier, totalMb)

    /** The version for the row: the best one up to [limit]; when all are larger, the smallest of them. [sorted] = best first, not empty. */
    fun pick(sorted: List<Item>, limit: Int): Item = sorted.firstOrNull { rank(it) <= limit } ?: sorted.last().let { l -> sorted.first { rank(it) == rank(l) } }

    /**
     * T-720: whether the viewer wants this very version. [picked] = taken in a menu, in the search or on the phone; [bundled] = rows stand for all versions of
     * a channel; [rank] above [limit] = no row opens it by itself. Such a version is not replaced as long as its picture runs.
     */
    fun wanted(picked: Boolean, bundled: Boolean, rank: Int, limit: Int): Boolean = picked || !bundled || rank > limit

    private fun rank(i: Item) = LiveBundleLogic.rank(i.title, i.quality)

    /** A version of the channel in the player: [Variant.label] starts with its quality and holds the name. */
    fun rank(v: Variant): Int = LiveBundleLogic.rank(v.label, v.quality)

    /** The rank of a real picture, 0 = unknown. */
    fun rankOf(width: Int, height: Int): Int = if (height <= 0) 0 else when (qualityName(maxOf(height, width * 9 / 16))) { "8K" -> 8; "4K" -> 7; "2K", "FHD" -> 5; "HD" -> 4; else -> 2 }

    private val HEVC = Regex("""(?i)(?<![\p{L}0-9])(hevc|h\.?265)(?![\p{L}0-9])""")
    /** 4K channels are HEVC in practice. */
    private fun hevc(v: Variant) = HEVC.containsMatchIn(v.label) || rank(v) >= 7

    /**
     * The smaller version for a picture that is too heavy, or null. [width] and [height] = the real picture (0 = unknown). Never as large or larger;
     * a version without a stated size counts only next to Full HD or 4K. Up to [limit] first, then the best picture.
     */
    fun lighter(same: List<Variant>, url: String, tried: Set<String>, width: Int, height: Int, limit: Int): Variant? {
        val cur = same.firstOrNull { it.url == url } ?: return null
        val r = maxOf(rank(cur), rankOf(width, height))
        return same.filter { it.url != url && it.url !in tried && rank(it) < r && (rank(it) != 3 || r >= FULL_HD) }
            .sortedWith(compareBy({ rank(it) > limit }, { -rank(it) })).firstOrNull()
    }

    /** The version to take when nothing is shown at all, or null: the other kind of picture first (H.264 instead of HEVC), then the best up to [limit]. */
    fun other(same: List<Variant>, url: String, tried: Set<String>, limit: Int): Variant? {
        val cur = same.firstOrNull { it.url == url } ?: return null
        return same.filter { it.url != url && it.url !in tried && rank(it) <= maxOf(limit, FULL_HD) }
            .sortedWith(compareBy({ hevc(it) == hevc(cur) }, { rank(it) > limit }, { -rank(it) })).firstOrNull()
    }

    /**
     * Row of the channel [me] in a list with one row per channel: its own, else the one that stands for its versions; -1 = none. Without this, Up and
     * Down on a version taken by hand started again at the top of the list.
     */
    fun rowOf(rows: List<Item>, id: String, me: Item?): Int {
        val own = rows.indexOfFirst { it.id == id }
        if (own >= 0 || me == null) return own
        val base = LiveBundleLogic.baseName(me.title)
        if (base.isEmpty()) return -1
        return rows.indexOfFirst { it.lang == me.lang && LiveBundleLogic.baseName(it.title) == base && LiveBundleLogic.qualities(me, listOf(me, it)).size == 2 }
    }
}

/**
 * T-666: whether a slow picture comes from the decoder. A channel that sends few pictures itself (a radio channel with a still) shows as few of them,
 * but never late: a decoder that cannot follow finishes its pictures too late or drops them.
 */
class LatePictures {
    private var dropped = 0
    private var offset = 0L
    private var count = 0

    /** The counters of the decoder at the start of a window. */
    fun mark(droppedNow: Int, offsetUs: Long, offsets: Int) { dropped = droppedNow; offset = offsetUs; count = offsets }

    /** Since [mark]: pictures were dropped, or came late on average. A new decoder (smaller numbers) says nothing. */
    fun late(droppedNow: Int, offsetUs: Long, offsets: Int): Boolean =
        droppedNow > dropped || (offsets > count && offsetUs - offset < 0L)
}

/** T-720: versions of channels the viewer picked, until the app is closed. Memory only: the addresses hold the login. Main thread only. */
object LivePicked {
    private const val MAX = 100
    private val urls = LinkedHashSet<String>()

    fun add(url: String) { urls.remove(url); urls.add(url); if (urls.size > MAX) urls.remove(urls.first()) }
    /** The app had to leave this version, because no picture came. */
    fun drop(url: String) { urls.remove(url) }
    operator fun contains(url: String): Boolean = url in urls
}
