package com.ipvio.stream

import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator

/**
 * T-269: wraps the [DefaultLoadControl] of [Mem.loadControl]. For movies, episodes and catch-up shows playback resumes after
 * a seek only with [VodBufferLogic.AFTER_SEEK_US] buffered and after a rebuffer with [VodBufferLogic.AFTER_REBUFFER_US]
 * (playout time, so scaled by the playback speed), but never waits beyond the byte budget. Everything else is the delegate's.
 *
 * Idea and structure from VesperTV's OnDemandLoadControl. Ported from VesperTV
 * third_party/video_player_android/android/src/main/java/io/flutter/plugins/videoplayer/OnDemandLoadControl.java (GPL-3.0-only).
 * Not taken over: the live reserve and the larger movie byte cap of that class.
 *
 * The load control is built before the stream is known, so the player screen tells it with [setOnDemand] whenever it opens a
 * stream. The first start of a stream keeps the short start threshold; only seeks and rebuffers after it need the reserve.
 *
 * @param maxBufferUs playout time the delegate keeps loading for (its maximum buffer), upper bound of the reserve.
 * @param byteLimit byte limit given to the delegate, or -1 when it has none.
 * @param minBufferUs T-379e: the delegate's minimum buffer (playout time); 0 = no byte limit raise.
 * @param maxHeapBytes T-379e: the Java heap limit, caps the raise ([BufferTuneLogic.heapCap]).
 */
