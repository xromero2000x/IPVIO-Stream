# Audit: many jumps in one movie or episode on a weak device (2026-12-28)

Question of the repository owner: does it keep working on a weak device when one jumps a lot, for example minute 10 to 59 and then 30? Read and run at
`9b9ac8a1` (with T-646 and T-647). **Findings only, no app code was changed.** Laboratory on a computer, **not a device**.

**Update:** MJ-01 and MJ-02 are corrected with T-648 (`docs/tasks/T-648-refused-connection.md`); the text below is the state before.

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

## Worst case for MJ-01 and MJ-02 (added the same day)

`docs/testing/WorstLab.kt.txt`: the same engine with the movie of 16 Mbit/s and a server with **one** connection per account. The proposals exist only in
that laboratory, not in the app. One run per case.

**A refused restart opens two connections.** After `stop()` and `prepare()` the player reads the header of the file first and then opens the wanted place, right
after closing the header connection. A provider that still counts the old connection refuses the second one again, every time: with pauses of 3, 5 and 8 s it ended
after 19 s although the provider needed only 2 s. **Point 2 of the proposal above, as a restart of the player, would not have worked.**

| MJ-01, case | Today | Pause and restart | Pause at the connection |
|---|---|---|---|
| Old connection counts for 2 s more | ends at once | never plays | plays after 5 s; later jumps 4 to 5 s, none refused |
| 5 quick jumps after that | - | - | only the last place matters, no refusal |
| Counts for 20 s more, 4 jumps meanwhile | - | not within 45 s | plays after 29 s, at the last place |
| 25 s, and every refused request starts them anew | - | ends after 61 s | plays after 59 s (needs the pause of 30 s) |
| Account taken by another device all the time | - | - | ends after 58 s with the message |

"-" was not run. "Ends at once" was run with 2 s; the rule is the same for the other cases.

| MJ-02, case: server silent, a jump every 10 s | Result |
|---|---|
| Today | attempts of old jumps count; buttons after 95 s |
| Fresh clock and attempts for each jump, nothing else | **never any buttons**: 112 s of loading without an end |
| Fresh for each jump, and at most 60 s without any data over all jumps | buttons after 65 s; a jump after that gets 30 s of its own |

### Proposal that replaces points 1 and 2 (T-648, movies and episodes, weak and strong devices alike)

1. **Waiting at the connection.** A data source around the HTTP source of the player waits out 401, 403, 429, 458 and 509 with pauses of 3, 5, 8, 12 and 30 s,
   but only once the title had shown a picture. The player keeps its header and its place. A jump meanwhile changes the place and does not start a new request.
2. **Learned pause.** The time that helped is kept before each further connection of this title, at most 30 s. It is forgotten with the title.
3. **Fresh count for each jump** and the limit of 60 s without data over all jumps, then the buttons. Waiting on purpose does not count as silence.
4. **The loading sign says so**: refused by the provider, next try in n s; after the last pause the message with the buttons.

Risk: core of the player. A genuinely lapsed account is reported about a minute later when it lapses during a movie; a movie that never started is still reported at
once. The learned pause costs its seconds at every jump. **Unverified:** how long the provider of the owner counts a closed connection, and with which code it refuses.

## On the device

1. Movie, "Automatic": 10 jumps between far places with the digit keys, waiting for the picture each time.
2. The same quickly, without waiting.
3. An episode, 5 jumps. Watch for: picture and sound together, no black picture, no slowing down.
