# T-653 Files that cannot jump

**Goal:** Approved by the repository owner on 28 Dec 2026 after `docs/audit/no-jump-2026-12-28.md` (WD-03): AVI files start and jump where possible; where not, the
viewer is told and keeps the saved place.

**Affected files:** `AviIndexLogic.kt`, `AviIndexExtractor.kt`, `NoJumpLogic.kt`, `DictT653.kt` (new); `PlayerBuild.kt`, `PlayerScreen.kt`, `RemoteHub.kt`, `Lang.kt`.

**Acceptance criteria and device steps:** B-974, T528.

**Risks:** Medium, player core. Only files that Media3 recognises as AVI go through the wrapper; the guard against jumps applies to every movie and episode that
Media3 calls not seekable. A file with an index that is not announced needs two more requests at the start. An AVI whose recording was never closed
(sizes missing in the header) still does not play. No stored name or format changed.

**Test results:** real player engine with a local server, AVI files of 3 minutes: good index as before with the same 3 requests; index not announced: jump to
100 s right; announced but missing, and half a file: play (before: error). "Resume" at 100 s of files that cannot jump: starts at 0, the stored place stays 100 s; with an
index 100, 101, 102 ... Unit tests and builds: see WORK_STATE. XviD and DivX on a real decoder: not tested.

**Status:** done, not device tested.
