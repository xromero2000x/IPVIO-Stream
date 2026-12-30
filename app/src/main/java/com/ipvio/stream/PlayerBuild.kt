package com.ipvio.stream

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import java.io.File

/**
 * T-342b (b2): the main player with the objects that belong to it. Built by [buildMainPlayer].
 * [loadControl] is told per stream whether it is on demand, [tsSplice] whether it is a live channel (both by `PlayerScreen`).
 */
class BuiltPlayer(
    val player: ExoPlayer,
    val loadControl: OnDemandLoadControl,
    val tsSplice: TsSpliceSwitch,
    /** T-342b (b3, b4): the track selection of the fresh player, to take preview mode off and to reset a kept player. */
    val baseTrackParams: TrackSelectionParameters,
    /** T-342b (b4): what the player read when it was built ([PlayerHandoverLogic.signature]). */
    val signature: String,
    /** T-646: what the connections of this player have brought (stall watchdog, diagnostics). */
    val traffic: TransferCount = TransferCount(),
    /** T-648: waits when the provider refuses another connection of the playing movie or episode. */
    val gate: ConnectionGate = ConnectionGate(),
    /** T-677: which decoder the picture takes. */
    val videoDecoders: VideoDecoderSwitch = VideoDecoderSwitch(),
    /** T-706: the rate of a movie, found while it loads. */
    val filmRate: FilmRateSwitch = FilmRateSwitch(android.os.SystemClock::elapsedRealtime),
    /** T-342b: `new`, `handover` or `kept` ([PlayerHandoverLogic]); written into the timing line. */
    val path: String = PlayerHandoverLogic.PATH_NEW,
    /** T-721: what a movie or an episode loads ahead on the storage, and how much of it is waited for. */
    val reserve: FilmReserve<DataSpec>? = null,
    val patience: FilmPatience? = null,
    /** T-722: the channel that is connected anew behind the picture. */
    val line: LiveLine = LiveLine(),
    /** T-723: whether the sound can run a little slower. */
    val sound: LiveSound = LiveSound()
) {
    fun withPath(p: String) = BuiltPlayer(player, loadControl, tsSplice, baseTrackParams, signature, traffic, gate, videoDecoders, filmRate, p, reserve, patience, line, sound)
}

/**
 * T-342b (b2): moved here from `PlayerScreen` without a change (same builder calls, same order, same settings), so that one
 * function builds the main player. A later step can then build the same player for another screen.
 */
