# T-635 – "Recently added" for Xtream lists without dates

## Goal
The latest titles come first also when the list has no added dates.

## Finding
A user's list (Xtream, saved as M3U, about 400,000 entries) has no date. Inside 47 of its 110 movie categories the order of the file is
mixed, so "last in the file" is not "newest". The stream numbers rise with every title added: 2026 films are nearly all in the highest 30 %.

## Changes
- `AddedOrderLogic.kt` (new): date, else the number in the address.
- `Models.kt`: the parser uses it for movies and episodes.

## Not changed
Storage formats, title ids, lists with dates, other M3U lists, the order of the playlist itself.

## Acceptance criteria
The steps of B-956 pass.

## Risks and limits
- An assumption about the panel: numbers are given in rising order. A provider that imports old titles again gives them new numbers.
- Several playlists of different providers without dates: their numbers cannot be compared with each other.
- A list already stored keeps its old order until it is read again.
- A playlist added as a file never gets new titles by itself; only an address or a login can be refreshed.

## Documentation
CHANGELOG, BEHAVIOUR-REGISTER B-956, TESTING T510. No website page affected.

## Test results
Cloud container, JDK 25, 26 Dec 2026:
- `testDebugUnitTest assembleDebug`: successful, 4,733 tests, 0 failed, 3 skipped, debug APK built.
- A second real list (109,288 entries, no dates): every movie and series got a number to sort by.
- `OldM3uParser` (the reference copy in the tests) got the same change of the date, because two comparison tests failed without it.
- behaviour-check, ui-check, focus-check, untranslated-check, protected-check and english-check: clean.
- **Not device tested.** Release build and lint not run.

## Status
Implemented, waiting for the device test.
