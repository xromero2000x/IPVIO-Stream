# T-721 Movies and episodes are loaded ahead on the storage

Ordered by the repository owner on 30 Dec 2026 ("code the solution, audit everything first"), after `docs/audit/movie-stops-2026-12-30.md`. Decision record: ADR 0014.

## Goal

No stop during a movie or an episode as long as the server sends enough on average, and an honest question when it does not.

## Change

- `FilmReserve.kt` (new, no Android): one connection loads up to about 10 minutes (608 MB) ahead into files of 16 MB; the player reads from them. The files have no name on the storage, so they vanish with the app. A connection that ends is replaced while the reserve plays. No room, a write error or a write that hangs switch it off for this title; the player goes on over its own connection.
- `FilmReserveLogic.kt` (new, no Android): sizes, how much is waited for (15 s, up to 60 s on a tight line; after a stop 15 / 30 / 60 s), when the server counts as too slow, the line for Diagnostics.
- `ReserveDataSource.kt` (new): puts the reserve between player and network. Downloads, HLS, DASH, Live TV, catch-up and channels do not use it.
- `OnDemandLoadControl.kt`: a movie loads into the memory without a rest; start and refill count memory and storage together.
- `ConnectionGateLogic.kt`: a learned pause (T-648) that was accepted at once is halved next time.
- `PlayerBuild.kt`, `PlayerScreen.kt`: one reserve per player; ends with the title, with the player and in the background; dropped when the file cannot be read or the viewer picks "Try again".
- `PlayerOverlays.kt`, `PlayerRecoveryLogic.kt`, `DownloadUi.kt`: the question "This title arrives more slowly than it plays." with "Load ahead", "Watch now", "Other source", "Download".
- `Playback.kt`, `SettingsHub.kt`, `SettingsReset.kt`: switch "Load movies and series ahead" (new key `film_reserve` in `ipvio_playback`, on by default).
- `DictT721.kt`: 7 texts in 16 languages.

## Limits

- A server that sends less than the film needs for its whole length cannot be hidden: the missing time is waited for once, or in stops.
- 400 MB of the storage always stay free. With less than about 464 MB free there is no reserve, only the memory as before.
- A film is written to the storage once while it plays. How long the storage of a cheap TV lasts under this is **unverified**; the switch turns it off.
- The start takes a few seconds longer than before.

## Risks

Player core. A fault in the reserve would show as a movie that does not start or stops with an error; the switch in the settings brings back the way before T-721.

## Checks

See the entry in `WORK_STATE.md`. Not device tested.
