# T-634 – Category rows newest first

## Goal
In Movies and Series every category shows the titles added last first.

## Finding
The pages under Categories already open with "Recently added" (B-422). The category rows on Home, Movies and Series did not: they showed the
first 60 titles in playlist order.

## Changes
- `RecentSortLogic.kt`: `categoryRows`, the newest titles per group.
- `HomeScreen.kt`, `HomeDb.kt`: made in the background with the Home data, shown by the rows. `HomeParts.kt`: the 60 is now a named constant.

## Not changed
Stored settings, a sort the user chose, the order of the categories, the lists behind "Show all".

## Acceptance criteria
The steps of B-955 pass.

## Risks and limits
- Without an added date from the provider (many M3U lists) the last entries of the playlist count as the newest.
- Database mode: provider rows hold the titles in memory (the newest of the whole playlist), as before.
- One more pass over each group per Home build, in the background. Not measured on a device.

## Documentation
CHANGELOG, BEHAVIOUR-REGISTER B-955, TESTING T509. No website page affected.

## Test results
Cloud container, JDK 25, 26 Dec 2026:
- `testDebugUnitTest assembleDebug`: successful, 4,729 tests, 0 failed, 3 skipped, debug APK built.
- behaviour-check, ui-check, focus-check, untranslated-check, protected-check and english-check: clean.
- **Not device tested.** Release build and lint not run.

## Status
Implemented, waiting for the device test.
