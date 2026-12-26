# T-640 – Title under every movie and series poster

## Goal
TI-01 to TI-04 of `docs/audit/posters-2026-12-26.md`. Approved by the repository owner on 26 Dec 2026.

## Changes
- `PosterCaptionLogic.kt` (new, pure): name without the provider's mark and year, second line "FR · 2023".
- `HomeParts.kt`: `PosterCaption` with a fixed height under `RowPosterCard` and `PosterTile`; the cursor sits on poster and text together, so
  both scroll into view. The placeholder no longer repeats the title.
- `BrowseScreen.kt`: room for the text (skeleton cards, cinema row). The category preview keeps its poster size: with two whole rows and
  their titles the posters were too small in the pictures, so the second row is cut until the cursor is on it.
- `Billboard.kt`, `BillboardLogic.kt`: the selected row on Home stands higher when it would end below the screen (`rowTop`).
- `DESIGN.md`: the rule "no title under the poster" is replaced.

## Not changed
Stored titles, keys, search, favourites, landscape cards, `PosterCard` (search, Discover, filmography), the player.

## Risks
Two more texts per card while scrolling, not measured on a device.

## Documentation
CHANGELOG, DESIGN, BEHAVIOUR-REGISTER B-962, TESTING T516, WEBSITE.

## Test results
Cloud container, JDK 25, 26 Dec 2026: `testDebugUnitTest assembleDebug` successful, 4,777 tests, 0 failed, 3 skipped (run before a last small
rewording of one condition in `Meta.kt`). behaviour-check, ui-check, focus-check, untranslated-check and protected-check clean. Pictures of the real app code
(Robolectric) of Home, Favorites, grid, cinema view, categories and large cards looked at. **Not device tested**; release build and lint not run.

## Status
Done; device test open.
