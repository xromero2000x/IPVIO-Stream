# T-153 – M3U titles cut at a comma

Status: implemented 2026-12-08, released in 1.5.7 (versionCode 23). Not compiled, not device tested.

## Goal

Show the whole title of an M3U entry: "Twilight, chapitre 2 : Tentation", not "chapitre 2 : Tentation". Movies, series and channels. Ids must not change.

## Cause

`Models.kt` (`entries`) took the name with `substringAfterLast(',')`. A comma in the title cut everything before it.

## Changes

| File | Change |
|---|---|
| `M3uNameLogic.kt` (new) | `legacyName` (the old rule), `title` (text after the first comma outside double-quoted or `='…'` values; falls back to the old rule for an unclosed quote or attributes after the comma), `seriesTitle` |
| `Models.kt` | `Entry` gets `title`; movies and channels show `title`; a series shows the head of the title in front of its old name. Kind, season/episode, language and the series key still use the old name |
| `M3uNameLogicTest.kt` (new) | 6 tests |

Ids: movies and channels use the hash of the address (unchanged); series use the key from the old name (unchanged). Favorites, history, resume points and My list keep working. Xtream and Stalker lists already replace a comma in names by "‚" and are unchanged.

## Acceptance criteria

1. A movie "Twilight, chapitre 2 : Tentation" shows the whole title.
2. A series "Law & Order, SVU S01E01" shows "Law & Order, SVU".
3. A favorite set before the update is still the same title.

## Risks

- Parser change in the IPTV core (CLAUDE.md section 5): small and limited to the shown title.
- Two different series with the same text after their last comma were already merged under one key; that stays (the first one's title is shown).
- The TMDB lookup uses the title, so a title that changed is looked up again (better match expected).

## Test results

- `M3uNameLogicTest` (6 tests) ran in a separate JVM Gradle project: passed. The Android build and the parser tests in the project did not run here (no Android SDK).
- `behaviour-check.sh`: 320 markers, 0 missing. `protected-check.sh HEAD`: no change in protected identifiers.

## Device test steps

See B-146 in `docs/BEHAVIOUR-REGISTER.md`.
