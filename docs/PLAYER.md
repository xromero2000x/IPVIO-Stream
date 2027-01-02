# Player

How playback works in the code (state of T-222, December 2026). Paths are under `app/src/main/java/com/ipvio/stream/`.
`PlayerScreen.kt` and the playlist sources are protected areas (`CLAUDE.md` section 5).

## Players

| Player | File | Purpose |
|---|---|---|
| Main player | `PlayerScreen.kt` (`PlayerScreen`) | Movies, episodes, live channels, archive (catch-up) shows, recordings |
| Home and guide preview | `LivePreview.kt` | Muted live preview (home big preview, TV guide preview); at most 720p and 4 Mbit/s, no audio track |
| Second picture | `DualView.kt` (`SecondStream`) | Picture-in-picture, split screen, multi view tiles |

## Data source chain (main player)

`DefaultHttpDataSource` (redirects across http/https, 10 s connect, 15 s read) → `DefaultDataSource` →
`HostFailover.DataSourceWrapper` (backup servers of a login) → `DownloadStore.playbackFactory` (finished downloads and
cached segments are read from the device) → `TapAwareDataSource` (`tap://` addresses of the live buffer, `LiveTimeshift.kt`)
→ `NonIdrHlsMediaSourceFactory` (HLS live channels without IDR frames) with `CuelessMkvExtractor` and the load error policy
`IptvLoadErrorPolicy` (`PlayerNet.kt`: 6 retries inside Media3 with a growing pause up to 5 s, none for final HTTP 4xx and
certificate mismatches).

### Playlist headers (T-379a)

`PlayerUaHttp.wrap` takes a `StreamHeaderHolder` per player (`StreamHeaders.bind`). `openStream` (`PlayerStream.kt`) splits the
address with `StreamHeaderLogic.split`, gives the player the clean address and puts the playlist's headers into the holder. The
`ResolvingDataSource` adds them to every request of that player (playlist, segments, keys, any host), except a playlist `Cookie`, which
goes only to the stream's own host (`StreamHeaderLogic.forRequest`); they win over the app's
User-Agent and the Stalker cookie, and a header Media3 set itself is kept. Players: main player, live preview, second picture.
`LiveTap` (OkHttp) and `MediaProbe` split the address the same way. External player, downloads (`DownloadStore.enqueue`) and the
HLS quality list of a download use the clean address and send no playlist headers (not covered). The header names, never the values,
may be shown in the report.

### 403 on third-party hosts (T-379b)

`onPlayerError` asks `StreamAccessLogic.isProviderHost` whether the stream host is a host of a shown playlist or of its backup
servers (`PlayerUaHttp.sources`). Only then does `LiveRecoverLogic.limitRetry` retry a live 401/403 quietly (4 tries, 28 s). On any
other host a 403 gets one automatic retry with a browser User-Agent (`StreamAccessLogic.BROWSER_UA`), only when the list gave no
User-Agent for the channel and only once per stream; the value is kept per host in `BrowserUa` (memory of the running session, no
storage) and `PlayerUaHttp.wrap` uses it for requests to that host. If the retry fails the value is dropped again. The final text
for a third-party 403 does not mention username or password (`playbackErrorText(..., thirdParty)`); "Connection lost - retrying"
shows only for errors without an HTTP status, otherwise "Server error (n) - retrying". Each final failed open adds one report line
(`StreamAccessLogic.reportLine`: status, playlist host yes/no, User-Agent source list/playlist/browser retry/default, header names of
the list, host only as an 8-digit tag). `LiveTap` (OkHttp) and downloads do not use the browser value.

## Buffers

- Main player: `Mem.loadControl` with the plan of the RAM tier (`Mem.bufferPlan`: tier 0 below about 1.5 GB, tier 1 below
  3 GB, tier 2 above), scaled by the buffer mode (`BufferLogic`, Settings > Player > "Network and frame rate"). The
  automatic mode raises the level after stutter and lowers it after 5 clean playbacks of 2 minutes. The byte limit grows
  with the Java heap (12 %, at most 64 MB).
- Reserve after a seek (T-269): `Mem.loadControl` returns `OnDemandLoadControl`, a wrapper around the `DefaultLoadControl`.
  `PlayerScreen` tells it per stream whether the stream is on demand (movie, episode, catch-up: `!cur.live || cur.archive != null`).
  For those streams playback resumes after a seek only with 5 s buffered and after a rebuffer with 10 s (playback time,
  scaled by the speed), capped by the byte limit (`VodBufferLogic`). Not for live, not for the first start of a stream (the
  flag is cleared on every `prepare`) and not while paused. Not taken over from the reference: its live reserve and the larger
  movie byte cap.
- Preview and second picture: `PreviewBufferLogic` (`PlayerTuningLogic.kt`). Durations are fixed; on tier 0 the byte
  limit is 4 MB (preview) and 6 MB (PiP or split), multi view tiles 4 MB everywhere. Tiers 1 and 2: preview 6 MB, PiP or
  split without an own limit. PiP and split on tier 0 fill their minimum (4 s) before the byte limit counts
  (`secondStreamTimeFirst`), so a high bitrate does not leave a 2-second cushion; the main player keeps "size first".

