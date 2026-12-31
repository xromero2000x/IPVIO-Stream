# T-726 Review of the reserve on the storage

Ordered by the repository owner on 31 Dec 2026: think the storage for movies and series through, look for errors in what is written, then optimise.

## Read

`FilmReserve.kt`, `FilmReserveLogic.kt`, `ReserveDataSource.kt`, `OnDemandLoadControl.kt`, `GateDataSource.kt`, `HostFailover.kt`, `PlayerUaHttp.kt` and their callers in `PlayerScreen.kt`.

## Findings and changes

| ID | Finding | Change |
|---|---|---|
| FR-01 error | The loading thread of a film that was left kept waiting for a refusal to end (up to 30 s) and then opened a connection for it while the next film played. With one connection per account one of them is refused. | The thread is woken when it is no longer wanted; the wait ends with an exception, no connection is opened |
| FR-02 | A full reserve rested until 16 MB were played (34 s at 4 Mbit/s), read them, rested again. A server that closes resting connections costs a new one each time, and each can be refused | From 256 MB on the loading falls to the speed of the film before the room is used up |
| FR-03 | 4 times the need is little for a light film: 2 GB took about 24 minutes at 3.8 Mbit/s | At least 32 Mbit/s: about 10 minutes, if the server sends that much (calculated) |
| FR-04 | A slow storage was written to without a pause, which holds up the reads of the player | With 60 s ahead it rests as long as the write took |
| FR-05 | The loading had the same priority as the decoder | One step lower while 60 s are ahead |
| FR-06 | A jump out of the reserve gave up the whole place before as soon as 16 MB were needed | From its end, a piece at a time |
| FR-07 | Nobody could see whether the storage of a TV is quick enough | Diagnostics: longest write and read in ms |

Looked at and left as it is: forcing the data to the storage after each part (Media3 took the same step out of its own cache again), a shorter start, more than 2 GB.

## Open, for the owner

The first minutes of the next episode could be loaded while the end of the current one plays from the storage, so that it starts without a circle. Larger change in the player (address, playlists of portals, connection limit): own task, needs approval.

## Checks

The three new tests of `FilmReserveTest` fail with the code before and pass now. See the top entry of `WORK_STATE.md`. Not device tested.
