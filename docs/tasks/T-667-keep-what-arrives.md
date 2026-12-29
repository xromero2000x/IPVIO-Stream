# T-667 A channel keeps what arrives after a gap

**Goal:** Ordered by the repository owner on 29 Dec 2026 (LT-03 and LT-14 of `docs/audit/live-tv-2026-12-29.md`).

## Audit

A live server sends in real time: a reserve of 5 s takes 5 s. "Automatic" learns a larger buffer after stutters and then waits 9 or 13 s on a weak device (up to 16 s on others). The stall watchdog reconnected after 10 to 15 s, although data was arriving, threw it away and began again.

| Solution looked at | Result |
|---|---|
| Longer time for the watchdog (20 s) | Rejected: a dead line would also be found later |
| "Data arrives" as for movies (T-646) | Rejected: bytes can arrive without anything to play; the live buffer reads from a file, no bytes are counted there |
| **The reserve grows** | Taken: true only when there is more to play, works with and without the live buffer |
| Never use the learned level in Live TV | Partly: only after a gap. At the start it stays, it is the protection against the next gap |

## Solution

1. `LiveRefill.grows`: no reconnect while the reserve grows by at least 0.5 s per look, at most 30 s per connection.
2. `LiveRefill.enough`: after a gap a channel goes on with 5, 6 or 8 s (by device). A buffer size chosen by the viewer counts as chosen.
3. The watchdog uses the running time of the device: a box that corrects its time of day no longer triggers it.

**Affected files:** `LiveWaitLogic.kt` (new), `OnDemandLoadControl.kt`, `Mem.kt`, `PlayerScreen.kt`.

**Risks:** Medium (player). A line with many short gaps has a smaller reserve than before; but each gap costs less time. Movies are unchanged.

**Test results:** `LiveWaitLogicTest`. `docs/testing/LiveLab.kt.txt`, simulated decoders, strong device with the highest learned level: gap of 9 s, before: reconnected with 11 s of reserve loaded; after: went on by itself, one connection in all. Line at 0.6 times real time: two waits, no reconnect.

**Acceptance criteria and device steps:** B-986, T540. **Status:** done, not device tested.
