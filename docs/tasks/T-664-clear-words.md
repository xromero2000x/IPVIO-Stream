# T-664 Clear words: no sound, unreadable file, DTS in TS

**Goal:** Approved by the repository owner on 29 Dec 2026 (FR-08, FR-10, FR-11 of `docs/audit/formats-remaining-2026-12-29.md`, plan `docs/audit/formats-plan-2026-12-29.md`): a movie or an episode never stays silent without a word, and a file the player cannot read offers another player.

**What changed:**

1. A title without a sound track the reader knows, or whose sound no decoder takes: with "Switch automatically on problems" on, another version in the same language at the same place (at most two per title, the next episode takes it at once). Otherwise the title is held with "Other source", "External player", "Play without sound" and "Back" when it has other sources, else a notice. Told once per file. Simple Mode has no list of sources and is not held.
2. Movies and episodes say "title" instead of "channel". Plain AAC is called "AAC". The texts for channels stay.
3. "External player" also in the message of a movie or an episode the player cannot read (the errors that get the help code "format").
4. DTS in TS files for movies and episodes. The flag of Media3 is set for each connection; Live TV and catch-up keep it off.

**Guard for step 4:** in some American recordings the number for DTS stands for subtitles. Media3 would wait for sound that never comes and the movie would not start. After 8 MB really read such a track counts as unknown sound. The first version measured the place in the file; Media3 looks at the end of the file first, so in every TS over 8 MB the AC-3 sound was lost too. Found in the laboratory, now `TsSpliceLogic.BytesRead` with a test.

**Affected files:** `AudioCheckLogic.kt`, `PlayerRecoveryLogic.kt`, `PlayerScreen.kt`, `PlayerOverlays.kt`, `PlayerBuild.kt`, `TsSpliceExtractor.kt`, `TsSpliceLogic.kt`, `PlayerHandover.kt`, `DictT664.kt` (new), `Lang.kt`.

**Acceptance criteria and device steps:** B-980, T534.

**Risks:** Low. A film that is silent on purpose is told once too, and changes its version up to twice when it has several. A TS movie with AC-3 and DTS now has both; the player may choose DTS, which the decoder in the app plays when the device does not. A DTS track with damaged frame headers can end a TS movie with an error, because the DTS reader of Media3 does not check them.

**Test results:** `docs/testing/SoundLab.kt.txt`. Reader: DTS in TS found for movies, not for channels; AC-3 kept beside it; a track that never says what it is does not stop a 30 MB file. Real player screen: notice without other sources, two silent versions tried and then the box, "Play without sound" goes on, change to a version with sound, old FLV with "External player". Unit tests and builds: see WORK_STATE.

**Status:** done, not device tested.
