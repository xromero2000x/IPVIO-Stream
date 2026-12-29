# T-656 Sound of AVI files

**Goal:** Approved by the repository owner on 29 Dec 2026 after `docs/audit/no-picture-silent-avi-2026-12-29.md`: AVI files with AC-3, MP3 or MP2 sound are heard. Closes a gap of T-653 (no index and sound counted in bytes).

**Affected files:** `AviSoundLogic.kt`, `AviSoundTrack.kt` (new), `AviIndexExtractor.kt`.

**Acceptance criteria and device steps:** B-975, T529.

**Risks:** Medium, player core: the sound of every AVI takes a new path. Guard: without recognised frames the pieces pass unchanged. Damaged sound in the middle of a file shifts the sound until the next jump. AAC with the extensible header is still not read. No stored name or format changed.

**Test results:** AVI files of 30 s cut like those of older programs, real player engine, then libavcodec 61.3: clean sound AC-3 5.1 29.9 s (Media3 alone 0.4 s), MP3 29.9 s (0.5 s), MP2 and the extensible header 29.9 s (none). Times right without an index and after a jump. A wrong
sound name in the header, and a file without sound data, start as before. Unit tests and builds: see WORK_STATE.

**Status:** done, not device tested.
