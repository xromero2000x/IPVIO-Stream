# T-650 Test build measures only when asked

**Goal:** A test app that is just installed is as fast as the build for users. Source: `docs/audit/weak-devices-solution-2026-12-28.md`.

**Affected files:** `TestBuildLogic.kt`, `StartPerf.kt`, `StallPerf.kt`, `LoadProfile.kt`.

**Acceptance criteria and device steps:** see B-972.

**Risks:** None for users. A measurement without the property shows nothing; the scripts send it.

**Test results:** Rule only; the gain on a TV is not measured (on the weak emulator the samples took 651 of 2,432 s).

**Documentation:** CHANGELOG, BEHAVIOUR-REGISTER and TESTING (B-972, T526).

**Status:** done, not device tested.
