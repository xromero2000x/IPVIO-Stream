# Audit: Live TV without interruptions (30 Dec 2026)

Question of the repository owner: customers must not see any interruption in Live TV; audit of the channel player in depth. Read at `7263f0f0`. **No app code changed.** Proposal: T-722, waits for approval.
Earlier audits are not repeated: `live-tv-2026-12-29.md` (T-665 to T-670), `live-tv-rest-2026-12-29.md` (T-671), `live-switching-2026-12-30.md` (T-720).

## Short answer

- With a provider that sends without a fault the player does not stop.
- The player is not prepared for faults. A channel starts about 1.2 s after the choice and then keeps the reserve that the server gave it at the start, about 1 to 4 s, for as long as it plays. The reserve grows only **after** a stop. Every fault longer than the reserve is visible.
- A server that goes silent without closing the connection is noticed far too late: 11 to 13 s of standing picture, 18 s with the rewind buffer on.
- When the provider closes the connection (common) the queued copy avoids the black picture, but each time up to 3 s are shown twice, or the picture stands for 1 to 2 s until the next complete picture while the sound goes on.
- "Never any interruption" cannot be promised: what the provider does not send for longer than the reserve cannot be shown by any player.

## Measurements

`docs/testing/AirLab.kt.txt`: the loading chain of the app (connection gate, retries, load control for a TV of 2 GB, queued copy, time repair, watchdog) in real time for 88 s, against a server with one clock: a new connection gets the last 3 s at once (1 s where named), then what is on air. "Trial" is a test version of the proposal, not app code. Not measured on a TV, no real provider was contacted.
"Still" = the player waits (loading circle). "Stands" = the picture stands although the player plays. "Twice" = seconds shown again. All in seconds, sum of 88 s.

| Fault of the provider or the line | Today: still / stands / twice | Trial, normal speed | Trial, 97 % | Trial, 95 % |
|---|---|---|---|---|
| None | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 |
| Closes every 20 s | 0 / 4.5 / 4.1 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 |
| Closes every 20 s, 1 s at the start | 0 / 5.9 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 |
| Closes every 7 s | 1.8 / 2.4 / 7.2 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 |
| Closes every 20 s, one connection, freed 2 s later | 1.1 / 0 / 0 (3 stops) | 0 / 1.7 / 0 | 0 / 1.7 / 0 | 0 / 1.6 / 0 |
| Breaks after 45 s, one connection, freed 4 s later | 0.9 / 0 / 0 | 2.3 / 2.7 / 0 | 0.8 / 2.7 / 0 | 0 / 2.7 / 0 |
| Silent after 25 s, connection stays open | **11.5** / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 |
| The same, one connection | **25.6** / 0 / 0 (2 stops) | 2.4 / 1.7 / 0 | 0 / 1.7 / 0 | 0 / 1.8 / 0 |
| Nothing for 4 s every 20 s, sent later | 2.5 / 0 / 0 | 2.5 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 |
| 4 s lost every 20 s | 2.7 / 16.2 / 0 | 2.8 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 |
| 1 s at the start, nothing for 2 s every 20 s | 4.2 / 0 / 0 | 4.1 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 |
| Nothing for 7 s after 60 s | 3.4 / 0 / 0 | 3.3 / 3.8 / 0 | 1.4 / 3.8 / 0 | 0 / 3.8 / 0 |

What the trial does not do well, and what the real code therefore needs:

- **Seconds that were never received** (one connection freed late; the row with 7 s) leave a hole in the time; the picture stands for its length. The times must be joined there, so that the picture jumps forward instead of standing.
- In the row with 7 s the trial replaced a connection that would have delivered everything a moment later. A silent connection should be replaced as late as the reserve allows, not after a fixed 3 s.
- **One late refusal is worse than waiting:** after a break the trial needs 2.3 s where today needs 0.9 s, because it waits longer after each refusal. The first pauses must be short.
- The gain comes from **both** parts. New connections without the slow start still stop at gaps of 4 s; the reserve alone does not remove repeated seconds.

The real player screen (`docs/testing/LiveStopLab.kt.txt`, Robolectric) confirms the two main cases: silent connection 14.7 s without a picture (18.6 s with the rewind buffer), new connections at every end. Its first stop at second 6 of each run is an effect of the laboratory clock and is not counted.

