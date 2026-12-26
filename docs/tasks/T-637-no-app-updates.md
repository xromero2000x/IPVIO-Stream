# T-637 – The app does not update itself

## Goal
No update search, no update window, no setting for it. Ordered by the repository owner.

## Audit
- The app asked GitHub at every start (at most every 10 minutes), on by default. The address is the original project, not this repository, so
  a build of this repository would have been offered a foreign version. Android refuses it when the signing key differs.
- Places: start window, bell, Settings > Updates, its search results, a row in About, "What's new" after an update, install permission.
- "Reset all settings" switched the search on again, so switching it off by hand would not have lasted.

## Changes
- `AppUpdate.kt`: one switch, `ENABLED = false`, checked before every request and download; an old downloaded APK is removed.
- `MainActivity.kt`, `SettingsHub.kt`, `WhatsNew.kt`: nothing leads to updates any more. `AndroidManifest.xml`: `REQUEST_INSTALL_PACKAGES` removed.

One switch instead of deleting the files: no request can slip through, and changes of the original project still merge.

## Not changed
Stored settings in `ipvio_upd`, dictionaries, page numbers of the settings, the file provider in the manifest (unused now), the release workflow.

## Risks
- Fixes, also for security, no longer arrive by themselves.
- `protected-check.sh` reports the removed permission, so a pull request needs the maintainer's word on it.

## Acceptance criteria
The steps of B-958 pass.

## Test results

Cloud container, JDK 25, 26 Dec 2026: `testDebugUnitTest assembleDebug` successful, 4,738 tests, 0 failed, 3 skipped, debug APK built.
ui-check, focus-check, untranslated-check, english-check and behaviour-check clean. **Not device tested**, no screenshots, release build and
lint not run.

## Status
Implemented, waiting for the device test.
