# T-654 A picture the device cannot show

**Goal:** Approved by the repository owner on 29 Dec 2026 after `docs/audit/no-picture-silent-avi-2026-12-29.md`: no black screen with sound without a word, above all on weak devices.

**Affected files:** `NoPictureLogic.kt`, `DictT654.kt` (new); `PlayerScreen.kt`, `PlayerOverlays.kt`, `PlayerRecoveryLogic.kt`, `Lang.kt`; `PlayerRecoveryLogicTest.kt` (the list of all buttons is written out, because there are more now).

**Acceptance criteria and device steps:** B-976, T530.

**Risks:** Medium, player core. A device that reports its decoders wrongly holds a title that would play: "Play sound only" opens it as before. A decoder that delivers black pictures cannot be noticed. No stored name or format changed.

**Test results:** Real player screen with real files in a test environment that decodes only H.264 (`docs/testing/NoPictureLab.kt.txt`): a HEVC movie is held with the message, "Play sound only" by remote plays on, a HEVC movie with an H.264 version switches to it, without another usable version it is held with "Other source", an H.264 movie plays as before. Not seen there: a slow decoder, the next episode, the external player, a channel. Unit tests and builds: see WORK_STATE.

**Status:** done, not device tested.
