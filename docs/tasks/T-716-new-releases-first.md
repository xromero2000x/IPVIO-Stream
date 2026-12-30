# T-716 New releases first

Approved by the repository owner on 30 Dec 2026. Audit and numbers: `docs/audit/small-devices-2026-12-30.md`.

## Change

- `NewReleaseLogic.kt`: recognises the category by whole words in its name, the place of a title in memory, the row, the banner.
- `CatalogModeLogic.Window`, `windowSql`, `Catalog.windowRows`: new releases of the viewer's languages, their other titles, English, the rest. A list without a title in the viewer's languages goes by date as before.
- `HomeDb.newReleases`, `HomeScreen.kt`, `HomeLayout.kt`, `StudioLogic.kt`: blocks `relm` and `rels`; the home snapshot holds their titles.
- `DictT716.kt`: three texts in 16 languages, not checked by native speakers; ready texts written again.

## Limits

- A category with another name (for example only a year) is not recognised.
- "Show all" opens one category. When a list has several, the one with most titles of the row.
- Simple mode and the Movies and Series pages have no such row; their banner follows the rule.

## Checks

See `WORK_STATE.md`. Not device tested. Device steps: B-1018.