@OptIn(UnstableApi::class)
fun buildMainPlayer(ctx: Context): BuiltPlayer {
    PlaybackPrefs.init(ctx)   // T-379f: frame rate mode
    // T-269: told per stream whether it is on demand (movie, episode, catch-up), see OnDemandLoadControl
    val loadControl = Mem.loadControl(ctx)
    // T-268: told per stream whether it is a live channel; the TS extractor keeps live sample times continuous only then
    val tsSplice = TsSpliceSwitch()
    // Own HTTP settings: follows redirects even from http to https (many IPTV servers do that)
    // and gives up after 10 s connect time or 15 s read time instead of waiting forever.
    // T-664: DTS sound in the TS file of a movie. In a channel the same number stands for subtitles and signals, so it stays off there.
    val files = DefaultExtractorsFactory()
    val dtsInTs = { files.setTsExtractorFlags(if (tsSplice.title) DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS else 0); Unit }
    val filmRate = FilmRateSwitch(android.os.SystemClock::elapsedRealtime)
    loadControl.hold = filmRate::holding   // T-706
    val traffic = TransferCount()
    val gate = ConnectionGate()
    val plainHttp = DefaultHttpDataSource.Factory()
        .setTransferListener(PlayerTransfer(traffic))   // T-646
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(10_000)
        .setReadTimeoutMs(15_000)
    // T-235 (#104, #108): each request carries its playlist's User-Agent instead of the Android default (PlayerUaHttp)
    // T-379a: the playlist's own headers for the stream of this player (set by openStream)
    val headerHolder = StreamHeaderHolder()
    val http = PlayerUaHttp.wrap(ctx, { GateDataSource(plainHttp.createDataSource(), gate) }, headerHolder)   // T-648
    // T-721: a movie or an episode is read from what one connection loads ahead on the storage
    val net = HostFailover.DataSourceWrapper.Factory(DefaultDataSource.Factory(ctx, http))
    val app = ctx.applicationContext
    val reserve = FilmReserve<DataSpec>({ File(app.cacheDir, "filmreserve") }, { it.usableSpace.takeIf { b -> b > 0L } ?: app.cacheDir.usableSpace }, { SourceLine(net.createDataSource()) }, Diag::note, android.os.SystemClock::elapsedRealtime)
    val patience = FilmPatience(reserve::state, android.os.SystemClock::elapsedRealtime)
    loadControl.reserve(patience)
    // T-722: a channel gets its next connection behind the picture; [TsSpliceExtractor] leaves out what never came
    val line = LiveLine(Diag::note)
    val sound = LiveSound()   // T-723
    loadControl.late = line::late
    line.hole = { tsSplice.holesUs += it }
    // W-005/W-007: renderers wrapped for the subtitle and audio delay (no change while both are 0)
    val videoDecoders = VideoDecoderSwitch()   // T-677
    val player = ExoPlayer.Builder(ctx, PlayerSync.wrap(SoftAudio.factory(ctx, videoDecoders, sound)))
        .setLoadControl(loadControl)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        // "tap://" = live buffer on the device (rewind, recording), everything else as before
        .setMediaSourceFactory(
            // T-152: HLS whose live channels have no IDR frames (open GOP) only starts with non-IDR keyframes allowed
            NonIdrHlsMediaSourceFactory(
                TapAwareDataSource.Factory(DownloadStore.playbackFactory(ctx) { ReserveDataSource(LiveDataSource(net::createDataSource, line) { tsSplice.holesUs = 0L }, reserve) }),
                // MKV files without a Cues index stay seekable (#10, see CuelessMkvExtractor)
                // T-653: AVI files with a wrong header about their index (see AviIndexExtractor)
                // T-268: live MPEG-TS keeps its sample times continuous when the provider's clock jumps (see TsSpliceExtractor)
                { dsf -> DefaultMediaSourceFactory(ctx, FilmRateExtractor.Factory(TsSpliceExtractor.Factory(AviIndexExtractor.Factory(CuelessMkvExtractor.Factory(files)), tsSplice, dtsInTs), filmRate)).setDataSourceFactory(dsf) },
                // Short network hiccups are retried inside the player (several times) instead of ending in an error
                IptvLoadErrorPolicy { tsSplice.on }
            )
        )
        .build()
        .also {
            // Frame rate: only switch if the TV can do it seamlessly (no flashing); can be turned off under Settings > Player
            // T-379f: in "Always" the app asks the display itself (FrameRateProbe / DisplayRate), so Media3's seamless-only switch stays off
            it.videoChangeFrameRateStrategy = if (FrameRateModeLogic.media3Seamless(FrameRateModeLogic.now())) C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS else C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF
        }
    StreamHeaders.bind(player, headerHolder)
    ChannelOpenPerf.watch(player)   // T-342b (b1): test builds only
    player.addAnalyticsListener(sound)
    player.addListener(object : androidx.media3.common.Player.Listener { override fun onPlaybackStateChanged(state: Int) { if (state == androidx.media3.common.Player.STATE_READY) line.playing() } })   // T-722
    PlaybackSummary.attach(player)   // T-379d: quality line per playback and summary in the report
    return BuiltPlayer(player, loadControl, tsSplice, player.trackSelectionParameters, PlayerHandover.signature(ctx), traffic, gate, videoDecoders, filmRate, reserve = reserve, patience = patience, line = line, sound = sound)
}
