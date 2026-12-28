# T-648 - Movies and episodes wait out a refused connection

## Goal
Approved by the repository owner on 28 Dec 2026, after the worst case in `docs/audit/many-jumps-2026-12-28.md`: MJ-01 and MJ-02, movies and episodes only,
the same on weak and strong devices.

## Changes
- `ConnectionGateLogic.kt` (new, no Android): `ConnectionGate` (pauses, learned pause, countdown), `QuietLimit` (60 s without data over several jumps).
- `GateDataSource.kt` (new): waits where the connection is opened, on the loading thread, interrupted by a jump or by closing.
- `PlayerBuild.kt`: puts it around the HTTP source. `PlayerScreen.kt`: names the title, resets clock and attempts on a jump, message after the last pause.
- `LoadSignLogic.kt`, `PlayerLoadSign.kt`, `DictT648.kt`: two texts with a countdown in 16 languages.

## Different from the proposal
- A title counts as sent from its first answer, not from its first picture. "Resume" opens the header and then the place, and the second one could be refused.
- The learned pause stays for further titles of the same provider while the player lives, for the next episode.
- The limit of 60 s applies only when the viewer jumped meanwhile; one single wait keeps its rule.

## Not part of it
Live TV, catch-up, several key presses as one jump (MJ-03), empty buffers after a jump (MJ-04).

## Risks
Medium, core of the player. On a strict provider each jump costs the learned pause (up to 30 s). An account that lapses during a movie is reported after a minute
and with the message about connections. Unverified: whether and with which code the provider of the owner refuses.

## Documentation
CHANGELOG, BEHAVIOUR-REGISTER B-970, TESTING T524, PLAYER.md, WEBSITE.md, laboratory `docs/testing/WorstLab.kt.txt`.

## Test results
Cloud container, 28 Dec 2026: `testDebugUnitTest assembleDebug assembleBench` successful, 4,817 tests, 0 failed, 3 skipped; check scripts clean. Media3 engine
with `GateDataSource`, `ConnectionGate` and `QuietLimit` of the app and a local server with one connection (one run each; the watchdog is rebuilt there):
old connection counted for 2 s: picture after 4 s, later jumps 4 s, none refused; "Resume" at such a server starts; 20 s with four jumps: 29 s, at the last
place; 25 s that start anew: 59 s; always refused: ends after 58 s; silent server with a jump every 10 s: buttons after 62 s, after a further jump 31 s more; server without
a limit: every jump about 1 s, no pause. Both new lines of the loading sign were drawn in French and looked at. **Not device tested**; release build not run.

## Status
Done; device test open (steps in B-970).