@OptIn(UnstableApi::class)
class OnDemandLoadControl(
    private val delegate: DefaultLoadControl,
    private val maxBufferUs: Long,
    private val byteLimit: Int,
    private val minBufferUs: Long = 0L,
    private val maxHeapBytes: Long = 0L,
    /** T-647: start and refill thresholds of [delegate] in ms, only to say how far a wait is. */
    private val startMs: Long = 0L,
    private val refillMs: Long = 0L,
    /** T-667: reserve with which a live channel goes on after a gap ([LiveRefill.refillMs]), 0 = the rule of [delegate] alone. */
    private val liveRefillMs: Long = 0L
) : LoadControl {
    @Volatile private var lastPlayer: PlayerId? = null
    private val period = Timeline.Period()

    /** T-706: true while a movie waits with its start for the display ([FilmRateSwitch.holding], ends by itself). */
    var hold: (Long) -> Boolean = { false }
    /** T-722: a stopped channel has got its new connection ([LiveLine.late]). */
    @Volatile var late: () -> Boolean = { false }

    /** T-721: how much of a movie or an episode is waited for, memory and storage together; null = another kind of stream. */
    @Volatile var patience: FilmPatience? = null
        private set
    private var films: FilmPatience? = null
    /** T-721: the reserve on the storage belongs to this player. */
    fun reserve(p: FilmPatience) { films = p }

    /** T-647: how far the buffer is that a movie or an episode waits for ([LoadSignLogic.fill]); asked by the loading sign. */
    fun waitPercent(wait: LoadSignLogic.Wait, aheadMs: Long): Int? {
        val need = when (wait) {
            LoadSignLogic.Wait.START -> startMs
            LoadSignLogic.Wait.JUMP -> maxOf(startMs, VodBufferLogic.reserveUs(true, true, true, false, maxBufferUs) / 1000)
            LoadSignLogic.Wait.REFILL -> maxOf(refillMs, VodBufferLogic.reserveUs(true, true, true, true, maxBufferUs) / 1000)
        }
        val held = lastPlayer?.let { p -> runCatching { delegate.getAllocator(p).totalBytesAllocated.toLong() }.getOrDefault(0L) } ?: 0L
        patience?.let { return it.percent(wait, aheadMs, held.toDouble() / VodBufferLogic.byteCap(byteLimit)) }
        return LoadSignLogic.fill(aheadMs, need, held, VodBufferLogic.byteCap(byteLimit))
    }

    /** T-379e: bitrate the selected audio and video tracks announce (0 = none); set per stream by [onTracksSelected]. */
    @Volatile private var announcedBps = 0L
    @Volatile private var raiseNoted = false

    /** Written by the main thread, read by the playback thread. */
    @Volatile private var onDemand = false

    /**
     * Period id of the stream that has started playing, null until the first start. R-01: `onPrepared` is not called when a
     * new stream is opened on a player that is not idle (Media3 `ExoPlayerImpl.prepare` returns early), so "started" is
     * decided per media period, see [VodBufferLogic.startedFor].
     */
    @Volatile private var startedUid: Any? = null

    /** T-342b (b3): preview mode (Home preview built like the main player): loading stops at [previewMaxUs] or [previewMaxBytes]. */
    @Volatile private var preview = false
    @Volatile private var previewMaxUs = 0L
    @Volatile private var previewMaxBytes = 0L

    fun setPreview(on: Boolean, maxUs: Long, maxBytes: Long) {
        previewMaxUs = maxUs
        previewMaxBytes = maxBytes
        preview = on
    }

    /** Movie, episode or catch-up show (true) or live channel (false). Set before the stream is opened. */
    fun setOnDemand(on: Boolean, film: Boolean = false) {
        onDemand = on
        patience = if (film) films?.also { it.opened() } else null
    }

    override fun onPrepared(playerId: PlayerId) {
        startedUid = null; lastPlayer = playerId
        delegate.onPrepared(playerId)
    }

    // Kotlin's "by" does not forward the default methods of a Java interface, so every method DefaultLoadControl
    // implements is passed on by hand (a missed one would fall back to the interface default, which throws or answers false).
    override fun onTracksSelected(parameters: LoadControl.Parameters, trackGroups: TrackGroupArray, trackSelections: Array<ExoTrackSelection?>) {
        // T-379e: a new stream selects its tracks: its announced bitrate replaces the old one
        announcedBps = BufferTuneLogic.announcedBps(
            trackSelections.filterNotNull().map { it.selectedFormat }
                .filter { MimeTypes.isVideo(it.sampleMimeType) || MimeTypes.isAudio(it.sampleMimeType) }.map { it.bitrate }
        )
        raiseNoted = false
        delegate.onTracksSelected(parameters, trackGroups, trackSelections)
    }

    override fun onStopped(playerId: PlayerId) = delegate.onStopped(playerId)

    override fun onReleased(playerId: PlayerId) = delegate.onReleased(playerId)

    override fun getAllocator(playerId: PlayerId): Allocator = delegate.getAllocator(playerId)

    override fun getBackBufferDurationUs(playerId: PlayerId): Long = delegate.getBackBufferDurationUs(playerId)

    override fun retainBackBufferFromKeyframe(playerId: PlayerId): Boolean = delegate.retainBackBufferFromKeyframe(playerId)

    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        if (preview && PlayerHandoverLogic.previewStopsLoading(
                parameters.bufferedDurationUs, delegate.getAllocator(parameters.playerId).totalBytesAllocated.toLong(), previewMaxUs, previewMaxBytes
            )
        ) return false
        // T-721: a movie loads on without a rest until the memory for it is full
        val load = delegate.shouldContinueLoading(parameters) || (patience != null && parameters.bufferedDurationUs < maxBufferUs &&
            delegate.getAllocator(parameters.playerId).totalBytesAllocated < VodBufferLogic.byteCap(byteLimit))
        if (load || preview || minBufferUs <= 0L || byteLimit <= 0) return load
        // T-379e: the delegate stopped at its byte limit; a high bitrate stream may not have its minimum seconds yet, so loading goes on up to the raised limit
        val allocated = delegate.getAllocator(parameters.playerId).totalBytesAllocated.toLong()
        val bps = BufferTuneLogic.bitrateBps(announcedBps, BufferTuneLogic.measuredBps(allocated, parameters.bufferedDurationUs))
        val limit = BufferTuneLogic.limit(byteLimit, minBufferUs, bps, maxHeapBytes)
        val go = BufferTuneLogic.keepLoading(false, parameters.bufferedDurationUs, minBufferUs, allocated, limit)
        if (go && !raiseNoted && limit > byteLimit) { raiseNoted = true; Diag.note(BufferTuneLogic.line(limit, bps)) }
        return go
    }

    override fun shouldContinuePreloading(playerId: PlayerId, timeline: Timeline, mediaPeriodId: MediaPeriodId, bufferedDurationUs: Long): Boolean =
        delegate.shouldContinuePreloading(playerId, timeline, mediaPeriodId, bufferedDurationUs)

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean {
        if (hold(parameters.bufferedDurationUs)) return false
        val uid = parameters.mediaPeriodId.periodUid
        val started = VodBufferLogic.startedFor(startedUid, uid)
        val p = patience
        if (p != null && parameters.playWhenReady) {
            val wait = if (parameters.rebuffering) LoadSignLogic.Wait.REFILL else if (started) LoadSignLogic.Wait.JUMP else LoadSignLogic.Wait.START
            if (!parameters.timeline.isEmpty) {
                val whole = parameters.timeline.getPeriodByUid(uid, period).durationUs
                p.place(parameters.playbackPositionUs / 1000, if (whole > 0L) whole / 1000 else 0L)   // not known: a negative number
            }
            if (parameters.rebuffering) p.stopped(parameters.lastRebufferRealtimeMs)
            val held = delegate.getAllocator(parameters.playerId).totalBytesAllocated.toLong()
            val inMemory = (parameters.bufferedDurationUs / 1000 / (if (parameters.playbackSpeed > 0f) parameters.playbackSpeed else 1f)).toLong()
            val memoryFull = held >= VodBufferLogic.byteCap(byteLimit) || parameters.bufferedDurationUs >= maxBufferUs
            val go = p.enough(wait, inMemory, memoryFull) && (inMemory >= MEMORY_MS || memoryFull || delegate.shouldStartPlayback(parameters))
            if (go) { startedUid = uid; p.plays() }
            return go
        }
        val reserve = VodBufferLogic.reserveUs(onDemand, started, parameters.playWhenReady, parameters.rebuffering, maxBufferUs)
        val allocated = if (reserve > 0L) delegate.getAllocator(parameters.playerId).totalBytesAllocated.toLong() else 0L
        val go = if (LiveRefill.enough(!onDemand && !preview, parameters.rebuffering, (if (late()) minOf(liveRefillMs, startMs) else liveRefillMs) * 1000L, parameters.bufferedDurationUs, parameters.playbackSpeed)) {
            true   // T-667
        } else if (VodBufferLogic.reserveMet(reserve, parameters.bufferedDurationUs, parameters.playbackSpeed, allocated, VodBufferLogic.byteCap(byteLimit))) {
            delegate.shouldStartPlayback(parameters)
        } else {
            // Reserve not buffered yet. Ask the delegate with an empty buffer: it only says yes then if its own byte limit is
            // reached, so a high-bitrate stream does not wait for time the small buffer cannot hold.
            delegate.shouldStartPlayback(
                LoadControl.Parameters(
                    parameters.playerId, parameters.timeline, parameters.mediaPeriodId, parameters.playbackPositionUs,
                    0L, parameters.playbackSpeed, parameters.playWhenReady, parameters.rebuffering,
                    parameters.targetLiveOffsetUs, parameters.lastRebufferRealtimeMs
                )
            )
        }
        if (go) startedUid = uid
        return go
    }

    private companion object {
        /** T-721: so much of it has to be in the memory itself; the storage follows quickly. */
        const val MEMORY_MS = 4_000L
    }
}
