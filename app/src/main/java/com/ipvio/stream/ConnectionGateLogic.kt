package com.ipvio.stream

/**
 * T-648: what happens when the provider refuses the connection for another place of a movie or an episode it was sending a moment ago. Every jump
 * closes one connection and opens another; a provider that allows one per account and frees the old one late answers 401, 403, 429, 458 or 509.
 * Before, that ended the title. A restart of the player does not help: it opens two connections, the header of the file and then the place, and the
 * second one is refused again. So the pause is made where the connection is opened ([GateDataSource]), and the player keeps its header and its place.
 * Pure rules (no Android), covered by ConnectionGateLogicTest.
 */
object ConnectionGateLogic {
    /** Pauses before the new attempts, 58 seconds in all. The long one is for a provider that starts its time anew with every refused request. */
    val WAITS_MS = listOf(3_000L, 5_000L, 8_000L, 12_000L, 30_000L)
    /** The learned pause before a further connection is never longer. */
    const val MAX_GAP_MS = 30_000L
    /** T-721: a learned pause from here on is not shortened again. */
    const val LONG_GAP_MS = 20_000L
    /** A connection that lasted this long was a real one: the attempts count from the start again. */
    const val STABLE_MS = 5_000L

    fun limitStatus(code: Int): Boolean = code == 401 || code == 403 || code == 429 || code == 458 || code == 509

    /** Path and query of an address: a backup server of the playlist has another host for the same file. */
    fun fileOf(url: String): String = url.substringAfter("://", url).substringAfter('/', "")
}

/** One wait of the player as the loading sign shows it: [seconds] left; [refused]: the provider said no, otherwise the learned pause. */
data class GateWait(val seconds: Int, val refused: Boolean)

/** The state for one player. Asked by its loading threads and by the screen. */
class ConnectionGate {
    private var id: String? = null
    private var file: String? = null
    private var host: String? = null
    private var answered = false
    private var round = 0
    private var refused = false
    private var notBefore = 0L
    private var openedAt = 0L
    private var closedAt = 0L
    private var gap = 0L
    private var sleepUntil = 0L
    /** T-721: the learned pause was waited before this connection. */
    private var paused = false
    /** T-724: the last connection ended without the player: the next one is asked for at once. */
    private var ended = false

    /** All pauses are used up: the title ends with the message about the connections of the provider. */
    @get:Synchronized
    var exhausted = false
        private set

    /**
     * A title opens at [url]; [name] tells titles apart (a portal gives the same title a new address). null = the gate is off (Live TV, catch-up, a
     * server that is not the provider's). What was learned about a provider stays for its next title.
     */
    @Synchronized
    fun title(name: String?, url: String?) {
        val h = url?.substringAfter("://", "")?.substringBefore('/')?.lowercase()
        if (h != null && h != host) { host = h; gap = 0L; closedAt = 0L; ended = false }
        if (name == null || name != id) answered = false
        id = name
        file = if (name == null || url == null) null else ConnectionGateLogic.fileOf(url)
        restart()
    }

    private fun restart() { round = 0; refused = false; notBefore = 0L; exhausted = false }

    @Synchronized
    fun covers(url: String): Boolean = file != null && file == ConnectionGateLogic.fileOf(url)

    /** How long the next connection has to wait; the screen shows it until [waited]. */
    @Synchronized
    fun pauseMs(now: Long): Long {
        val w = (maxOf(notBefore, if (gap > 0L && closedAt > 0L && !ended) closedAt + gap else 0L) - now).coerceAtLeast(0L)
        sleepUntil = if (w > 0L) now + w else 0L
        if (w > 0L && !refused) paused = true
        return w
    }

    @Synchronized
    fun waited() { sleepUntil = 0L }

    /** The server refused with [status]. true = wait ([pauseMs]) and ask again, false = the error counts. */
    @Synchronized
    fun retry(status: Int, now: Long): Boolean {
        if (!ConnectionGateLogic.limitStatus(status) || !answered) return false
        if (round >= ConnectionGateLogic.WAITS_MS.size) { exhausted = true; return false }
        refused = true; paused = false
        notBefore = now + ConnectionGateLogic.WAITS_MS[round++]
        return true
    }

    /** The server sends. Returns the pause that helped (ms), 0 = nothing had been refused. */
    @Synchronized
    fun opened(now: Long): Long {
        answered = true; openedAt = now
        // T-721: it was accepted at once, so the next one waits half as long; the provider may have had another reason. A pause near the limit stays:
        // there every refused request may start the time of the provider anew
        if (!refused) {
            if (paused && gap < ConnectionGateLogic.LONG_GAP_MS) gap = (gap / 2).let { if (it < 1_000L) 0L else it }
            paused = false
            return 0L
        }
        refused = false; notBefore = 0L
        if (closedAt > 0L) gap = maxOf(gap, minOf(now - closedAt, ConnectionGateLogic.MAX_GAP_MS))
        return gap
    }

    /**
     * [byItself] = the server or the line ended it, not a jump of the viewer. T-724: then no learned pause. A film with little memory ran dry while it waited
     * for a refusal that never came; when the provider does refuse, [retry] waits.
     */
    @Synchronized
    fun closed(now: Long, byItself: Boolean = false) {
        closedAt = now; ended = byItself
        if (now - openedAt >= ConnectionGateLogic.STABLE_MS) round = 0
    }

    /** The picture is there. */
    @Synchronized
    fun ready() { if (!refused) restart() }

    @Synchronized
    fun waiting(now: Long): GateWait? =
        if (sleepUntil <= now) null else GateWait(((sleepUntil - now + 999L) / 1000L).toInt(), refused)
}

/**
 * T-648: how long nothing arrives over several jumps. Each jump gets fresh attempts of the watchdog; without this limit, somebody who jumps again
 * and again on a dead server would never get the buttons. Main thread only.
 */
class QuietLimit {
    private var since = -1L
    private var jumps = 0

    /** Data arrived, the picture is there, or the player waits on purpose. */
    fun alive(now: Long) { since = now; jumps = 0 }

    /** The viewer jumps; [gaveUp]: the buttons were already shown, this jump gets [AGAIN_MS] of its own. */
    fun jump(now: Long, gaveUp: Boolean) {
        if (since < 0L) since = now
        if (gaveUp) since = now - (LIMIT_MS - AGAIN_MS)
        jumps++
    }

    /** One wait without a jump keeps the rule of the watchdog alone. */
    fun over(now: Long): Boolean = jumps > 0 && now - since >= LIMIT_MS

    companion object {
        const val LIMIT_MS = 60_000L
        const val AGAIN_MS = 30_000L
    }
}
