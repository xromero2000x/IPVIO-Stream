# T-647 – Loading sign of movies and episodes that always moves and says how far it is

## Goal
Approved by the repository owner on 28 Dec 2026 ("loading only"), after `docs/audit/player-loading-2026-12-28.md`: PL-01 to PL-05 for movies and series
only, with one version for a weak and one for a strong device.

## Changes
- `LoadSignLogic.kt` (new, no Android): pace, percentage, amount, `LoadSign` that follows one wait.
- `PlayerLoadSign.kt` (new): box with circle, percentage and line. `DictT647.kt`: five texts in 16 languages.
- `LoopAnimLogic.waitMode`, `rememberLoopPhase(waiting = true)`: a waiting sign never stands still. All other loops keep their rule.
- `OnDemandLoadControl.waitPercent`: how far the buffer is. It only reads; when playback starts is unchanged.
- `PlayerScreen.kt`: movies and episodes use the new sign, also while an automatic new attempt runs.

## Not part of it
Live TV, catch-up, circles of other pages; the pause before a new attempt and the limit of connections (T-648, not approved yet).

## Risks
Low to medium. The sign draws 8 times a second on a weak device while no film is decoded (calculated). The first start has no percentage until the first
film data is there.

## Documentation
CHANGELOG, BEHAVIOUR-REGISTER B-969 (and a note at B-321), TESTING T523, PLAYER.md, DESIGN.md, WEBSITE.md.

## Test results
Cloud container, 28 Dec 2026: `testDebugUnitTest assembleDebug assembleBench` successful, 4,806 tests, 0 failed, 3 skipped; behaviour-check,
ui-check, focus-check, untranslated-check, protected-check clean, english-check only one allowed translation key. Real circle on Robolectric: it turns with "Strong device" and with
"Weak device" (before: 0 degrees all the time). Media3 engine with a local server: jump on a slow line 9, 22, 34 ... 93 % until the picture; server that
cannot jump 6, 13, 20 ... 91 %; server without data "No data for 5 s" and on. The box was drawn in French and looked at. The marker of
`Mem.loadControl` in the register was adapted to two more parameters; its behaviour is unchanged. **Not device tested**; release build not run.

## Status
Done; device test open (steps in B-969).
