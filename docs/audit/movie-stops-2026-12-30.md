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
