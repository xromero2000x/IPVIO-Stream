# T-674 Side menu with a remote on boxes without the Android TV mark

**Status:** done in code, not device tested.

**Goal:** The menu, and with it the settings, can be opened.

**Origin:** Taken over from the original project `Emrodev/IPVIO-Stream` (GPL-3.0), its T-670. Chosen by the repository owner from `docs/audit/upstream-1.6-2026-12-29.md` (UP-03).

**Affected files:** `Sidebar.kt`, `TouchLayoutLogic.kt`

Opening the bar replaced the entry that had just taken the cursor. On touch it no longer opens by itself; the names are below the icons there.

**Tests:** see TESTING T545 and the register entry B-991. 4,980 unit tests, 0 failed, 3 skipped (all four together); debug and bench builds and check scripts clean. Not device tested.
