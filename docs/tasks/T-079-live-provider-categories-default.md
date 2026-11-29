# T-079 Live TV: provider categories by default

## Goal

Fork owner's wish (16 and 29 Nov 2026): Live TV shows the provider's own categories (for example "FR 🎬 GENERALE FHD",
"FR 🎬 SPORTS") without a visit to the settings. The automatic genre categories crowded them out.

## Findings

- Since #96 the switch "Genre categories in Live TV" (`LiveSettings.genres`, key `genres` in the Live TV preferences)
  hides the genre categories in the category column. Its default was `true`.
- The Live TV start view (`LiveHome` in `LiveTab.kt`) kept showing the genre rows when the switch was off.

## Change

- `LiveTimeshift.kt` (`LiveSettings`): default of `genres` is `false`. Users who changed the switch keep their choice.
- `SettingsReset.kt`: the Live TV page reset sets the switch to `false` (the new default).
- `LiveGenreLogic.kt`: new pure function `providerRows(order, hidden, groups)`.
- `LiveTab.kt`: with the switch off, the start view shows one row per provider category in the order of the category
  column (no genre keys, no hidden and no adult categories). Row keys carry the index, because a provider category may
  have the same name as a fixed row ("Favorites").
- `LiveGenreLogicTest.kt`: two tests.

## Risks

Visible change for existing users who never touched the switch: the genre categories disappear until they switch them on.

## Acceptance criteria

1. Fresh install or untouched switch: Live TV lists the provider categories right after "All channels"; no genre categories.
2. The start view of Live TV shows rows named after the provider categories, in the column's order.
3. Switch on: genre categories and genre rows are back as in 1.5.2.
4. Live TV page reset: switch off again.

## Test results

`./gradlew testDebugUnitTest assembleDebug` run by the assistant on 29 Nov 2026 (result in the commit message). Not tested on a device.

## Status

Implemented, waiting for the device test.
