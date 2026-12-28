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

## Proposal (T-647, needs approval: player, visible)

1. **The waiting circle always moves.** A waiting sign is information, not decoration. Weak device, flat style and "Motion: off": steps, 8 per second,
   driven by the clock, so the Android scale does not matter either. Only while something is waited for. Placeholders, emblem and other movement stay still.
2. **Percentage in the middle of the circle**, the ring fills with it. Read every half second. Shown only when it is known, never backwards.
3. **One line below it:** "Connecting to the server", then amount and speed ("3.2 MB, 1.4 MB/s"), or "No data for 8 s". So a slow line and a dead one
   can be told apart. New texts in 16 languages.
4. **One sign for every wait:** the circle stays while "Connection stalled" is shown; the percentage of T-646 moves into it, without the warning sign.
5. Live TV: only point 1. Zapping stays as calm as it is.

Cost: on a weak device 8 small drawings per second while no film is decoded. T-310 measured about 13 per second for the endless animations as a problem,
but during a playlist load, not in the player. A look at a weak device is needed.

Considered and not proposed: only correcting the order in `mode` (4 steps per second look jerky, "Motion: off" would still stand still); a bar across the screen
(covers the picture, DESIGN.md allows a bar only for known sizes); a remaining time in seconds (jumps with the speed of the line).

Changes: B-321 and `DESIGN.md` 4.5 say today that the circle stands still; both have to be changed with it. Tests: rules in JVM tests, pictures of the
player, then a device.

## Until then

Settings > General > "Device performance" > "Strong device" makes the circle move. It also switches on larger posters and all animations, which can slow a
weak device down.
