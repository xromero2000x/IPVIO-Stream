# T-642 – Big picture shows only the latest additions

## Goal
Ordered by the repository owner on 26 Dec 2026: the slideshow at the top shows only the latest additions, no trending titles.

## Cause of the old choice
Up to 8 trending titles came first, then the end of the playlist (`rowMovies.takeLast`). That end is not always the newest: in the database
mode it is only the part of the list in memory. The rows "Recently added" already have the right order.

## Changes
- `HomeSnapshotLogic.kt`: `heroCandidates` takes the lists of the two rows, movie and series in turn, 24 titles at most.
- `HomeScreen.kt`: Home, Movies, Series and the Anime and Kids hubs use these lists.

## Not changed
Number of pictures (6), "Banner changes" setting, the rule that a title needs a wide picture, the trending row, stored files and formats.

## Risks
Titles with a stored picture still come first, so a title added just now can be missing until its picture was loaded once. With fewer than six
pictures among the 24 titles the slideshow is shorter.

## Documentation
CHANGELOG, BEHAVIOUR-REGISTER B-964 (B-291 and B-385 adjusted), TESTING T518, WEBSITE.

## Test results
Cloud container, JDK 25, 26 Dec 2026: `testDebugUnitTest assembleDebug assembleBench` successful, 4,777 tests, 0 failed, 3 skipped;
behaviour-check, ui-check, focus-check, untranslated-check and protected-check clean. **Not device tested**; release build and lint not run.

## Status
Done; device test open.