## Errors, retries and stalls

- Playback error (`onPlayerError`): an audio decoder error first switches the audio track. Otherwise the player retries the
  same stream up to the limit of "Automatic retries" (`PlaybackTuningLogic.errorRetries`; normal: 3 for movies and episodes,
  50 live). Live retries are quiet for the first two tries and start at once (`LiveRecoverLogic`). A retry is planned on the
  handler and runs only if the same stream still plays (T-222). After the last retry: the link may be marked as broken
  (`DeadLinks`), another source is tried (`switchSource`), or the error text shows.
- Stuck buffering (5-second tick): buffering longer than 10 s (live) or 30 s (movies) reconnects; live without limit, movies
  and episodes up to `PlaybackTuningLogic.watchdogTries` (normal 2). Movies, episodes and catch-up reconnect through
  `reconnectStalled` (T-235): Media3 ignores `prepare()` unless the player is IDLE, so a buffering player is stopped and
  prepared again at its position (`StallReconnectLogic`). A hard stall (no data at all) is caught earlier by the 15 s read
  timeout and Media3's own load retry, which continues with a Range request.
- Data still arrives (T-646, `StallDataLogic`): for movies, episodes and catch-up the 30 seconds start anew at every tick that brought 32 KB
  or more. `PlayerTransfer` (a `TransferListener` on the HTTP source of the main player) counts them in `BuiltPlayer.traffic`, also the bytes
  Media3 drops when a server answers a request for a later place with 200 and the whole file. That case shows its percentage.
- Loading sign of movies and episodes (T-647): `PlayerLoadSign` asks `LoadSign.look` once (weak device) or twice a second. The percentage is the way to
  the target on a server that cannot jump (95 of 100), otherwise the buffer against what playback waits for (`OnDemandLoadControl.waitPercent`:
  5 s after a jump, 10 s after an empty buffer, the start threshold at the first start, or a full memory). Live and catch-up keep `PlayerLoading`.
  T-652: the line is a sentence without numbers; below 1 %, without data for 5 s and when the buffer percentage stands still for 8 s the circle turns.
- Picture while loading (T-742, `LoadPicture`): until the first picture of a movie or an episode its wide picture (`PlayReq.backdrop`, from
  `MetaRepo.cached`) lies darkened over the video surface, under the loading sign. Coil reads it from its memory or disk cache only
  (`networkCachePolicy` off). `LoadPictureLogic.shows`: not for channels and catch-up, not after the first picture. Nothing in the engine knows of it.
- AVI (T-653, `AviIndexExtractor`, `AviIndexLogic`): the index stands at the end of the file. The wrapper looks at the first 64 KB; film data that reaches to the
  end of the file means no index, whatever the header says. An index that is not announced is looked for behind the film data. The mark in the header is
  corrected while Media3 reads it. Files that cannot jump: `cannotJump`, `refuseJump` and `KeptPlace` in the player (every format, movies and episodes).
- AVI sound (T-656, `AviSoundLogic`, `AviSoundTrack`): older programs cut the sound by bytes. `SoundFrames` puts whole AC-3 and MPEG frames together; a frame found by searching counts
  only when another one follows. The first piece after a start or a jump brings the time, then the frames count. Without a frame in 128 KB of sound or 2 MB of film the pieces pass
  unchanged. The AVI reader is asked first, because the MP3 and AC-3 readers also accept an AVI.
