# Audit: many jumps in one movie or episode on a weak device (2026-12-28)

Question of the repository owner: does it keep working on a weak device when one jumps a lot, for example minute 10 to 59 and then 30? Read and run at
`9b9ac8a1` (with T-646 and T-647). **Findings only, no app code was changed.** Laboratory on a computer, **not a device**.

**Short answer:** the loading side holds. 40 jumps in a row left no memory and no connection behind. Two things can still stop a movie: a provider that
refuses the new connection for a moment (MJ-01), and attempts that are counted across jumps (MJ-02).

## Laboratory

`docs/testing/JumpLab.kt.txt`: real Media3 engine, load control, error rules and MKV reader of the app with the buffer plan of a weak device (memory tier 0, limit
24 MB for a heap of 192 MB, as an assumption), a movie of 16 Mbit/s and a local server. The watchdog is rebuilt, because it sits inside `PlayerScreen`. One run each.

| Case | Result |
|---|---|
| MP4, 20 jumps, each waited for | 20 of 20 play, always after 1.7 to 1.8 s; no slowing down |
| MKV, 20 jumps, each waited for | 20 of 20 play, always after 1.7 s |
| MP4, 40 jumps, one every 0.6 s | the last one plays after 1.7 s; at most 2 connections at a time, buffer at most 14 MB |
| Memory over all of these | at most 16 MB of the 24 MB, threads constant at 6, only the connection in use left |
| Server that cannot jump, 3 jumps 5 s apart | the last one plays; every jump starts at the first byte again |
| Provider with 1 connection that counts the old one for 2 s more | **the first jump ends with 403** |
| Server that goes silent, new jump every 20 s | **"Connection stalled" 9 s after a jump instead of 30 s** |

## Findings

| ID | Severity | Finding |
|---|---|---|
| MJ-01 | high | `limitRetry` covers only Live TV. A 401 or 403 after a jump ends the movie, although it was playing seconds before (VS-04). With one connection per account this can happen at every jump, and more jumps mean more chances. Whether this provider does it is **unknown**; the message would be "Access denied" |
| MJ-02 | medium | `stallWatch` (time and number of attempts) is reset only when a picture was there. A jump while the player still loads takes over both from the jump before: the reconnect comes early, and after two the player gives up although the new jump had hardly begun. Hits those who jump again because it takes long |
| MJ-03 | medium | Every pause of more than 450 ms between key presses is a jump of its own with a connection of its own (VS-05) |
| MJ-04 | low | After three empty buffers within two minutes a movie changes to another source, if there is one, and learns a larger buffer. On a slow line a buffer that runs empty soon after a jump counts too |
| MJ-05 | open | Decoder and picture on a real weak device: 40 restarts of the hardware decoder cannot be tried here. The loading of the film gives no sign of trouble, the decoder is **unverified** |

## Proposal for movies and series (T-648, needs approval: player core)

| # | Point | Weak device | Strong device |
|---|---|---|---|
| 1 | A new jump starts with a fresh clock and fresh attempts (MJ-02) | the same | the same |
| 2 | Refused after the movie had played (MJ-01): wait 3, 5, 8, 12 s with a countdown and try again at the same place; a movie that never started still ends at once | the same | the same |
| 3 | Several presses become one jump (MJ-03) | 900 ms after the last press | 700 ms after the last press |
| 4 | An empty buffer within 30 s after a jump does not count as stutter (MJ-04) | the same | the same |

Points 1 and 2 matter most. Tests: JVM rules, the last two laboratory cases again, then a device.

## On the device

1. Movie, "Automatic": 10 jumps between far places with the digit keys, waiting for the picture each time.
2. The same quickly, without waiting.
3. An episode, 5 jumps. Watch for: picture and sound together, no black picture, no slowing down.
