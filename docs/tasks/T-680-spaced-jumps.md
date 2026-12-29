# T-680 Spaced presses are one jump

**Status:** done in code, not device tested. Ordered by the repository owner on 29 Dec 2026.

**Goal:** Presses with short pauses in a movie, an episode or catch-up must not open a connection each (MJ-03).

**Solution and causes:** `docs/audit/jumps-names-sound-2026-12-29.md`.

**Affected files:** SeekSettleLogic.kt, PlayerScreen.kt and their tests.

**Risks:** A single press outside of what is loaded starts 0.25 s later than before.

**Tests:** T550, B-996. 5,006 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean. Laboratory, ten presses about 0.8 s apart on a limited line: 2 new connections, 5 with the old waiting time.
