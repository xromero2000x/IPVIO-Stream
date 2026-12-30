# T-713 to T-715 Unchanged list, small first load, the viewer's languages first

Ordered by the repository owner on 30 Dec 2026. Findings and numbers: `docs/audit/small-devices-2026-12-30.md`.

## Change

- **T-713** `ListSignatureLogic.questionOpen`, used in `PlaylistStore.sameListAsStored`: "no language chosen yet" switches the short cut for an unchanged list off only where the app would really ask.
- **T-714** `CatalogModeLogic.smallFirstLoad`, used in `PlaylistStore.buildOnce`: slow cores and a list of unknown size start with the small window. `DevicePerf.slowCores` can be read by the other files.
- **T-715** `LangFirstLogic`; `CatalogModeLogic.Window` and `windowSql` (own languages first, the others keep at least a quarter only when the own ones fill the rest); `HomeDb.newest`, `HomeScreen.newRow` and `Boomer.kt`. No stored format changes.

## Checks

- 5,100 unit tests, 0 failed, 3 skipped (`LangFirstLogicTest` is new); debug and bench builds green. Check scripts clean.
- Measured in Robolectric with the owner's list, see the audit. Not device tested.

## Known limits

- A window stored by an earlier version stays until the list changes.
- After the audio or app language is changed, the titles in memory follow at the next load of a changed list. The row on Home follows at once.

Device steps: B-312, B-1016, B-1017.
