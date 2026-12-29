# T-683 Keep the good list

**Status:** done in code, not device tested. Ordered by the repository owner on 29 Dec 2026.

**Goal:** A valid but much shorter list of the provider must not replace the stored titles (PP-01), and "Reload playlist from scratch" must not leave an empty app (PP-02).

**Cause and solution:** `docs/audit/playlist-protection-2026-12-29.md`. The check stands in `PlaylistStore.buildOnce`, before the database is replaced, so it covers every download: start, "Reload", hourly job, playlists shown additionally, streamed Xtream loads. Rules in `ShortListLogic`.

**Changed against the proposal:** a kind counts as lost from 50 missing entries (not from a size of 100), so a small list is covered too. "From scratch" does not ask when there is little room: it then fails with the storage message and the stored list comes back.

**Affected files:** ShortListLogic.kt, DictT683.kt, PlaylistStore.kt, XtreamPipeLogic.kt, Lang.kt and tests. New stored value `good_<playlist>` in the preferences `ipvio`; it goes with the playlist.

**Risks:**
- A real cut of the provider's offer is shown after a day (three loads over at least 24 hours) or at once with "Reload playlist from scratch".
- The first load after this update only sets the numbers to compare with; so does the first load after languages or categories were changed.
- Not checked: Stalker portals and playlists added as a file.
- A refused Xtream list has already stored its dates of change for series: until the next good list, sorting series by "Last modified" can miss dates.

**Tests:** T553, B-999.
5,016 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean; laboratory 4 of 4.