- AVI pictures (T-660, `PictureOrder`, `AviPictureTrack`): an AVI has no times, Media3 numbers the pictures in file order. A B picture gets the time of the place before it, the picture it stands behind the time after its B pictures. Only the time of a picture waits, not its data.
- AVI in parts (T-661, `AviPartsLogic`, `AviPartsReader`): with "AVIX" parts and an "indx" list in the header, Media3 reads the header only and the app reads the film data. An AVI whose pictures end far before the announced end gets the shorter length; `KeptPlace` keeps the announced one for the stored place.
- MKV from AVI (T-662, `MkvPictures`): `V_MS/VFW/FOURCC` tracks that Media3 calls unknown get their format by the AVI name in their set-up block, and the times of T-660.
- No picture (T-654, `NoPictureLogic`, `pictureCheck`): Media3 leaves out a track without a decoder and reports no error. Checked when the tracks are known and when the player is ready. `SlowPicture` watches the shown pictures.
- Heavy picture (T-663): `HungPicture` (film loaded, decoder finishes nothing for 10 s, no first frame) leads to `pictureHangs`; `SlowPicture` (15 s, still slow at the last look) to `lighterVersion`; `PictureMemory.heavyRank` serves the next episode. Both count with the clock since boot, because a box corrects its time of day after the start. `deepPicture`: 10 bit from the codec string, only when Media3 reports every picture track as beyond the decoder.
- Heavy picture in Live TV (T-666): the same watchers, but `LatePictures` must also say that the decoder is late (dropped pictures or `totalVideoFrameProcessingOffsetUs` below zero in the window), because a channel may send few pictures itself. `otherLive` takes a version from `LiveSources.same` (`LiveVersionLogic.lighter` or `other`); `PictureMemory.insteadOf` serves the next visit. While `HungPicture.watching` is true the stall watchdog does not reconnect. A held channel is stopped, not paused.
- Faults of the file and the provider (T-727, `FilmTroubleLogic`): damaged place twice, then 10, 30, 60 s further; outage: every 30 s for 15 minutes; an answer without a byte counts as the end only the third time.
- Speed of that reserve (T-726, `FilmReserveLogic.speed`): as fast as it arrives up to 60 s ahead, then 4 times the need or 32 Mbit/s, falling to the speed of the film near the end of the room; after a slow write it rests as long as the write took. The loading thread has a lower priority while 60 s are ahead.
- Size of that reserve (T-725): up to 2 GB, at most half of the free space above 608 MB, 400 MB stay free; an eighth of it lies behind the playing place. Switched off by itself, it is tried again after 60 s.
- Movies ahead on the storage (T-721, ADR 0014): `ReserveDataSource` sits around `HostFailover` and serves a movie or an episode (one file over http) from `FilmReserve`, which loads over one connection of its own on the thread "film-reserve". `FilmPatience` decides how much is waited for, memory and storage together: 15 s, up to 60 s below 1.5 times the need, more after each stop, at most 75 s of waiting. After 12 s of waiting on a server below 95 % of the need, also in the last 5 s, the question `SlowServerMessage` appears once per title. Errors reach the player only when nothing is left in the reserve and a new connection brought nothing.
- Slow line (T-678): `ReserveWatch` looks once a second at the time loaded ahead (`lookAtLine`). When it falls below 1.5 s, or playback stops for data, it says STEADY (less than 95 % of what is played arrived in each third of the last 30 s of loading) or, at the third time within ten minutes, AGAIN. A gap (nothing for 3 s) does not count. `lineTooSlow` takes the next smaller version and tells `PlaybackPrefs`, where `LineLogic.Memory` keeps the limit for other titles (`cap`, `liveLimit`). Compared in `docs/testing/line-signals.py`.
- Standing picture (T-677): `FrozenPicture` looks every 2 s at the pictures the decoder has finished (shown, skipped, dropped). None for 8 s while playback time goes on, after at least 5 a second before: `lookForFrozen` counts the hang for the title and calls `restartPicture` (stop, then the live buffer at its place, or `reconnect`), `otherLive`/`lighterVersion`, or shows the message. `VideoDecoderSwitch` puts the software decoders first for one address; the player is stopped when that address is left, because Media3 would keep the decoder. `SlowPicture` leaves a decoder that finishes nothing alone.
- Gap in Live TV (T-667, `LiveRefill`): the stall watchdog leaves a channel alone while its reserve grows by at least 0.5 s per look (5 s), at most 30 s per connection. `OnDemandLoadControl` lets it go on with the planned reserve of the device; the learned level of "Automatic" only counts for the start. The watchdog uses the running time of the device, not its time of day.
- Connection limit in Live TV (T-668, `LiveRecoverLogic.connectionLimit`): 429, 458 and 509 use the pauses of `ConnectionGateLogic.WAITS_MS`, counted in `answers[0]`; `IptvLoadErrorPolicy` hands them to the screen at once for a live channel. `ZapCalm`: a change of channel stops the player, then opens after 250 ms, in a series after 700 ms (the next change cancels the wait).
- Channel without a broadcast (T-669, `SilentChannelLogic`): "cannot be read" after an accepted answer of less than 64 KB, or a 404 of an event channel, three times in a row. `HlsAnswers` remembers addresses that answered with "#EXTM3U" (`GateDataSource.read`), and `openStream` names the kind to Media3. The live buffer has its own connection and does not know this.
- No sound in a movie or an episode (T-664, `soundCheck`, `AudioCheckLogic.titleSilent`): runs after `pictureCheck`, not with the tracks of a version just left. Another version, the box, or a notice. DTS in TS: `TsSpliceSwitch.title`, set for each connection; a sound track that has not said what it is after 8 MB read counts as unknown.
- Sound rescue (T-655, `SoundRescue`, `soundRescue`): formats whose sound output or device decoder failed are refused by `NoPassthroughSink` and `SoftAudio.deviceDecoders`; the next `prepare` of the same player takes the FFmpeg renderer. `soundSilent` only changes the audio bitrate rule by 1, which makes Media3 choose the tracks anew without a new connection.
- Decoder inside the app (T-692, T-695, ADR 0013): `AppPictureRenderer` stands before the renderer of the device (`SoftAudio.factory`, so main player, second picture and preview). `AppPictureLogic.answer` decides: MPEG-4/XviD, DivX 3, WMV 1 to 3, VC-1 up to 1,000,000 pixels always, larger ones only without a decoder of the device; H.264 with 10 bit up to the same size when the device does not name it. `AppSoundRenderer` plays WMA. After a drawing error `AppCodec.broke` switches it off until the app is closed and `onPlayerError` prepares the title once more. `.wmv` files (ASF) have no reader.
- The app as the net below the device (T-694 to T-697): `AppPictureLoad` (one per main player, in `VideoDecoderSwitch.app`) carries the address whose decoder failed (`takeOver`) and the news that a picture is too heavy. HEVC, VP9 and MPEG-2 up to 1920 x 1200 go to the app only when `DeviceDecoders` finds no decoder of the device; after a failure also H.264. The way in `PlayerScreen`: error -> once more with the device if it had played for ten seconds -> `appTakes` -> other version -> message; no first picture -> `appTakes` first; a standing picture -> new decoder, smaller version, `appTakes`. `AppPictureLogic.Relief` counts late pictures: PLAIN (no loop filter on pictures nobody refers to), HALF (these are left out; a smaller version is taken if there is one), TOO_MUCH (message). `draw` turns PQ and HLG with BT.2020 into BT.709 and mixes two lines of an interlaced picture.
- Above Full HD (T-694): `tooLarge` asks the hardware decoders for size and rate when the tracks are known and takes the smaller version of the same language. `PictureMemory.h264GaveWay` counts H.264 in 4K in memory only; `fails_4k` and `learned_cap` belong to the other formats now.
- Weak devices (T-698 to T-701): `AppPictureLogic.ahead` decides between eight and four decoded pictures in store; `Relief` goes ALL, PLAIN, SOME, HALF, TOO_MUCH and uses HALF for one window after a step to make up for the lag; `StepMemory` (one per app, memory only) gives the next title of the same kind its start. `AppCodec.openBehind` makes the decoder threads with priority -4. SOME is decided per piece in decoder.c (`isFree`).
- The learned pause below applies only after a jump, not when a connection ended by itself (T-724).
- Refused connection (T-648, `ConnectionGate`, `GateDataSource`): directly around the HTTP source of the main player. For the file of a movie or an
  episode of the own provider that has answered before, 401, 403, 429, 458 and 509 are waited out on the loading thread (3, 5, 8, 12, 30 s), so the player
  keeps header and place; a restart would open two connections and be refused again. The pause that helped stays before further connections to
  that host. `QuietLimit` ends a wait without data over several jumps after 60 s.
