# T-727 A movie gets over faults of the file and the provider

Ordered by the repository owner: "code the 5 corrections" of `docs/audit/movie-errors-2026-12-31.md`. Register: B-1025.

## Changes

| Part | Change | Files |
|---|---|---|
| 1 Damaged place | Once more at the same place, then 10, 30, 60 s after it. When nothing readable follows: another source of the same language, else a message that names the cause; the place is kept | `FilmTroubleLogic.kt` (`DamagedPlace`), `PlayerScreen.kt`, `PlayerNet.kt` (such an error is no longer repeated six times), `DictT727.kt` |
| 2 Long outage | After the last attempt a title that had played is asked for every 30 s, 30 times, while the message stays | `FilmTroubleLogic.asksOn`, `PlayerScreen.kt` |
| 3 Empty answer | Believed the third time, 1.5 and 3 s apart; the reserve stays | `FilmReserve.kt` |
| 4 Incomplete file | More than 15 % missing at the end: that place once more, then the message. Files that end with an error take the way of part 1 | `PlayerScreen.kt`, `NoJumpLogic.kt` (`goesOn`) |
| 5 Change of version | After repeated stops only to a smaller one | `QualityLogic.fallback(smaller)` |

## Result of the laboratory (`docs/testing/ErrLab.kt.txt`, real player screen on the JVM)

| Case | Before | Now |
|---|---|---|
| 300 KB damaged: MP4; MKV with random bytes; MKV with zeros | stops for good | goes on 10 s later, picture back after about 10 s at most |
| Server away for 80 s after the reserve | stays on the error | goes on by itself |
| One empty answer | reserve lost, 10 to 15 s of loading sign | not seen |
| MP4 and MKV cut at 50 s of 180 | about 50 s of loading sign, general error | message about the incomplete file within about 6 s |
| MKV cut between two clusters | not run | the picture stands for about 10 s, then the message |

## Checks

- 5,200 JVM tests, 0 failed, 3 skipped; debug and bench build successful; all scripts under `.claude/scripts/` clean.
- The first full run had 3 failures in `I18nCoreTest`. Cause: that test depended on the order of the test classes (another test had asked `Lang` first, so rows it added waited). Reproduced on purpose, corrected in the test alone; no assertion changed, no app code.

## Limits

- Not run: a file that ends with `STATE_ENDED` far too early (part 4, second half): rules tested, the way through the player screen only read.
- A file that cannot jump at all is left as it was.
- An outage where the server answers "too many connections" or refuses the login is not asked about again.
- Not device tested. How often a provider sends such files is unknown.
