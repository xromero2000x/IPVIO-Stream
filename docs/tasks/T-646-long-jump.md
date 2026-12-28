# T-646 – A long jump in a movie goes on as long as data arrives

## Goal
Approved by the repository owner on 26 Dec 2026: correct VS-01 and VS-02 of `docs/audit/vod-seek-2026-12-26.md` (black screen and "Connection
stalled" after a jump of several minutes in a movie or episode).

## Cause
1. The stall watchdog looked only at the clock. After 30 seconds it dropped a connection that was still bringing data, twice, then gave up.
2. A server that ignores the wanted place sends the file from its start. With 1. it began at the first byte every time and never got there.

## Changes
- `StallDataLogic.kt` (new, no Android): `DataWatch` (32 KB per look are progress), `TransferCount` (bytes, answer, way to the target), diagnostics line.
- `PlayerTransfer.kt` (new): `TransferListener` that fills `TransferCount`. `PlayerBuild.kt`: attached to the HTTP source of the main player.
- `PlayerScreen.kt`: the watchdog starts its 30 seconds anew while data arrives (movies, episodes, catch-up); percentage; one line per jump.
- `DictT646.kt`, `Lang.kt`: one new text in 16 languages.

## Not part of it
Pause before a reconnect, limit of connections, several presses, black picture (VS-03 to VS-07).

## Risks
Low to medium (player core). Live TV, the retries after an error and the number of reconnects are unchanged. On a server that cannot jump the wait
grows with the target, and a jump back starts at the first byte as well.

## Documentation
CHANGELOG, BEHAVIOUR-REGISTER B-968, TESTING T522, PLAYER.md, WEBSITE.md.

## Test results
Cloud container, 26 Dec 2026: `testDebugUnitTest assembleDebug assembleBench` successful, 4,794 tests, 0 failed, 3 skipped; behaviour-check,
ui-check, focus-check, untranslated-check, protected-check and english-check clean. Media3 engine with the classes of the app and a local server
(`docs/testing/SeekLab.kt.txt`, the watchdog itself rebuilt there): server that cannot jump plays after 55 s with one connection (before: gave up at
95 s); slow server plays after 39 s; server without data still gives up at 95 s. The player screen was drawn (movie, live) without an error.
**Not device tested**; release build not run.

## Status
Done; device test open (steps in B-968).
