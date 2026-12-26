# T-645 – Categories asked for during the load open afterwards

## Goal
Asked for by the repository owner on 26 Dec 2026 (GA-02 in `docs/audit/general-2026-12-26.md`): Movies or Series chosen while the playlist is
loading must open the categories as soon as they are ready.

## Cause
1. `HomeScreen.kt` cleared `AppNav.pendingVodCats` first and then asked whether the page may open. Over the snapshot of the start page without a
   readable database the answer is no: only the message was shown, and nothing was left to try again.
2. The page was built in a scope of the whole screen. A menu entry chosen meanwhile did not stop it, so it could open over another area.

## Changes
- `HomeSnapshotLogic.openPendingCategories`: the rule, without Android.
- `HomeScreen.kt`: the request ends only when the page opens. It is built inside the effect, which another area cancels. The "Categories" button
  holds the request too when the page may not open yet; the message stays there.
- `MainActivity.goTab`: a held request does not open inside the appearance studio.

## Compared and not chosen
- Opening the page at once with the titles of the snapshot: it would show a small part of the playlist.
- Repeating the attempt with a timer: guesses the time, and works while nothing changed.

## Risks
Small. The hubs, the "Show all" lists and the settings are not touched. While a load goes on for long, the area shows its skeleton as before.

## Documentation
CHANGELOG, BEHAVIOUR-REGISTER B-967, TESTING T521. No website page is affected.

## Test results
Cloud container, 26 Dec 2026: `testDebugUnitTest assembleDebug assembleBench` successful, 4,783 tests, 0 failed, 3 skipped; behaviour-check,
ui-check, focus-check, untranslated-check, protected-check and english-check clean. The rule is covered by JVM tests; the screen itself was not
run. **Not device tested**; release build not run.

## Status
Done; device test open (steps in B-967).
