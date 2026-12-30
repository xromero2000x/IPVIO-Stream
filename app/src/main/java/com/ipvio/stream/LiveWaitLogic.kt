package com.ipvio.stream

/**
 * T-667: a channel that fills its reserve again after a gap. A live server sends in real time, so 5 seconds of reserve take 5 seconds. Before, the
 * stall watchdog looked only at the clock and reconnected after 10 to 15 seconds, although data was arriving: everything received was thrown away and
 * the wait began again. Asked at every look of the watchdog. Pure logic, covered by LiveWaitLogicTest. Main thread only.
 */
class LiveRefill {
    private var since = -1L
    private var last = -1L

    /** A new connection starts: its reserve has its own time. */
    fun restart() { since = -1L; last = -1L }

    /** [waiting]: the channel buffers; [aheadMs]: what is loaded beyond the picture. true = it grows, so the connection is left alone. */
    fun grows(now: Long, waiting: Boolean, aheadMs: Long): Boolean {
        if (!waiting) { restart(); return false }
        if (since < 0L) since = now
        val more = last >= 0L && aheadMs - last >= MIN_GROWTH_MS
        last = aheadMs
        return more && now - since < MAX_MS
    }

    companion object {
        /** Less than this between two looks (5 seconds) is a dead line. */
        const val MIN_GROWTH_MS = 500L
        /** After this time a new connection is better: most providers send a few seconds at once at its start. */
        const val MAX_MS = 30_000L

        /**
         * Reserve (ms) with which a channel goes on after a gap, 0 = the rule of the buffer alone. The learned level of "Automatic" adds 4 or 8 seconds for
         * movies; a channel would stand still that much longer after every gap. A buffer size the viewer chose ([mode] 1 to 3) stays as it is.
         */
        fun refillMs(mode: Int, planned: Int): Long = if (mode == 0) planned.toLong() else 0L

        /** Whether a channel that ran before goes on now. */
        fun enough(live: Boolean, rebuffering: Boolean, refillUs: Long, bufferedUs: Long, speed: Float): Boolean =
            live && rebuffering && refillUs > 0L && bufferedUs / (if (speed > 0f) speed else 1f) >= refillUs
    }
}

/**
 * T-668: when the stream of a channel opens after the viewer changed it. Name and number come at once. The old connection is closed at once too, and the
 * new one follows after a short rest: a provider with one connection counts the old one for a moment. While the viewer goes on from channel to channel the
 * rest is longer, so the channels in between open nothing. Pure logic, covered by LiveWaitLogicTest. Main thread only.
 */
class ZapCalm {
    private var last = -1L
    private var rest = 0L

    fun zapped(now: Long) {
        rest = if (last >= 0L && now - last < SERIES_MS) SERIES_REST_MS else REST_MS
        last = now
    }

    /** T-720: another version of the same channel follows: the provider may still count the connection of the version before. */
    fun version() { rest = VERSION_REST_MS }

    /** Rest before the stream that opens now; 0 = the same stream (a start, "Try again"). */
    fun take(): Long = rest.also { rest = 0L }

    companion object {
        const val REST_MS = 250L
        const val SERIES_REST_MS = 700L
        const val VERSION_REST_MS = 1_000L
        /** Two changes within this time are a series. */
        const val SERIES_MS = 1_200L
    }
}

/**
 * T-669: channels that answer but send nothing, such as "PPV" and "EVENTS" channels without an event. Before, they counted as a lost connection: up to
 * 50 attempts without a reason on screen, then the mark "Broken". Pure logic, covered by LiveWaitLogicTest.
 */
object SilentChannelLogic {
    // Mirrored Media3 error codes (PlaybackErrorCodes)
    private val UNREADABLE = setOf(PlaybackErrorCodes.PARSING_CONTAINER_MALFORMED, PlaybackErrorCodes.PARSING_MANIFEST_MALFORMED, PlaybackErrorCodes.PARSING_CONTAINER_UNSUPPORTED)

    /** An answer below this size is a page or nothing at all, no video. */
    const val MAX_BYTES = 64L * 1024
    /** Equal answers in a row until the viewer is told. */
    const val TELL_AFTER = 3
    /** After that the app still looks now and then, so an event that begins appears by itself: about 4 minutes. */
    private const val PAUSE_MS = 30_000L
    const val MAX_TRIES = 12

    /** The error [errorCode] or the refusal [status] means that the channel is not on the air now. A 404 only for an [event] channel: others are gone. */
    fun nothing(errorCode: Int, status: Int, httpCode: Int, bytes: Long, event: Boolean): Boolean =
        if (status > 0) event && (status == 404 || status == 410) else errorCode in UNREADABLE && silent(httpCode, bytes)

    /** The server accepted the connection ([httpCode]) and sent next to nothing. */
    fun silent(httpCode: Int, bytes: Long): Boolean = httpCode in 200..299 && bytes < MAX_BYTES

    /** Pause before attempt [round] + 1; -1 = no more. */
    fun pauseMs(round: Int): Long = when {
        round >= MAX_TRIES -> -1L
        round == TELL_AFTER -> 5_000L
        round == TELL_AFTER + 1 -> 10_000L
        round > TELL_AFTER -> PAUSE_MS
        else -> LiveRecoverLogic.retryDelayMs(true, round, 0)
    }

    private val EVENT = Regex("""(?iu)(?<![\p{L}\d])(ppv|events?|[ée]v[ée]nements?|live \d{1,3})(?![\p{L}\d])""")

    /** A channel that is on the air only during an event, by its name or its category. It never gets the mark "Broken". */
    fun event(title: String, group: String?): Boolean = EVENT.containsMatchIn(title) || (group != null && EVENT.containsMatchIn(group))

    fun line(httpCode: Int, bytes: Long): String = "Channel: HTTP $httpCode with $bytes bytes and no picture or sound"
}

/**
 * T-669: addresses that answered with an HLS list although nothing in the address says so. The player reads an address without an ending as one long file
 * and cannot open the list; with the kind known it opens. Kept in memory only, never written to a log: the addresses hold the login.
 */
object HlsAnswers {
    private const val MAX = 100
    private val START = "#EXTM3U".toByteArray()
    private val files = LinkedHashSet<String>()

    fun isList(b: ByteArray, off: Int, n: Int): Boolean = n >= START.size && START.indices.all { b[off + it] == START[it] }

    @Synchronized
    fun note(url: String) {
        if (HlsLogic.isHls(url)) return
        files.add(ConnectionGateLogic.fileOf(url))
        if (files.size > MAX) files.remove(files.first())
    }

    @Synchronized
    fun knows(url: String): Boolean = ConnectionGateLogic.fileOf(url).let { it.isNotEmpty() && it in files }
}
