# T-711 Held arrows on Home and in the title pages

Ordered by the repository owner on 30 Dec 2026 (OP-04 of `docs/audit/optimisation-2026-12-30.md`, `TECH-DEBT.md` 25 a).

## Change

- `HeldRows.kt`: `Modifier.heldArrows`. A held arrow moves at most every 80 ms, the rate of the channel lists (T-506). A press is never taken away. The time of the key counts, not of its arrival: on a slow device repeats wait in a queue and would all pass late.
- `HomeScreen.kt`: the rows of Home, Movies, Series, Favorites, My list and History. Not the settings (sliders), Live TV and the category page (they have their own).
- `BrowseScreen.kt`: the grid and the title row behind "Show all".

## Checks

- Robolectric with a real row (`docs/testing/HeldRowsLab.kt.txt`): five quick presses are five steps; one second held is 11 steps instead of 21, although all repeats were handled in one go.
- 5,091 unit tests, 0 failed, 3 skipped; `focus-check.py` clean. Not device tested.

Device steps: B-1015.
