# T-652 Loading sign: percentage and plain sentences

**Goal:** Ordered by the repository owner on 28 Dec 2026: people should understand the loading sign of movies and episodes. A percentage and sentences instead
of megabytes, speeds and seconds. No percentage before the app really knows one: a circle that turns is better than a number that stands still.

**Affected files:** `LoadSignLogic.kt`, `PlayerLoadSign.kt`, `DictT647.kt`, `PlayerScreen.kt` (one call). When playback starts is unchanged.

**Acceptance criteria and device steps:** see B-969.

**Risks:** Low, display only. The amount and speed are no longer visible for a diagnosis; the "Jump:" line in Diagnostics keeps them. The texts of T-647
"received", "speed" and "no data" were removed (never released).

**Test results:** cloud container, `testDebugUnitTest assembleDebug assembleBench` successful, 4,830 tests, 0 failed, 3 skipped; the check scripts are clean. Box
drawn in French and looked at. Media3 engine with a local server, a jump each: slow line 17, 38 ... 97 %, picture after 5 s; server that cannot jump 4, 10 ...
98 %, picture after 18 s; silent server: the circle turns, "Connecting to the server", from second 5 "The server is taking longer to respond", no percentage.

**Documentation:** CHANGELOG, BEHAVIOUR-REGISTER B-969, TESTING T523, PLAYER.md, DESIGN.md, WEBSITE.md.

**Status:** done, not device tested.
