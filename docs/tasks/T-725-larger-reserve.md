# T-725 Larger reserve for movies, tried again, visible

Ordered by the repository owner on 31 Dec 2026: most TVs have 4 to 5 GB of storage free, the rules may start from that, and a movie shall play without a stop. Findings BU-01 to BU-03 of `docs/audit/buffer-compared-2026-12-31.md`.

## Change

- `FilmReserveLogic.kt`: up to 2 GB instead of 608 MB; above 608 MB at most half of what is free; 400 MB stay free as before. Behind the playing place an eighth of it instead of always 32 MB.
- `FilmReserve.kt`: after a lack of space or a storage that hangs the reserve is tried again when the player opens a connection, 60 s later at the earliest, at most five attempts per title. A storage may hang for 8 s instead of 4. Files that are full are closed for writing (half as many open files).
- `PlayerTech.kt`, `DictT725.kt`: a line in the technical info: MB ahead and free, or why it is off.
- `DictT721.kt`: the help text of the switch names the new size.

## Why 2 GB

`docs/testing/movie-ahead-size.py`: 40 random evenings per line, a movie of 110 minutes. A calculation, not the player. Share of evenings without a stop:

| Line | memory only (40 s) | 10 min | 20 min | 35 min | 60 min |
|---|---|---|---|---|---|
| 3x, 5 min dead now and then | 2 % | 90 % | 90 % | 90 % | 90 % |
| 2x, 10 min at 40 % every half hour | 5 % | 65 % | 77 % | 77 % | 77 % |
| 1.5x, 20 min at 50 % once an hour | 25 % | 50 % | 70 % | 70 % | 70 % |
| 1.3x, 10 min at 50 % every half hour | 5 % | 35 % | 40 % | 40 % | 40 % |
| 3x, 20 min at 30 % once an hour | 25 % | 32 % | 82 % | 92 % | 92 % |

The stops that remain come when the weak phase falls into the first minutes, or when less arrives than the movie needs.

## Risks

A movie left early has written up to 2 GB instead of 608 MB: more wear of the storage and more data. How long a cheap storage lasts is unverified. No change of the player's own memory.

## Checks

See the top entry of `WORK_STATE.md`. Not device tested.