## Findings

| ID | Where | Severity | Finding |
|---|---|---|---|
| LN-01 | `Mem.bufferPlan`, `OnDemandLoadControl` | high | The reserve of a channel is whatever the server sends at the start. Start with 1.0 / 1.25 / 1.5 s; nothing builds it up while the channel plays. The learned level (T-667) helps only after the stops. |
| LN-02 | `PlayerBuild.kt` (read timeout 15 s), watchdog every 5 s | high | A silent connection is replaced only after 10 to 15 s without a picture. The reserve that is still playing is not used to connect anew. |
| LN-03 | `LiveTap` (read timeout 20 s) | medium | The same with the rewind buffer on; it starts 2 s behind and has no larger reserve. |
| LN-04 | `LiveCopy`, TECH-DEBT row 23 | high | Every end of a connection starts a new item: repeated seconds, or a standing picture until the next key picture. |
| LN-05 | `LiveCopyLogic.errorIsLiveEnd` | medium | A refused copy ("too many connections") counts as an end of the stream and is asked again every 0.8 s, up to 30 times, instead of with the pauses of T-668. Seen in the laboratory with a server that never freed the connection: the channel did not come back within the test. Some providers count anew with every refused request (T-668). |
| LN-06 | `TsSpliceLogic.jumps` | low | Lost data inside a connection: a hole below 5 s (`AHEAD_US`) is not closed, the picture stands for its length. |
| LN-07 | byte limit of 14 MB on a TV of 1.5 GB | limit | About 14 s at 8 Mbit/s, but only 4 to 5 s at 25 Mbit/s (4K). No reserve of 8 s for such a channel (calculated). |

Read and in order: no refresh of the playlist while a channel plays; no change of the version while it plays (T-720); reconnect after a lost network; standby and background (T-697); hours of playback (`STABLE_MS`); Wi-Fi kept awake (`WAKE_MODE_NETWORK`).

## Proposal T-722: one lasting channel source with a quiet reserve

1. **A source that does not end.** For MPEG-TS over http one reader keeps the channel connected. End, break or silence: it connects anew itself while the reserve plays. The player notices nothing: no new item, no wait for a key picture. Never two connections: the old one is closed first.
2. **Silence noticed early.** Nothing for about 3 s: a new connection, timed by the reserve that is left.
3. **No second twice, no hole.** The clock in the stream (PCR) tells what is already there; that part is dropped. What was never received is joined. A stream without a usable clock passes through unchanged.
4. **Quiet reserve.** The channel starts as fast as today and plays at 97 % until 8 s are ahead (4 s for a 4K channel on a TV with little memory), then at 100 %. The pitch of the voice stays (Media3 does that). From 3 s to 8 s takes just under 3 minutes; at 95 % under 2 minutes, but music may sound slower. Recommendation: 97 %.
5. **Pauses after "too many connections"**: short at first, then those of T-668 (LN-05).
6. The rewind buffer gets the same early detection (LN-03).

The present path (queued copy, watchdog, retries, messages) stays as the fallback, and for HLS, portals and catch-up.

**Price.** Up to 5 s more behind the live picture than today; noticeable for football when a neighbour shouts first. A setting for it is not planned, it can be added. Memory: the reserve stays inside the present byte limit. In the first minutes the reserve is still small.

**Not possible.** An outage at the provider or of the internet line longer than the reserve; a line slower than the channel (T-678 offers a lighter version). With 5.1 sound sent undecoded to a receiver, and with tunneling, the speed cannot be changed (`DefaultAudioSink.shouldApplyAudioProcessorPlaybackParameters`): there the points 1 to 3 help, point 4 does not.

**Risk.** This is the core of the player (CLAUDE.md sections 5 and 6): approval needed. Main risks: a clock that jumps at an advert or a programme change (then nothing may be dropped), a provider that counts connections strictly, sound and picture at 97 % on old TVs. To be tested on the Hitachi 65HAK5751.
**Tests planned.** Unit tests for the clock, the join and the pauses; AirLab with the real code instead of the trial; LiveStopLab; one hour of a French channel on the TV, zapping, router off for 5 s.
