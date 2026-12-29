# T-661 AVI over 1 GB, and incomplete AVI files

**Goal:** Approved by the repository owner on 29 Dec 2026 (FR-02 of `docs/audit/formats-remaining-2026-12-29.md`): an AVI in several parts plays to its end and can jump everywhere. A film that ends before its announced end is not marked as watched.

**Cause:** Behind the first GB such files go on in further parts ("RIFF ... AVIX"), which Media3 never reads. **Found while testing:** the rule of T-653 for incomplete files never took effect, because the player showed the last picture until the announced end and stood at the full length then.

**Affected files:** `AviPartsLogic.kt`, `AviPartsReader.kt` (new), `AviIndexExtractor.kt`, `NoJumpLogic.kt` (`KeptPlace.length`, `fullOf`), `PlayerScreen.kt` (three places).

**How:** Media3 reads the header; the film data of all parts are read by `AviPartsReader`. A jump reads the small index of its part (8 bytes per piece: up to 1 MB for a part of one hour), which is kept. When the pictures end more than a minute and 5 % before the announced end, the reader corrects the length: the player ends there, and the app stores the place against the announced length.

**Acceptance criteria and device steps:** B-979, T533.

**Risks:** Medium. Only files that have further parts and a usable list of indexes take the new path; all others are read as before. The corrected length applies to every AVI that ends too early. The start needs one request instead of three.

**Not covered:** a file in several parts without a list of indexes still ends after the first part; the title then keeps its place and is not watched.

**Test results:** a file of 4.98 GB in five parts made by ffmpeg: 3,232 of 3,232 pictures, 0 to 130 s, jumps to 40, 41, 70 and 97 % begin at a whole picture. The same file cut at 2.6 GB ends at 67.9 s. Small files in parts with XviD, DivX 3, H.264, MJPEG and MP3, DTS, PCM. Real player engine (`docs/testing/EndLab.kt.txt`): a cut film of 10 minutes ends at 6:11 where its data end, measured against 10:00. Unit tests and builds: see WORK_STATE.

**Status:** done, not device tested.
