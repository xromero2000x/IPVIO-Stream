# T-643 – New defaults: grid, straight to the categories, menu with text

## Goal
Ordered by the repository owner on 26 Dec 2026: the three existing settings are on for a new install. Only the defaults change.

## Changes
- `ViewDefaultsLogic.kt` (new, pure): the three values. Used by `BrowsePrefs`, `General`, `SidebarPrefs` and `SettingsReset`.
- `StyleLogic.kt`: the style "IPVIO" holds the app's defaults, so it has the menu text on; the other styles keep the value they had.
- On phone and tablet the menu text stays off: the closed menu there has the names below the icons, and the open one would take much of
  an upright screen.

## Not changed
Preference names and keys, stored choices, the switches themselves.

## Risks
- An update also changes installs where the user never touched the setting (nothing is stored then).
- The start pages of Movies and Series with the big picture are reached with Back (the first press goes to the filter row of the categories).
- The menu takes about 12 % of the width instead of 4 %; the channel cards on Home are narrower and use their compact form.
- Choosing the style "IPVIO" on a phone switches the menu text on, like the style "Soft" did before.
- Known, not part of this task: opening Movies while only the home snapshot is there, without a readable database, stays on the start page.

## Documentation
CHANGELOG, README, BEHAVIOUR-REGISTER B-965, TESTING T519, WEBSITE.

## Test results
Cloud container, JDK 25, 26 Dec 2026: `testDebugUnitTest assembleDebug assembleBench` successful, 4,780 tests, 0 failed, 3 skipped;
behaviour-check, ui-check, focus-check, untranslated-check and protected-check clean. Pictures of the real app code (Robolectric) without any
stored setting: menu with text on Home, Movies opens its categories. **Not device tested**; release build and lint not run.

## Status
Done; device test open.
