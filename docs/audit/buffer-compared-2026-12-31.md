# Audit: the buffer of movies, compared with the official project (31 Dec 2026)

Ordered by the repository owner. Read: `Emrodev/IPVIO-Stream` branch `dev` at `7bbfa5db` (31 Dec 2026) and this fork at `1394ac77`; common base `ed6b1cf7` (25 Dec). **No app code changed. The proposals wait for approval.**

## Differences

| Part | Official | This fork |
|---|---|---|
| Memory plan (`Mem.bufferPlan`) | 14 MB below 1.5 GB of memory, 28 MB below 3 GB | the same |
| Start / after a jump / after a stop | about 1 s / 5 s / 10 s | 15 s, up to 60 s on a slow server / 5 s / 15, 30, 60 s |
| Loading | rests at the maximum (25 or 40 s), goes on at 10 or 20 s | never rests while memory or storage has room |
| Reserve beyond the memory | "Larger read-ahead for movies (beta)", T-719: up to 128 MB of memory, off by default, only above 3 GB of memory | T-721: up to 608 MB on the storage, on by default, every device with more than 464 MB free |
| Played video kept for a jump back (T-672) | 15 s in memory with 1.5 to 3 GB; it shares the 28 MB | none in memory, 32 MB on the storage |
| A connection that ends by itself | the player asks again | the reserve asks again while the movie plays |
| Movie refused with 401, 403, 429, 458, 509 | the player stops with an error, then the player screen decides | waits 3, 5, 8, 12, 30 s behind the reserve (T-648); no learned pause without a refusal (T-724) |
| Errors, backup server, retry count | the same | the same |

On a TV with 1.5 to 2 GB the official switch does nothing, so there it is the way of 25 December.

## Measured

`docs/testing/CompareLab.kt.txt`: the real loading classes, a movie of 8.2 Mbit/s, the memory plan of the weakest class (14 MB), 90 s each, no TV. The movie of the owner needs 3.8 Mbit/s: the same bytes last about twice as long. "Official" is its loading chain rebuilt with the shared classes; after an error the laboratory restarts every 3 s, which is **not** the rule of the official player screen.

Time stopped, and seconds ahead at the lowest point after the first 20 s:

| Server | Official | Fork, no room on the storage | Fork, 80 MB of room | Fork, 2 GB free |
|---|---|---|---|---|
| Fast and steady | 0 s, 10 | 0 s, 25 | 0 s, 58 | 0 s, 66 (end of the file) |
| Closes a resting connection after 5 s | 0 s, 9 | 0 s, 25 | 0 s, 58 | 0 s, 66 (end of the file) |
| Ends every connection after 15 s | 0 s, 10 | 0 s, 25 | 0 s, 26 | 0 s, 26 |
| One connection, freed after 4 s, ends after 20 s | **error at 50 s** | 0 s, 22 | 0 s, 38 | 0 s, 38 |
| One connection, freed after 12 s, ends after 25 s | **error at 49 s** | 0 s, 12 | 0 s, 37 | 0 s, 37 |
| A tenth of the speed for 15 of 40 s | 0 s, 4 | 0 s, 18 | 0 s, 51 | 0 s, 51 |
| A tenth of the speed for 30 of 60 s | **6.5 s** | 0 s, 15 | 0 s, 36 | 0 s, 36 |
| 80 % of what the movie needs | **25 s in 2 stops** | 0 s, falling to 1 | 0 s, falling to 15 | 0 s, falling to 15 |

Price: the start takes 2 to 14 s instead of 1 to 4 s, and 20 to 33 s when the server sends 80 %. At 80 % stops must come later in every version.

## What is still weak in the fork

- **BU-01 Nobody sees that the storage reserve is off (medium).** With less than 464 MB free (likely on TVs with 8 GB) only 10 to 40 s remain. The reason stands only in Diagnostics.
- **BU-02 A storage that hangs for more than 4 s while the player waits switches the reserve off until the end of the title (medium, unverified on a device).** The same when the space is short for a moment. It never comes back during the movie.
- **BU-03 With 480 to 550 MB free, 32 MB of the 64 to 144 MB stay behind the playing place for jumps back (low).** A quarter to a half of a small reserve.
- **BU-04 With no room, a refusal longer than the memory lasts stops the movie (low).** Up to 58 s of waiting against 10 to 40 s of memory.

## Proposal T-725

1. BU-01: the technical info says "storage reserve: off" with the reason and the free space; a short hint when a movie starts without it.
2. BU-02: after a hang or a short lack of space the reserve is tried again after about a minute, at the next connection.
3. BU-03: what is kept behind is at most an eighth of the reserve.

Not proposed: the read-ahead of the official project (does nothing below 3 GB of memory), and its 15 s kept in memory (takes room from what lies ahead on a TV with 2 GB).

Not checked: a TV, the provider of the owner, live TV (own audit of 30 Dec).
