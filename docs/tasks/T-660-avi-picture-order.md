# T-660 AVI: order of the pictures

**Goal:** Approved by the repository owner on 29 Dec 2026 (FR-01, FR-09 of `docs/audit/formats-remaining-2026-12-29.md`): AVI films with B pictures play all their pictures; DTS sound in an AVI is whole.

**Cause:** An AVI stores no times. Media3 numbers the pictures in the order of the file, but a B picture stands behind the later picture it is built from. That later picture came too late at the exit of the decoder and was dropped.

**Affected files:** `PictureOrderLogic.kt`, `AviPictureTrack.kt` (new), `AviSoundLogic.kt`, `AviSoundTrack.kt` (DTS), `AviIndexExtractor.kt`.

**Acceptance criteria and device steps:** B-977, T531.

**Risks:** Medium, player core: every AVI picture goes through the new class. The data are not copied or changed, except that two pictures in one piece ("packed" files) are handed over one by one. Guard: a picture without a recognised mark keeps its time; times that are right already are not touched.

**Cost on a weak device:** a look at the first 4 KB of each picture. One picture more waits in the buffer.

**Test results:** `docs/testing/OrderLab.kt.txt` and `order-check.py` (libavcodec), from the start and after four jumps: XviD without, with one and with two B pictures, packed files, H.264 with B pictures: every picture leaves the decoder in rising times, 0 back. DTS: 1,125 whole frames, 0 to 11.99 s of 12 s. Unit tests and builds: see WORK_STATE.

**Status:** done, not device tested.
