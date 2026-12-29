# T-682 One app is heard at a time

**Status:** done in code, not device tested. Ordered by the repository owner on 29 Dec 2026.

**Goal:** The player asks the system for the sound (UP-05).

**Solution and causes:** `docs/audit/jumps-names-sound-2026-12-29.md`.

**Affected files:** SoundFocus.kt, PlayerHandover.kt, PlayerScreen.kt, DualView.kt and their tests.

**Risks:** An app that takes the sound for good pauses the title until Play. A box that refuses the sound plays as before.

**Tests:** T552, B-998. 5,006 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean. Laboratory (the real player screen): short loss and return, Play during a short loss, loss for good and Play, a device that refuses the sound.
