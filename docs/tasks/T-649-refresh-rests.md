# T-649 Playlist refresh rests while a title plays

**Goal:** No stutter and no second connection to the provider from a running refresh. Source: `docs/audit/weak-devices-solution-2026-12-28.md`.

**Affected files:** `RefreshRest.kt` (new), `PlaylistStore.kt`, `CatalogWriter.kt`, `MainActivity.kt`.

**Acceptance criteria and device steps:** see B-971.

**Risks:** Medium, playlist core (approved by the repository owner). A list whose download was cut off is never used: the load sees the end as a cancel, as with
"Cancel", and the marks about the provider's API do not change. New titles come after the player closes; a channel that runs all day holds the refresh back.
The TV guide (`Epg`) is not covered. Other playlists (`refreshOthersDue`) only wait between two lists, as before.

**Test results:** Real `PlaylistStore`, local provider, 6,000 movies, one run each, list from the API and from get.php:

| A title opens | Provider free after | After the player closed |
|---|---|---|
| during the download | 0.3 to 0.5 s | downloaded again, complete |
| at the first request | 0.3 to 0.5 s | downloaded again, complete |
| while the database is written | nothing open | goes on, downloaded once, complete |
| and the viewer reloads by hand | nothing open | reload done after 0.4 to 0.5 s, during the title |
| and the app goes to the background | nothing open | refresh ends by itself, complete |

The mark of the API was the same afterwards in every case.

**Documentation:** CHANGELOG, BEHAVIOUR-REGISTER and TESTING (B-971, T525).

**Status:** done, not device tested.
