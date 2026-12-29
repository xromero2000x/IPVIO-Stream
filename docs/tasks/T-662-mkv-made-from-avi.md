# T-662 MKV made from an AVI

**Goal:** Approved by the repository owner on 29 Dec 2026 (FR-03 of `docs/audit/formats-remaining-2026-12-29.md`): XviD, DivX and similar pictures in an MKV are shown where the device has the decoder.

**Cause:** mkvmerge keeps the AVI name of the format. Media3 calls XviD and DivX 3 "unknown" and DivX "video/divx", which decoders do not name. Such files also carry the picture times of the AVI (T-660).

**Affected files:** `MkvPictureLogic.kt`, `MkvPictures.kt` (new), `CuelessMkvExtractor.kt`, `AviSoundLogic.kt` (table shared; set-up data that stand only in the header of an AVI now reach the decoder too).

**Acceptance criteria and device steps:** B-978, T532.

**Risks:** Low: only tracks that Media3 calls "unknown" or "video/divx" change. H.264 written in the other way (avcC inside an AVI header) stays as it was. DivX 3 now has its name; few devices have a decoder for it, then the message of T-654 names the format.

**Test results:** MKV files from XviD, DivX, DivX 3 and H.264: right format, all pictures in rising times from the start and after jumps, with and without set-up data in the header. A normal H.264 MKV is unchanged. Unit tests and builds: see WORK_STATE.

**Status:** done, not device tested.
