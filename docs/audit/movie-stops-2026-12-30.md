# Audit: a movie stops every 20 to 40 seconds (30 Dec 2026)

Reported by the repository owner: a movie from the category of new releases loads for several seconds every 20 to 40 seconds, on a good line; other movies did not. Read at `a0d4dfc5`. No app code changed. **T-721 is a proposal and waits for approval.** Which case it was on that TV is **unverified**.

## Measured

`docs/testing/StutterLab.kt.txt` (JVM): the player's loading chain of the app (gate, retries, load control) with a movie of 8.2 Mbit/s against a server on the same computer, 72 to 85 s each.

| Case | Stops at (length) |
|---|---|
| Fast server; server that drops an idle connection; one connection freed after 3 or 15 s; every connection ends after 10 s | none |
| MP4 with sound and picture far apart (many connections), also with slow answers | none |
| Data arrives at 55 % of what the movie needs | 6 s (18.1 s), 47 s (18.1 s) |
| 75 % | 7 s (13.2 s), 61 s (13.3 s) |
| 85 % / 95 % | 11 s (11.8 s) / 28 s (10.5 s), the next one after the end of the run |
| 110 %, the server ends every connection after 20 s and frees it after 15 s | 23 s (22.2 s), 68 s (14.2 s) |

A calculation for longer runs: with 10 s loaded, a movie plays 10 / (1 - share) seconds: 22 s at 55 %, 29 s at 65 %, 40 s at 75 %.

## Findings

1. **MS-01 The pattern is that of data arriving at 55 to 75 % of what the movie needs (likely).** After every stop the app waits for 10 s of movie (T-269, 13 December, from the original project), plays them and stops again. A fast home line does not exclude it: the server of the provider can be slow for one file.
2. **MS-02 The pause for a refused connection (T-648) lengthens stops (possible).** When the provider refuses once, the app waits before every further connection as long as it took then, up to 30 s. It only shows when the server also ends connections by itself.
3. **MS-03 The app rests while loading (contributes).** At 25 to 60 s ahead it stops loading and goes on at 10 to 30 s. A server may close the resting connection (6 new connections in 72 s instead of 1), and a drop of the line finds less reserve.
4. **Recent changes:** T-713 to T-720 do not touch the loading of movies. T-706 (rate of the display) can only hold back the start. A first load of a new playlist, or one started by hand, does not rest while a movie plays (`RefreshRest.quiet`); it could take part of the line. **Unverified** for this case.

## Proposal T-721

1. Movies and episodes load on without a rest up to the maximum. Measured: 1 connection instead of 6, and one of two stops on a line that drops was avoided.
2. After the second stop the app measures how fast data arrives and loads as much as about three minutes of playing need, as far as memory allows: at 85 % 27 s instead of 10 s, so one stop in about 3 minutes instead of every 67 s. Below about 75 % memory is not enough; then nothing in the app can make it smooth.
3. At the second stop once a new connection at the same place: another server of the provider may be faster (not measurable here).
4. The learned pause (MS-02) only after a refusal, not before every connection.
5. A clear message when the server is too slow for the movie, and the numbers in Diagnostics: needed and arriving Mbit/s.

Files: `OnDemandLoadControl.kt`, `VodBufferLogic.kt`, `Mem.kt`, `ConnectionGateLogic.kt`, `PlayerScreen.kt`. Player core: needs approval. Live TV is not touched.

## Second part: load without a rest and with a reserve from the start

The owner's requirement: no stop for the viewer; load all the time; have a reserve from the beginning, for movies and series. **Replaces the proposal T-721 above; waits for approval.** No app code changed.

Calculated with `docs/testing/movie-ahead.py` (a movie of 110 minutes in steps of 1 s, one random pattern of gaps; a calculation, not the player). "Line" is what arrives, as a multiple of what the movie needs. 600 s of reserve are about 600 MB at 8 Mbit/s.

| Line | Today: start / stops | Memory only, start with 15 s | Storage 600 s, start with 15 s | Storage 600 s, start with 60 s |
|---|---|---|---|---|
| 3x, steady | 1 s / 0 | 5 s / 0 | 5 s / 0 | 20 s / 0 |
| 3x, gaps of about 60 s | 1 s / 13 | 5 s / 13 | 5 s / 0 | 20 s / 0 |
| 2x, at 30 % for about 60 s now and then | 1 s / 15 | 8 s / 15 | 8 s / 0 | 30 s / 0 |
| 1.3x, at 50 % for about 90 s now and then | 1 s / 15 | 12 s / 12 | 12 s / 1 | 47 s / 0 |
| 0.95x | 2 s / 32 | 16 s / 16 | 16 s / 11 | 64 s / 3 |
| 0.85x | 2 s / 97 | 18 s / 48 | 18 s / 32 | 71 s / 8 |
| 0.75x | 2 s / 157 | 20 s / 81 | 20 s / 55 | 80 s / 14 |

**Result.** Loading without a rest and a longer start are not enough in memory: 28 MB on a TV with 2 GB are 25 to 40 s. The reserve has to go to the storage. Live rewind already writes the stream there in pieces (`LiveTap`), so the way is known in the app.

