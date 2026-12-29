# T-675 Sports Hub: the ESPN address that answers

**Status:** done in code, not device tested.

**Goal:** Games, tables and teams appear again where the old address is refused.

**Origin:** Taken over from the original project `Emrodev/IPVIO-Stream` (GPL-3.0), its T-664. Chosen by the repository owner from `docs/audit/upstream-1.6-2026-12-29.md` (UP-02).

**Affected files:** `EspnLogic.kt` (new), `SportData.kt`, `SportLeague.kt`, `SportMatch.kt`

"Top players" only for soccer: the other answers have up to 28 MB and no list the app can show, by the measurement of the original project. The address could not be asked from the working environment.

**Tests:** see TESTING T546 and the register entry B-992. 4,980 unit tests, 0 failed, 3 skipped (all four together); debug and bench builds and check scripts clean. Not device tested.
