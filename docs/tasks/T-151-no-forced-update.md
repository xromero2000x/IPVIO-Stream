# T-151 – No forced update window

Status: implemented 2026-12-08, released in 1.5.7 (versionCode 23). Not compiled, not device tested.

## Goal

Customers complained about being forced to update. The app must never push an update on its own. The only way to update is the button "Check for updates now" in Settings > About (maintainer decision, removal of behaviours approved by the maintainer, CLAUDE.md section 6).

## Cause

- `UpdatePromptHost` (UpdatePrompt.kt) opened a full-screen "Update available" dialog above every screen, also during playback, as soon as `AppUpdate.startCheck` found a newer version (15 s after every start).
- `update.json` could mark an update as required (`mandatory`, `minSupportedCode`): the dialog then had no "Later" button.
- The bell showed an update line and a red dot; a known update was restored after a restart.

## Changes

| File | Change |
|---|---|
| `MainActivity.kt` | `UpdatePromptHost()` and the start check (`AppUpdate.startCheck`) removed; "What's new" no longer waits for the update dialog |
| `AppUpdate.kt` | removed `promptDismissed`, `auto`/`setAuto`, `firstCardSeen`/`markFirstCardSeen`, `autoCheck`, `startCheck`, the stored known update (`remember`/`restore`) and `isRequired`; `UpdateInfo` lost `minSupportedCode` and `mandatory` |
| `Round17Logic.kt` | `UpdateLogic.isRequired` removed; `Manifest` still parses both fields so the file format is unchanged |
| `Header.kt` | bell: no update line, no red dot for an update |
| `SettingsHub.kt` | switch "Check for updates automatically" removed; "Check for updates now" and "Download and install" stay |
| `StartupLogic.kt` | `UPDATE_CHECK_DELAY_MS` removed from the start order |
| deleted | `UpdatePrompt.kt`, `UpdateCard.kt`, `UpdateCardLogic.kt`, `UpdateCardLogicTest.kt` (the card was no longer mounted since T-140) |
| tests | `UpdateLogicTest` (required-update test removed), `StartupLogicTest` (update delay test removed) |
| docs | `BEHAVIOUR-REGISTER.md` (B-144 new, B-077 marker removed, T-140 note), `FEATURES.md`, `RELEASE.md`, `CHANGELOG.md` |

Not changed: the SharedPreferences store `ipvio_upd` and its keys. `auto`, `known`, `last_start` and `first_card_seen` are no longer read or written; old values stay. Dictionary rows of the removed texts stay (UI strings are protected). `release.yml` still writes `"mandatory": false` and `"minSupportedCode": 0`, which older app versions need.

## Acceptance criteria

1. No update window at any time, also while a channel plays and after a restart.
2. No update line and no update dot in the bell.
3. No first-start update card, no switch "Check for updates automatically".
4. Settings > About > "Check for updates now" finds a newer release; "Download and install" checks the SHA-256 and signer and opens the installer.

## Risks

- Users update less often. A broken release can no longer be forced away (maintainer decision).
- Older installed versions keep their own window until they are updated to 1.5.7.

## Test results

- `UpdateLogicTest` (15 tests) ran in a separate JVM Gradle project: passed. The Android build and the other tests did not run here (no Android SDK).
- `behaviour-check.sh`: 320 markers, 0 missing. `protected-check.sh HEAD`: no change in protected identifiers.

## Device test steps

See B-144 in `docs/BEHAVIOUR-REGISTER.md`.