- Nothing more happens by itself (T-489, `PlayerRecoveryLogic`): after the last reconnect of a movie or episode, after a final
  error and when a portal gives no address, `stuck` is set and the message box shows its buttons ("Try again", "Other source",
  "Previous channel", "Back"). "Try again" opens the title anew at the place reached (`openTick`). READY clears `stuck`.
- User-Agent (T-235): every Media3 HTTP request (player, PiP/split, live preview, media probe, downloads) goes through
  `PlayerUaHttp.wrap`, which adds the identifier of the playlist on the same host (`PlayerUaLogic`): the VLC value, the app
  identifier when the playlist opted in (#90), the MAG value for a Stalker portal, else the VLC value. The live buffer
  (`LiveTaps.open`) uses the same value. The HTTP factories must not set their own User-Agent, because that would win over
  the header.
- Server-ended live stream: reconnect after 0.8 s (only for the same stream); at most 30 ends in a row, the count restarts
  after a minute of clean playback. This is the fallback of the queued copy below (T-267).
- Lasting channel (T-722, ADR 0015): `LiveDataSource` / `LiveReader` make the next connection of an MPEG-TS channel over http on the loading thread and join it by the
  clock of the stream (`TsJoin`). Only after the first picture and for at most 12 s; then the ways below take over.
- Quiet reserve (T-723): `QuietReserve` plays a channel at 97 % until 6 s are ahead. The video renderer and `FrameRateProbe` treat that speed as 1x; `SeamProcessor` softens the change.
- Seamless live reconnect (T-267, `LiveCopy.kt`, rules in `LiveCopyLogic.kt`): while a live plain-stream channel plays
  (`cur.live`, no archive, no `LiveTimeshift.active`, no Stalker portal address, content type "other", Media3 `isCurrentMediaItemLive`),
  a copy of the current `MediaItem` is added as the next playlist item once the player is READY. When the server ends the connection
  ExoPlayer plays out the buffer and moves to the copy (no `STATE_ENDED`, no decoder reset); `onMediaItemTransition` (AUTO or SEEK)
  removes the finished item and queues a new copy. One connection at a time: `MediaPeriodQueue.shouldLoadNextMediaPeriod` loads the
  next period only when the loading one is fully buffered with a known duration, and a live stream gets its duration at its end
  (`ProgressiveMediaPeriod.onLoadCompleted`), so the copy connects after the old connection closed. `setMediaItem` (zap, quality
  change, rewind, recording, `openStream`) replaces the whole playlist and so discards an unopened copy. If the player buffers at the end of an item with
  nothing loading and a copy waiting for 2.5 s, `seekToNextMediaItem` moves on by hand. Three moves within 30 s stop new copies
  (`LiveCopyLogic.tooFast`), so a provider that ends every stream after seconds is not hammered; the old path takes over.
  The copy is not queued for HLS or DASH, for movies, episodes or catch-up, for an active live buffer, or for Stalker portals
  (their stream address is valid only briefly). Retries of the copy's connection come from `IptvLoadErrorPolicy` (6 tries,
  up to 5 s apart, while the old buffer plays); when they fail the normal error path (above) reconnects at the live edge.
  Code that reads the playlist: `currentMediaItem` and `mediaItemCount` are used only in the screen's start check (same address on
  the copy) and in `BackgroundReleaseLogic`; nothing uses the item index.
