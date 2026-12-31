# ADR 0014: Movies are loaded ahead on the storage

## Status

Accepted (repository owner, 30 Dec 2026, T-721). Not device tested.

## Context

Movies stopped every 20 to 40 seconds on a good home line. A TV with 1.5 to 2 GB of memory can hold 25 to 60 seconds of a movie; gaps of the servers are longer. Measurements and calculation: `docs/audit/movie-stops-2026-12-30.md`.

Options: (1) more memory: not there on these TVs. (2) The cache of Media3 (`CacheDataSource`): it loads only as far as the memory buffer, needs a database and an index, and writes on the thread the player reads with. (3) An own reserve: one thread loads ahead into files, the player reads from them.

## Decision

- Option 3, for movies and episodes that are one file over http. Live TV, HLS, DASH, catch-up and downloads stay as they were.
- One connection at a time, because many providers allow only one.
- Changed on 31 Dec 2026 (T-725): up to 2 GB, at most half of the free space above 608 MB, because most TVs of the users have 4 to 5 GB free.
- Up to 608 MB, 400 MB stay free on the device. Files of 16 MB are deleted right after opening, so nothing stays behind after a crash.
- The storage must never hold the film: any trouble switches the reserve off for this title, and the player goes on over its own connection.
- Loading slows down to four times the speed of the film once a minute is there, to leave the processor to the decoder.

## Consequences

- Gaps of the server of several minutes are not seen once the reserve is filled.
- Each film is written to the storage once. A switch in the settings turns this off.
- Start and refill wait for more than before (15 s of film).
