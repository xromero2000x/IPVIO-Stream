# Audit: what can still go wrong while a movie or an episode plays (31 Dec 2026)

Ordered by the repository owner: look ahead for errors while watching movies and series. Read at `cb522de2` (with T-726). **Update:** the owner approved T-727 on 31 Dec 2026; it is coded, result in `docs/tasks/T-727-movie-faults.md`. Loading the next episode ahead was declined by the owner.

## Measured

`docs/testing/ErrLab.kt.txt`: the real player screen on the JVM against a server on the same computer, a movie of 180 s started at 20 s.

| Case | Result |
|---|---|
| 300 KB of a movie are damaged (MP4 random bytes; MKV random bytes and zeros) | The movie stops for good at the damaged place in all three files; the attempts ask for the same bytes again |
| The server fails (503) for 45 s after the reserve is used up | The movie goes on by itself |
| The same for about 80 s | The attempts end after about 50 s. The server works again, the movie does not go on; the viewer has to press "Try again" (25 s watched) |
| One new connection is accepted (206) and ends without a byte | The movie counts as complete there. The whole reserve is thrown away, 10 to 15 s of loading sign, although the reserve had 23 s and the server worked at once |
| MP4 cut after 50 s, index says 180 s | Plays to the cut, then the loading sign for at least 20 s (end of the run) |
| MKV cut after 50 s, index at the missing end | Does not open at all (HTTP 416), although 50 s are there |

## Findings

| ID | Severity | Where | Finding | Proposal |
|---|---|---|---|---|
| ME-01 | high | `PlayerScreen.onPlayerError` | A damaged place ends the movie, and "Try again" leads to the same place | After the second failure at the same place go on 10 s later, then 30 s, then 60 s, with a short note; files that cannot jump excepted |
| ME-02 | high | `PlayerScreen.onPlayerError`, limit of `errorRetries` | After an outage of the provider of more than about a minute nothing tries again. `onAvailable` helps only when the network of the TV itself comes back | A title that had played asks again quietly every 30 s for 15 minutes while its message stays; not after 401, 403, 404, 410 or 451 and not for a decoder |
| ME-03 | medium | `FilmReserve.load`: `if (total < 0L \|\| empty) total = pos` | An empty answer is taken as the end of the file although the length is known | Believe it only when a second connection says the same, with a pause in between; until then a dropped connection like any other |
| ME-04 | medium | `STATE_ENDED` with `NoJumpLogic.cutShort` | A file that ends much too early closes the page or starts the next episode without a word (read in the code, not run). With ME-03 a single empty answer can lead there when nobody knows the length | Open the place once more; when it ends there again: say that the file of the provider is incomplete, with "Other source" and "Back" |
| ME-04, correction | medium | measured while T-727 was coded | A cut MP4 or MKV that names its length does **not** close the page: it shows the loading sign for about 50 s and then a general error. Cut exactly between two clusters, the picture stands while the time goes on. What ME-04 says holds only for files whose length follows what is there; that case was not run | See T-727 |
| ME-05 | low | Matroska index behind the end of a cut file | The title does not open (measured) | Not proposed: rare, needs a change in the extractor |
| ME-06 | low | `StallLogic.tooMany`, `switchSource("Ruckelt")` | Three stops in two minutes change to another version of the same language, also one of the same size from the same server, which starts with an empty reserve (read, not run) | Change only to a smaller version |

## Proposal T-727

ME-01 to ME-04 and ME-06, one commit each part, with tests: rules in a `*Logic.kt` file, `FilmReserveTest` for ME-03, the laboratory for the rest. Risk: contained changes in the player core (CLAUDE.md section 5). New texts in all languages for ME-01 and ME-04.

## Not proven

How often a provider sends such files or answers: **unknown**. Nothing was tried on a TV.
