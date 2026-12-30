package com.ipvio.stream

/** T-722: when a channel gets a new connection behind the running picture, and how long that is tried. Pure logic, covered by LiveReaderTest. */
object LiveLineLogic {
    /** Nothing for this long is a silent connection; many servers send in portions of a second or two. */
    const val SILENT_MS = 3_000L
    /** With more than this ahead there is time to wait for data that is only late: a new connection may lose it. What is left is enough to connect. */
    const val NEEDS_MS = 2_000L
    const val SILENT_MAX_MS = 10_000L
    /** An answer to a new connection may take this long. */
    const val ANSWER_MS = 8_000L
    /** After this time without data the player takes over: its messages, its longer pauses, another source. */
    const val GIVE_UP_MS = 12_000L
    /** A connection that lasted less than this does not ask again at once. */
    const val SHORT_MS = 5_000L

    /** The address read as one lasting channel, null = as before: a list of parts (HLS, DASH), an address of a portal ([portal]: valid only briefly), anything not on http. */
    fun address(url: String, live: Boolean, portal: Boolean): String? = StreamHeaderLogic.split(url).first.takeIf {
        live && !portal && it.startsWith("http", true) && !HlsLogic.isHls(it) && !DownloadLogic.isDash(it)
    }

    /** [fresh] = this connection was accepted and has sent nothing yet: the server itself may be stuck, asking again and again does not help. */
    fun silent(quietMs: Long, aheadMs: Long, fresh: Boolean = false): Boolean = quietMs >= (if (fresh) ANSWER_MS else SILENT_MS) && (aheadMs <= NEEDS_MS || quietMs >= SILENT_MAX_MS)

    /** Pause before try [n] (0 = first). A provider with one connection needs a moment to see that the old one has ended; refusals must not come too fast (T-668). */
    fun pauseMs(n: Int, limit: Boolean, lastedMs: Long): Long = when {
        n == 0 -> if (lastedMs < SHORT_MS) 1_000L else 50L
        limit -> longArrayOf(500, 1_000, 1_000, 1_500, 1_500, 2_000)[(n - 1).coerceAtMost(5)]
        else -> longArrayOf(300, 500, 1_000, 1_000, 2_000)[(n - 1).coerceAtMost(4)]
    }

    /** A picture that stopped and got its new connection goes on with the reserve of a start, as a channel that is opened anew; so long after the connection. */
    const val LATE_MS = 15_000L

    fun line(n: Int, why: String, tookMs: Long): String = "Live: new connection behind the picture ($n), $why, %.1f s".format(java.util.Locale.ROOT, tookMs / 1000.0)
    fun gaveUp(why: String): String = "Live: no new connection behind the picture, $why"
}