**What no player can do.** When less arrives than the movie needs for its whole length, the missing time has to be waited for: (1 - line) x length / line, about 6 minutes at 0.95x, 19 at 0.85x, 37 at 0.75x for 110 minutes.

### Proposal T-721 (new)

1. **Reserve on the storage** for movies and episodes, up to 600 MB, less when little space is free, none when it is short (then memory only). Filled without a rest over the one connection, deleted when the player closes and at the next start of the app. The part already played is given up first.
2. **Start with a reserve**: 15 s of movie instead of 1.25 s. When the measured line is below about 1.5x, up to 60 s, with the progress on screen.
3. **Line below 1x**: say so before the viewer notices it, with the choice: play now, wait for more, another version, download.
4. A connection that ends is replaced while the reserve plays; the learned pause of T-648 only after a refusal.
5. The needed and the arriving Mbit/s in Diagnostics.

**Risks.** A movie is written to the storage once in full (several GB), which wears it; how long the storage of these TVs lasts is unverified. Proposed: write only while the reserve is not full, and a setting to switch it off. Slow storage must never hold the player: it then reads on from the line. Player core: larger change, own tests in the player laboratory, live TV untouched.

## Third part: what was checked before coding, and the result (T-721)

Approved by the repository owner on 30 Dec 2026. The whole way of a movie and an episode through the app was read:

| Part | Finding | What T-721 does |
|---|---|---|
| Memory plan (`Mem.bufferPlan`) | 14 MB below 1.5 GB of memory, 28 MB below 3 GB: 10 to 40 s of film | stays; the storage carries the rest |
| Start, jump, refill (`OnDemandLoadControl`) | 1.25 s, 5 s, 10 s | 15 s (up to 60 s), 5 s, 15 / 30 / 60 s, memory and storage together |
| Connections of a file with sound far from the picture or an index at the end | the player changes between two places | the reserve keeps both places and loads 2 to 8 MB per visit, over one connection |
| Learned pause (T-648) | waited before every connection of the title | halved each time it was accepted at once |
| Watchdog, circle, standing picture (T-235, T-647, T-677) | count what the network brings | work as before: the reserve is counted with the same meter |
| Errors, other server, 403, 458 | the player decides | the same error object reaches the player, but only when nothing is left to play |
| Smaller version on a slow line (T-678), three stops (`StallLogic`) | looks at the memory only | looks at memory and storage |
| Next episode, other source, jumps, "Try again" | open the stream anew | an own reserve per title; a jump inside it needs no connection |
| Background and standby | the player stops | the reserve is deleted; the movie loads anew on return |
| Downloads, home page, refresh | rest while something plays | nothing to do; a first load of a playlist does not rest (open) |
| Downloads, HLS, DASH, catch-up, Live TV, two pictures, trailers | other ways | not touched |

**Laboratory** (`docs/testing/StutterLab.kt.txt`, the real loading chain, 75 s, a film of 8.2 Mbit/s): 19 servers, among them ones that end every connection after 10 s, allow one connection and free it after 15 s, send a tenth of the speed for 30 s of every minute, or send 75 % of the need. **No stop in 75 s in any of them**; the start took 1.5 to 8 s with a good server, 14 s with the one that drops to a tenth, 25 to 46 s on the tight and slow ones. At 75 % the run is too short to show the stops that must come later. Before T-721 the slow ones stopped every 20 to 60 s for 13 to 22 s.

**Real player screen** (`docs/testing/ReserveLab.kt.txt`, Robolectric): a server that sends nothing for 25 s is not seen; five jumps ahead and one back; ten minutes of standby; the question on a slow server with both answers.

**Not checked:** a TV. How fast the storage of the Hitachi is, and how it lasts, is unverified.

## Correction: the learned pause of T-648 made the stops (30 Dec 2026, after a question of the owner)

The owner saw the buffer rise to 20 s and fall to about 1 s, which did not happen before. MS-02 above called the learned pause only "possible" and the first table did not test it alone. Measured now with `docs/testing/GateLab.kt.txt` (TV with little memory, a provider that once refused a connection and took it back after 12 s, 75 s each):

| Server | before T-648 | T-648 to T-720 (28 to 30 Dec) | T-721 and later |
|---|---|---|---|
| closes a connection nobody reads from for 5 s | no stop, 10 to 24 s ahead | **stops at 29 s and 59 s, 24 s ahead falling to 0** | no stop, up to 127 s ahead |
| ends every connection after 15 s | no stop, 10 to 23 s ahead | no stop, but down to 3 s ahead | no stop, 10 to 34 s ahead |

Cause: after one refusal the app waited the learned time (here 12 s) before **every** further connection, also when nothing would have been refused; the memory holds less. It is a fault of this fork (T-648, 28 Dec). T-721 hides it: the reserve is larger, the loading does not rest, the pause is halved after each accepted connection. **Unverified:** that the provider of the owner behaves like this, and which build was on the TV.

Done with T-724: no learned pause when a connection ends by itself; the next one is asked for at once, and waited for only after a refusal. Second server of the table: up to 75 s ahead after 75 s instead of 34 s.
