# T-720 A channel that plays is left alone

Ordered by the repository owner on 30 Dec 2026 after the audit `docs/audit/live-switching-2026-12-30.md` ("code the rule").

## Change

- `LineLogic.kt`: `ReserveWatch.look(live = true)` counts only stops the viewer sees. Three within two minutes, or the second one while data keeps arriving too slowly. Movies are as before.
- `LiveVersionLogic.kt`: `wanted` (whether the viewer wants this very version) and `LivePicked` (picked versions, in memory only).
- `PlayerScreen.kt`: a wanted version is not replaced while its picture runs; at most one change per visit; without a first picture it is opened anew once before another version is taken; a rest of one second before another version (`ZapCalm.version`).
- `LiveTab.kt`, `SearchScreen.kt`, `MainActivity.kt`: a version picked in the menu of a channel, in the search or on the phone is noted.
- `DictT720.kt`: one message in 16 languages.

Nothing is stored, no preference changed. Behaviour: B-1021; B-984 and B-995 adapted.

## Limits

- On a line that is really too slow the viewer sees two or three stops before the app reacts.
- A gap in which the server sends nothing does not count, however often it happens: another version would not help.
- What was learned wrongly before stays until it runs out (the next day at the earliest) or "Reset" in the settings.
- Whether the provider still counts the old connection after one second is not known.

## Checks

See the entry in `WORK_STATE.md`. Not device tested.
