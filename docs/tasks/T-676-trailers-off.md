# T-676 Trailers off for new installs

**Status:** done in code, not device tested.

**Goal:** Less load and one connection fewer on small devices.

**Origin:** Taken over from the original project `Emrodev/IPVIO-Stream` (GPL-3.0), its T-642 with its corrections. Chosen by the repository owner from `docs/audit/upstream-1.6-2026-12-29.md` (UP-08, first part).

**Affected files:** `General.kt`, `TrailerDefaultLogic.kt` (new), `BackupCheckLogic.kt`, `StyleLogic.kt`

An install that has settings already keeps trailers on, once, with the new marker `trailer_defaults_v2`; stored choices stay. Changed here: the "IPVIO" style holds the new default too, so applying it no longer switches the trailer on.

**Tests:** see TESTING T547 and the register entry B-993. 4,980 unit tests, 0 failed, 3 skipped (all four together); debug and bench builds and check scripts clean. Not device tested.
