# T-684 Storage full: the playlists are not lost silently

**Status:** done in code, not device tested. Ordered by the repository owner on 29 Dec 2026.

**Goal:** PP-04 of `docs/audit/playlist-protection-2026-12-29.md`: a failed write of the playlists only went to the report.

**Solution:** Below 20 MB of free storage the stored pictures are deleted (they load again), then the playlists are written once more. Still no room: message, line in Settings > Playlists, a new try with every change and every return to the app. A playlist being added keeps its note, so the next start goes on with it.

**Affected files:** ShortListLogic.kt (`ListWriteLogic`), DictT683.kt, PlaylistStore.kt, SettingsHub.kt and tests. New stored value `lists_write_again` (a counter, only after a failed write).

**Risks:** When not even the note of the playlist could be written, closing the app still loses the new playlist; the message says so before.

**Tests:** T553, B-1000.
5,016 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean; laboratory 4 of 4.
