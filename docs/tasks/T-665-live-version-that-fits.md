# T-665 Live TV opens the version that fits the device

**Goal:** Ordered by the repository owner on 29 Dec 2026 (LT-01 of `docs/audit/live-tv-2026-12-29.md`): at most Full HD on a weak device, 4K stays in the menu.

## Audit

- `LiveBundleLogic` made the largest version the row of the channel list, and OK, Up, Down and the number keys all open rows. The device limit of movies was never asked.
- In the owner's list 177 of 1,341 rows opened in 4K. Now 145 of them open in Full HD or less; 32 exist in 4K only and stay.
- A version taken by hand has no row of its own: Up and Down then started again at the top of the list.

## Solutions compared

| Solution | Judgement |
|---|---|
| Change the address when a channel is opened | Every way in (list, keys, numbers, guide) needs it, and list, favourites and history would name another version than the one that plays |
| **Choose another row when versions are bundled** | One place; list, guide, zapping, favourites and history keep one and the same channel. Chosen |
| Remove 4K versions on weak devices | Takes something away from the viewer |

**Rule** (`LiveVersionLogic.limit`): "With several sources" set by the viewer wins ("Always the highest" = as before, "At most Full HD", "At most HD"). Automatic: Full HD on a weak device ("Weak device", or up to 2 GB, the rule of T-651), without a 4K screen or 4K decoder, or when the app has learned that 4K stutters; otherwise as before. When all versions are larger, the smallest is taken.

**Affected files:** `LiveVersionLogic.kt` (new), `LiveBundle.kt`, `LiveTab.kt`, `HomeScreen.kt`, `Boomer.kt`, `Playback.kt`, `PlayerScreen.kt` (row of a version taken by hand).

**Not changed:** favourites, own lists, search and recent channels open exactly the version they name. No stored data changes. A version taken by hand is not remembered as the row.

**Risks:** Low. A fast box with 2 GB opens Full HD instead of 4K: "Strong device" or "Always the highest" brings 4K back.

**Acceptance criteria and device steps:** B-983, T537.

**Test results:** `LiveVersionLogicTest`; all 1,867 channel names of the owner's list run through the app's code.

**Status:** done, not device tested.
