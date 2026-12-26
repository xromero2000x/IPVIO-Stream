# T-636 – Playlists are refreshed at every start

## Goal
The latest titles are there when the app is opened. Ordered by the repository owner; replaces the default of T-009.

## Audit
1. The default was "Daily", due at 04:00.
2. `General.init` turned a stored "At every start" into "Daily" once, so a new default alone would not have reached existing installs.
3. The silent refresh waited at least 60 s after Home, 20 s without a key and up to 10 minutes. With "At every start" that is too late.
4. A TV box keeps the app in memory. Opening it again is not a start, and with "At every start" there is no hourly job either: the list could
   have stayed old for days.
5. Already good: the stored list shows at once, a failed download keeps it, an unchanged list file is not read again, playback is never
   disturbed.

## Changes
- `General.kt`: default 0, one-time switch `refresh_start_v3` (new key; the old marker `refresh_daily_v2` is no longer used).
- `RefreshCalmLogic.kt`, `PlaylistStore.kt`: short wait for this plan.
- `PlaylistRefreshLogic.kt`, `Nav.kt`, `MainActivity.kt`, `StartupLogic.kt`: refresh when the running app is opened again, at most every 30 minutes.

## Risks
- More traffic: the whole list at every start. A portal (Stalker) needs many requests for it; there "Daily" is the better choice (Settings, or
  the plan of the playlist).
- The refresh runs earlier, so a weak stick may be slower during the first minute. Not measured.
- Someone who chose "Daily" on purpose has to choose it again once.
- The refresh after coming back runs like the hourly job, without the pauses for keys.

## Acceptance criteria
The steps of B-957 pass.

## Test results

Cloud container, JDK 25, 26 Dec 2026: `testDebugUnitTest assembleDebug` successful, 4,738 tests, 0 failed, 3 skipped, debug APK built.
ui-check, focus-check, untranslated-check, english-check and behaviour-check clean. **Not device tested**, no screenshots, release build and
lint not run.

## Status
Implemented, waiting for the device test.