- Continuous TS times (T-268, `TsSpliceExtractor.kt`, maths in `TsSpliceLogic.kt`): the player's `DefaultMediaSourceFactory` gets
  `TsSpliceExtractor.Factory(CuelessMkvExtractor.Factory(), tsSplice)`, which wraps only Media3's `TsExtractor` (progressive streams;
  HLS builds its own TS reader and is not touched). The wrapper passes the bytes through untouched and moves only the sample times of
  audio and video (text and metadata follow the offset) through a `TsSpliceLogic.Timeline`: a time more than 1.5 s (video) or 1 s (audio)
  back from the track's last sample, or more than 5 s ahead of the newest sample of any track, is a jump; it is moved to continue right
  after the newest sample, with one shared offset for all tracks. It is active only when `TsSpliceSwitch.on` (the screen sets it
  with `cur.live && cur.archive == null` next to `OnDemandLoadControl.setOnDemand`) and the connection has no length. `seek()` of the
  extractor (a restarted load) resets the time base; a reload on a clock below 0 starts at 0. State lives in the extractor, which
  Media3 creates per connection, so the queued copy (T-267) never shares it. Not done: the reference's packet filter that follows a
  new program (other PIDs or codec) and `TsResend` (drops seconds a server resends after a reconnect): with the item model each
  connection is its own item, and a drop would need state across items and a byte filter in front of every live stream (TECH-DEBT row 23).
- Stutter (rebuffering in the middle of playback, `StallLogic`): too many raise the automatic buffer for the next start.
  Movies and episodes switch to another source when "Switch source on trouble" is on; live channels switch to another
  quality only when "Live TV: other quality on stutter" is on too (`PlaybackTuningLogic.mayFallback`), otherwise they keep
  reconnecting. A switched live channel stays on the lower quality until the viewer switches channels (the tried list is
  cleared on every channel change).
- Live fallback (T-532, `LiveFallbackLogic`, only with "Live TV: other quality on stutter"): the next source is taken after
  10 s without a picture, after 3 failed retries of a channel that never showed one, or after 5 s of a standing picture. A
  retry after 401/403 and a lost network are waited out. Order: the viewer's own fallback channels (`LiveFallbacks`,
  `ipvio_fallbacks`: channel ID -> lines of "ID TAB title"), then the other qualities. Each source is tried once per channel
  visit. Title, guide and history stay those of the chosen channel.
