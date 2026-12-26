# T-641 – Poster search without the provider's mark

## Goal
PO-02, PO-03 (comparison), PO-05 and PO-06 of `docs/audit/posters-2026-12-26.md`. Approved by the repository owner on 26 Dec 2026.

## Changes
- `MatchLogic.kt`: `symbolMark` ("FR ★", "EN ✪", unknown codes only in capitals), `dashYear`, `yearOf`; `pick` uses the year after the dash;
  `missStands` and `hitStands` decide which stored entries are searched again.
- `Meta.kt`: `searchFirst` (name and year, then the name alone), `MATCH_V` 4. The stored index notes the search version of hits too (`v`, so far
  only for "not found"); older versions ignore it.

## Not changed
`Item.title`, `Item.year`, `Item.mk` and with them every stored key. Titles without a mark or a dashed year keep their stored data.

## Risks
- Cached data only. After the update the affected titles are searched once more, in the background and when a card shows them (with a TMDB key).
- A name TMDB does not have in the app's language still gets the first hit of that year, which can be wrong. Preferring the provider's picture
  then is open.

## Documentation
CHANGELOG, BEHAVIOUR-REGISTER B-963, TESTING T517, WEBSITE.

## Test results
Cloud container, JDK 25, 26 Dec 2026: `testDebugUnitTest assembleDebug` successful, 4,777 tests, 0 failed, 3 skipped (run before a last small
rewording of one condition in `Meta.kt`). behaviour-check, ui-check, focus-check, untranslated-check and protected-check clean. **Not device tested**. No real TMDB answer was checked: the credential of the environment is refused (401).

## Status
Done; device test open.
