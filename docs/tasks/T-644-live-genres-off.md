# T-644 – Genre categories in Live TV off by default

## Goal
Ordered by the repository owner on 26 Dec 2026: "Genre categories in Live TV" is not on for a new install.

## Changes
- `ViewDefaultsLogic.LIVE_GENRES`, used by `LiveSettings` (`LiveTimeshift.kt`) and `SettingsReset.kt`.

## Not changed
The switch, its stored key, the genre categories themselves, the genres of movies and series.

## Risks
An update also changes installs where no Live TV setting was ever changed. The Live TV settings are stored together, so where one of them
was changed, the old value of the switch (on) is stored and stays until the user switches it off or uses "Reset".

## Documentation
CHANGELOG, BEHAVIOUR-REGISTER B-966, TESTING T520, WEBSITE.

## Test results
Cloud container, JDK 25, 26 Dec 2026: `testDebugUnitTest assembleDebug assembleBench` successful, 4,781 tests, 0 failed, 3 skipped;
behaviour-check, ui-check, focus-check, untranslated-check and protected-check clean. **Not device tested**; release build and lint not run.

## Status
Done; device test open.