- Network back (`ConnectivityManager` callback) or return from the background after an error: prepare again.
- Background: playback pauses; after 8 s in the background the decoder is released and prepared again on return (T-157).
  After 5 minutes the player also gives up the live buffer (`LiveTimeshift.park`, T-623), so nothing more is downloaded or
  written; a recording keeps its own hold. On return a new buffer is started (or the recording's buffer is joined), at the live
  picture. Until then no background event starts it again (`BackgroundReleaseLogic.mayReconnect`).

## Progress and resume

`saveProgress()` stores the position in `WatchStore` (`ipvio_watch`, "Continue watching") and per episode in `EpProgress`
(`ipvio_eprog`). It runs every 5 s while a movie or episode plays, on pause, in the background, before the next episode and
when the player closes. The 5-second tick skips the save when stream, position and duration did not change
(`ProgressSaveLogic`, T-222). Live and archive playback store no resume point.

## Recomposition

`pos`, `dur` and `buffered` are written every 500 ms for movies and episodes; they are read only through lambdas
(`posNow`, `durNow`, `bufNow`) in the seek bar, the mini timeline, the overlays and the next-episode pill, and through
`derivedStateOf` (`hasDur`, `activeSeg`, `showNextCard`). The distance to the live picture (`behindSec`, written every
second for live) is read only inside `LiveChipSlot` (T-222).

## Live

`LiveTimeshift.kt`: optional live buffer on the device (rewind, recording); `reconnect` kicks the buffer's connection or
prepares at the live edge. Still pictures for the home cards: first after 15 s, then every 2 minutes (`LiveStills.kt`).
The buffer (`LiveTap`, rules in `TapLogic`) stores the stream in 16 MB pieces in `cacheDir/livetap` (or, T-527b, `ipvio_livetv` / `ts_dir`, in the cache folder of a USB stick or SD card) and
drops the oldest.
It is limited by "Buffer size", or (T-527a) by "Rewind time" (`ipvio_livetv` / `ts_min`: 30 to 240 minutes). The free space
is read at every new piece: by size 400 MB stay free, by time 1 GB. A full disk deletes the oldest pieces and writes the
same bytes again; when nothing is left to delete the buffer fails and the channel plays directly. A buffer that runs only for a recording (rewinding off) never uses the rewind time. Missing pieces are
skipped. `LiveTimeshift.limitMs()` and `spaceLimited` tell the player how far back it may reach and whether space cuts it.
Several qualities of the same channel are found by base name (`LiveBundleLogic`) 0.8 s after a zap.

**Rewind bar (T-527, B-952).** With an active buffer the live controls show `TimeshiftSection` (`TimeshiftBar.kt`,
calculations in `TimeshiftBarLogic.kt`) above the recent channels. A chosen position is kept in buffer time, so it
stays put while the span moves; one `LiveTimeshift.seekBy` (or `goLive` at the right end) follows on OK, on release or
900 ms after the last step, because every seek reopens the stream. It is dropped when the controls close, the channel
changes, the focus leaves the bar or another key is pressed. The bar takes the focus only from the recent channels row
(or when that row is empty). `limitMs` and `spaceLimited` come from `LiveTimeshift`. Programme marks come from guide data that is already
loaded (`Epg.now` of the player, `Xmltv.forItem`, `EpgFull.peek`); the bar makes no request of its own, so earlier shows can be unmarked.
The buffer keeps the one connection to the provider: jumps and "live" read from the device only. After a stay in the background (T-623)
the buffer is given up and starts empty again.

## Sound checks (T-379c)

`PlayerScreen.silentAudioCheck` runs from `onTracksChanged` (live and on demand). The rule is `AudioCheckLogic.check`: audio tracks exist, none is
selected, the audio type is not switched off (Home preview) -> select the first supported track (`MAX_SWITCHES` = 2 per stream) or, when none is
supported, show the notice once per stream (channels and catch-up; for titles see T-664). Report lines carry codec, channel count and sample rate only. An `AnalyticsListener`
(`onAudioDecoderInitialized`, `onAudioTrackInitialized`) writes the decoder name and the output path (PCM or passthrough, tunneling, offload) once
per stream. `SoftAudio.available` writes one "FFmpeg audio: ..." line at its first call (first player build) with the reason when the renderer
class cannot be created, whether the native library loaded and the FFmpeg version (only for the line; they do not change the result).
Setting "Sound output" (`PlaybackPrefs.soundMode`, key `sound_mode`): Automatic = `EXTENSION_RENDERER_MODE_ON` as before; "Always decode in the app" =
`EXTENSION_RENDERER_MODE_PREFER` and an audio sink wrapper (`NoPassthroughSink`, a `ForwardingAudioSink`) that answers "unsupported" for every
compressed format, so no passthrough is chosen. The mode is part of the kept-player signature. Unverified: the 1.11.1 API names (written from memory).

## Report fixes (T-379g)

`Diag.report(msg, channel)` keeps the kind (`DiagLogic.errorKind`) and the channel tag (`DiagLogic.channelTag`, 8 hex digits) of the newest 500 errors in memory; only the player error line passes
a channel. `diagReportLines` shows `DiagLogic.summarize` as "Error summary". `StartTimingLogic.line` returns "not measurable" when onCreate or the first frame is more than 60 s after the process start.

## Buffer tuning (T-379e)

`OnDemandLoadControl.shouldContinueLoading`: when the delegate (`DefaultLoadControl`, `prioritizeTimeOverSizeThresholds` false) stopped at its byte limit, less than the
minimum buffer is loaded and the allocator holds less than `BufferTuneLogic.limit`, loading goes on. The bitrate is the larger of what `onTracksSelected` sums up from the
selected audio and video formats and what the buffer measures (`allocated bytes / buffered time` from 2 s buffered). The limit is the wanted bytes (minimum seconds x bitrate x 1.2) but at
most the larger of the plan and `heapCap` (a fifth of the heap, at most 64 MB). No change for tier 2 (no byte limit), preview mode and streams that fit their plan.
Live edge: `PlaybackSummary` counts a stall (BUFFERING after READY, playing, not within 5 s of a seek) of a live channel whose live offset is within the target offset (or 10 s) plus 2 s in
`LiveEdgeLogic.memory`; from 2 stalls on, `openStream(..., liveOffsetMs)` builds the item with `MediaItem.LiveConfiguration.setTargetOffsetMs` for HLS live channels (not catch-up, not TS).
No numbers come from device data yet.

## Playback quality line (T-379d)

`PlaybackSummary.attach` (called from `buildMainPlayer`) adds a Media3 `PlaybackStatsListener` and a small `AnalyticsListener` (decoder names, video frame rate) to the main player.
`PlayerScreen` calls `PlaybackSummary.begin` for each opened stream, the Home preview calls it with `preview = true`; a finished playback is matched to the newest
context that began before its start (`PlaybackSummaryLogic.pick`), a taken-over preview becomes the main playback. `PlaybackSummaryLogic` decides what is recorded (10 s or a
fatal error), rates it (stutter: 2 rebuffers, 5 % buffering time or 60 dropped frames per minute) and keeps the last 20 in memory. The report shows one log line per
playback plus the values "Playbacks" and "Player settings" (`diagReportLines`). Nothing is stored. Unverified: the `PlaybackStats` getter names (written from memory).

## Display frame rate (T-270)

"Match frame rate" (`AppSettings.autoFps`) sets Media3's `videoChangeFrameRateStrategy` (`PlayerScreen.kt`): only a seamless switch. Media3 takes the rate from the format, and without one from its own estimator, which needs 15 frame durations within 1 ms of each other. `FrameRateProbe.kt` adds the case of a format without a rate: it takes the presentation times of the first 16 frames (`VideoFrameMetadataListener`), `FrameRateProbeLogic` averages the gaps (leaves out gaps under 0.6 or over 1.6 times the median, needs two thirds usable) and snaps to 23.976, 24, 25, 29.97, 30, 50, 59.94 or 60 within 1.5 %. The result goes to `Surface.setFrameRate(rate, FIXED_SOURCE)` of the player's `SurfaceView` (Android 11 and newer) on the main thread. A new stream, a seek or a stop restarts the probe; a stream where no rate is found takes back a rate this probe set before. The second picture and the previews are not probed. Not handled: a `TextureView` surface (the player uses a `SurfaceView`), interlaced streams whose decoder outputs fields (not seen, **unverified**).

### Sound of the system and jumps (T-680, T-682)

`SoundFocus` lets Media3 ask for the audio focus, only for the player of the player screen (`PlayerHandover.obtain`; `keep` ends it). A refusal before the title was heard switches the asking off for that player.
`SeekSettleLogic` says how long a jump in a movie, an episode or catch-up waits for the next press.

### "Automatic": Live TV at 50 Hz (T-671)

The default (`PlaybackPrefs.fpsAuto`, key `fps_auto`). Films and series: like "Only seamless". Live TV and catch-up: `LiveRate` hands every opened title and the rate found by `FrameRateProbe.onRate`
to `LiveRateMachine`, which asks for the window's 50 Hz display mode of the current size through `DisplayRate.setMode`. Rules, trial and limits: `LiveRateLogic.kt`; what is known about the display is in
`ipvio_display` (not in the backup). T-679: a request goes out only in `opened`, never while a channel plays; `rate` only remembers for the next one. `DisplayRate.settling()` is true for 6 s after a request; sound rescue and the slow picture check wait that long.

### "Always" (T-379f)

"Match frame rate" has three values (`FrameRateModeLogic`): Off and Only seamless are the old `AppSettings.autoFps` (off, on); Always is the new `PlaybackPrefs.fpsAlways`
(key `fps_always`, counts only while `autoFps` is on). In Always, `buildMainPlayer` and `PlayerHandover` set Media3's strategy to off and `FrameRateProbe` asks the display
through `DisplayRate.apply`: Android 12 and newer `Surface.setFrameRate(rate, FIXED_SOURCE, CHANGE_FRAME_RATE_ALWAYS)`; Android 6 to 11 `WindowManager.LayoutParams.preferredDisplayModeId`
from `Display.supportedModes` (same resolution, lowest refresh multiple of the rate within 0.1 Hz, nothing if the current mode fits), set to 0 in `DisplayRate.restore` when the
player screen closes. The rate is the probe's, else the format's declared rate snapped to a standard rate (`FrameRateModeLogic.rateFor`), applied at the first rendered frame and
after a probe result; at another playback speed the request is given back. Fire TV's and Google TV's own system settings are unverified.

## Playback settings

| Setting | Code | Storage |
|---|---|---|
| Quality with several sources | `PlaybackPrefs.quality` | `ipvio_playback` / `quality` |
| Switch source on trouble | `PlaybackPrefs.autoFallback` | `ipvio_playback` / `fallback` |
| Live TV: other quality on stutter | `PlaybackPrefs.liveFallback` | `ipvio_playback` / `live_fallback` |
| Automatic retries | `PlaybackPrefs.retryLevel` | `ipvio_playback` / `retry_level` |
| Live preview on the home screen | `PlaybackPrefs.homePreview` | `ipvio_playback` / `home_preview` |
| Technical info on the detail page | `PlaybackPrefs.probe` | `ipvio_playback` / `probe` |
| Tunneled playback (Live TV) | `PlaybackPrefs.tunneling` | `ipvio_playback` / `tunneling` |
| Match frame rate: Always (with `AppSettings.autoFps` on) | `PlaybackPrefs.fpsAlways` | `ipvio_playback` / `fps_always` |
| Sound output (Automatic / Always decode in the app) | `PlaybackPrefs.soundMode` | `ipvio_playback` / `sound_mode` |
| Buffer mode | `AppSettings.bufferMode` | `ipvio_general` / `buf_mode` |

## Structure of the main player

Split in T-222 phase 3 as a pure move (no logic change; `docs/tasks/T-222-player-optimisation.md`). All files are in the
package `com.ipvio.stream`; the moved declarations are `internal`.

| File | Lines | Content |
|---|---|---|
| `PlayerScreen.kt` | about 1,960 | `PlayReq`; the `PlayerScreen` composable (player construction, about 90 states, local functions, the listener and tick effect, lifecycle and network effects, the key handler, video, messages, control bar, channel list and guide, the menu host with the MENU, TRACKS, SUBSEARCH, QUALITY, ARCHIVE, EPISODES, SPEED, SLEEP and ASPECT panels); `ScrubCard` |
| `PlayerScreenTypes.kt` | 25 | `Panel` (menu ids), `Flash`, `MenuEntry`, `digitOf`, `STALKER_NO_ADDRESS`, `SLEEP_MIN`, `SPEEDS`, `ASPECTS`, `STEP_OPTIONS` |
| `PlayerViewSetup.kt` | 26 | `applyStyle` (subtitle style on the `PlayerView`), `findActivity` |
| `PlayerOverlays.kt` | 105 | `LiveChipSlot`, `PlayerLoading`, `PlayerMessage`, `PlayerFlash`, `MiniSeekDock`, `NextPill` |
| `PlayerMenuLogic.kt` | 105 | which row stands on which level of the menu (T-393), place of the name below a key; no Android |
| `PlayerStream.kt` | 20 | `openStream` (also used by `LivePreview.kt`, `DualView.kt`, `LiveTimeshift.kt`) |
| `PlayerSettingsPanels.kt` | 132 | Menu panels without player state: `SubStylePanel`, `ClockPanel`, `EndTimePanel`, `SubDelayPanel`, `AvDelayPanel`, `SeekStepPanel` |

The other player menus and parts are in `PlayerPanels.kt` (`PChoiceList`, `TracksPanel`, `EpisodesPanel`, `SyncRows`),
`PlayerControls.kt` (`PSimplePanel`, `PPanelRow`, control bar parts) and `SubSearchUi.kt`. What stayed in
`PlayerScreen.kt` and why is listed in the task file (phase 3).

## Menu levels (T-393)

`Panel.MENU` (first level), `Panel.MORE` and `Panel.SECOND` (running second picture) are drawn by one branch in `PlayerScreen.kt`; the rows come from
`PlayerMenuLogic`. `openPanel(p, parent)` remembers the parent and the parent of the parent (`panelParent`, `panelGrand`), `closePanel` goes back one level.
Each level keeps its last row (`menuSel`, `moreSel`, `secondSel`), so the cursor returns to it.

## Touch (phone and tablet, T-224h)

Everything below is guarded by `isTouch()`; TV and Fire TV keep the remote paths. Decisions are in `PlayerTouchLogic.kt` (JVM test), the pointer helpers in `PlayerTouch.kt`.

- Live control bar: "Channel list" and "TV guide" buttons (the remote uses Left and Right) and, with a live buffer (`LiveTimeshift.active`), a "Pause" / "Play" button.
- Gestures: the tap and double-tap detector is keyed on the playing item and the seek step on touch (`PlayerTouchLogic.gestureKey`), so `zap()` and the step are current. A tap on the picture closes an open panel or the channel list (`tapAction`); the guide is closed by its header button.
- Hide timer: every pointer event (initial pass on the root, never consumed, at most every 250 ms) counts as activity (`touchInteract`).
- Panels: `PPanelFrame` takes its maximum height in app dp (`panelMaxDp`), panels of plain rows scroll (`scroll = true`), panels with a `LazyColumn` do not. Panels, the channel list and the archive panel swallow taps (`touchSwallow`).
- Channel list: "Categories" pill and tap selection of a category. Guide: tap on a category, horizontal drag moves the time window (`dragWindow`). Archive: tap selects channel and day.
- Long press (T-224m): in the channel list a long press on a category, a channel and a "Recently watched" chip runs the long OK action (`tapOrHold` next to `favKeys` / `menuKeys`).
- Guide header (T-224m): on touch no picture hole and no preview, the header height comes from `PlayerTouchLogic.guideHeaderDp` (room for at least five channel rows, never below the title row, never above the TV value of 238 dp); the show details show only when `guideShowsDetail` allows. On touch the playing picture stays shrunk behind the dark layer (unchanged `PlayerScreen.kt`).
- Not done: short guide blocks (V12), time bubble (V16), close buttons of the error box and trailer dialog (V18), touch wording of the key hints (V20).
