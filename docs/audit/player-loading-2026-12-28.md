# Audit: the loading circle of the player stands still (2026-12-28)

Report of the repository owner: when a movie starts, or after a jump from minute 1 to 10, the loading circle does not move, so the player looks as if it had
crashed although it is loading. Wish: a moving sign and, if possible, how far the loading is. Read at `76702228`. **Findings only, no app code was
changed.** Not looked at on a device; which device the owner uses is **unknown**.

## Findings

| ID | Where | Severity | Finding |
|---|---|---|---|
| PL-01 | `Look.motion`, `LoopAnimLogic.mode`, `rememberLoopPhase` | high | The circle stands still **on purpose** in three cases: "Motion: off", a style with flat surfaces, and a weak device ("Automatic" with up to 1.5 GB of memory or a low-memory flag, or "Weak device"). The app then draws an arc that never moves, which looks like a crash |
| PL-02 | the same | high | For weak devices the plan was another one: movement in steps, 4 per second (T-310, B-321). It never happens: `reduceVisuals` sets the motion to 0 first, and `mode` answers OFF before it asks for the memory. In every profile `reduceVisuals` and `smallImages` are the same value, so STEPPED cannot be reached. The unit test checks only combinations that do not occur |
| PL-03 | `PlayerLoading` | medium | The circle says nothing: not whether data arrives, not how far it is, not how long it takes. After a jump 5 s of film have to be loaded first, after a stall 10 s (`VodBufferLogic`), which takes long on a slow line |
| PL-04 | `PlayerScreen.kt:1716` | medium | As soon as a message is shown ("Connection stalled", and the percentage of T-646), the circle disappears. The percentage of T-646 also moves only every 5 seconds and carries a warning sign |
| PL-05 | Android setting "Animator duration scale" off | low | Then the smooth circle stands still as well, because it follows that scale. Expected from the library, **not checked** here |
| PL-06 | main thread | unverified | A blocked main thread would stop every circle. Nothing in the code points to a long block during a jump, but it was not measured on a device |

## Proof

Real code of the app on Robolectric, angle of the circle every 150 ms:

| Case | Mode | Angles |
|---|---|---|
| Strong device | SMOOTH | 78, 130, 183, 235, 288, 340, 32, 85, 137 |
| Weak device | OFF | 0, 0, 0, 0, 0, 0, 0, 0, 0 |
| Strong device, "Motion: off" | OFF | 0 in every look |
| Strong device, flat style | OFF | 0 in every look |

PL-01 explains the report only when the device counts as weak or one of the two settings is on. Settings > General > "Device performance" tells.

## Can the player say how far it is?

Yes, after a jump. Measured with the Media3 engine and a local server, one run each:

| Phase | Source | Result |
|---|---|---|
| Server sends the file from the start | `TransferCount.skipPercent` (T-646) | 5, 11, 16 ... 95 % in 17 s, even |
| Server can jump, slow line | loaded film time against the 5 s needed | 0.3, 0.7, 1.1 ... 4.7 s in 12 s, even; picture at 13 s |
| Request sent, no answer yet | nothing known | no percentage possible: only the turning circle and the seconds |
| First start of a movie | 1 to 1.5 s of film needed; the header and the index come first and their size is unknown | percentage only for the last part; before that the amount received |

The percentage must never go back: the 5 s are part of the step after the way to the target. With a high bitrate the buffer can start earlier than 5 s (byte
limit), then it jumps from, say, 70 % to the picture.

## Proposal, second version (T-647, needs approval: player, visible)

Asked for by the repository owner on 28 Dec 2026: **movies and series only**, and every point for a weak and for a strong device. Live TV, catch-up and the
circles on other pages stay exactly as they are; on a weak device they go on standing still. "Weak" is what the app decides today
(`DevicePerf.reduceVisuals`): "Automatic" with up to 1.5 GB of memory or the low-memory flag, or "Weak device".

| # | Point | Weak device | Strong device |
|---|---|---|---|
| 1 | Circle moves while waiting | steps, 8 per second, by the clock | smooth; with "Motion: off" or the flat style the steps of the weak device |
| 2 | Percentage known | the circle stops turning and fills, 1 new picture per second | fills, 2 new pictures per second |
| 3 | Line below | whole megabytes ("8 MB received"), 1 per second | amount and speed ("8.4 MB, 1.4 MB/s"), 2 per second |
| 4 | Nothing arrives for 5 s | warning colour and the seconds, 1 per second | the same |
| 5 | Message such as "Connection stalled" | circle and message in one box | the same |
| 6 | Percentage with high bitrates | the larger of film time (of 5 or 10 s) and filled memory: the small buffer (from 14 MB) can be full before 5 s are reached | film time alone is nearly always enough; the same formula |

- A percentage that stays on one value looks frozen again. Point 4 covers that: after 5 seconds without data the circle turns and counts the seconds.
- The percentage never goes back within one wait, and stays below 100 until the picture is there.
- Drawings per second (calculated, not measured): weak 8 while waiting and 1 with a percentage; strong 60 and 2. No film is decoded meanwhile.
- One code path for both devices, only the pace and the text differ. The rules go into a `*Logic.kt` with JVM tests.
- A draft of both versions was drawn with the parts of the app. It is a drawing, not the working player.

Compared for the weak device:

| Way | For | Against |
|---|---|---|
| A. No circle, only text and percentage | least work | nothing moves until the server answers, the present problem |
| **B. Steps, then a filling circle (recommended)** | always something moves, 8 small drawings per second at most | steps are visible |
| C. Smooth as on a strong device | best look | 60 drawings per second; T-310 removed exactly that |

### Connections, movies and series only (VS-03 to VS-06 of `vod-seek-2026-12-26.md`)

These depend on the provider, not on the device, so both scenarios are the same except for the wait between key presses.

| Point | Weak device | Strong device |
|---|---|---|
| Pause before a reconnect: 3, 5, 8, 12 s, with a countdown in the circle | the same | the same |
| 401, 403, 429, 458, 509 after the movie had played: wait and try again instead of ending | the same | the same |
| Several presses become one jump | wait 900 ms after the last press | wait 700 ms (today 450 ms on both) |
| No second request with another identifier once the stream has played | the same | the same |

This is a task of its own (T-648). Recommended order: T-647 first, because its line shows what the provider does.

Changes with T-647: B-321 and `DESIGN.md` 4.5 (exception for the player of movies and series). New texts in 16 languages. Then a look at a weak and a strong device.

## Until then

Settings > General > "Device performance" > "Strong device" makes the circle move. It also switches on larger posters and all animations, which can slow a
weak device down.
