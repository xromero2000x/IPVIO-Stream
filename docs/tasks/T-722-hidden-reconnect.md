# T-722 A channel gets its next connection behind the picture

Ordered by the repository owner on 30 Dec 2026 ("code both"), after `docs/audit/live-no-interruption-2026-12-30.md`. Decision record: ADR 0015.

## Goal

A channel does not stop when the server closes, breaks or goes silent, as long as the player still has something to play.

## Change

- `LiveReader.kt` (new, no Android): reads a channel; when the connection ends, closes it and makes the next one on the same thread. A small watch thread closes a connection that has sent nothing for 3 seconds (later when much is ahead), and at once when the channel is left.
- `TsJoin.kt` (new, no Android): puts the connections together by the clock in the stream (PCR). What is sent twice is dropped to the packet. When seconds are missing, sound goes on at once and the picture with its next complete picture.
- `TsSpliceLogic.kt`, `TsSpliceExtractor.kt`: missing time is left out on every track, so the picture goes on instead of standing.
- `LiveLineLogic.kt` (new): when, how long, which pauses. `LiveDataSource.kt` (new): between player and network, `PlayerBuild.kt`.
- `OnDemandLoadControl.kt`: a picture that did stop goes on with the reserve of a start.
- `PlayerScreen.kt`, `LivePreview.kt`: name the channel; "too many connections" no longer counts as the end of a stream that is asked for every 0.8 s (finding LN-05).
- `LiveTap.kt`: with the rewind buffer or a recording, a silent server is noticed after 5 s instead of 20 s.

## Not covered

- Before the first picture, HLS, addresses of a portal (Stalker), catch-up: as before.
- After 12 seconds without data the way before T-722 takes over: queued copy, messages, another source.
- A server that itself leaves seconds out on a connection that goes on: the picture stands for that time, as before.
- An outage longer than the reserve is seen.

## Risks

Player core. A fault would show as a channel that stands or loses sound after a new connection.

## Checks

`TsJoinTest`, `LiveReaderTest`; laboratory `docs/testing/AirLab.kt.txt`, results in ADR 0015. Not device tested. That a silent connection ends when another thread closes it is proven on the JVM only; if a device does not do it, the read time limit of 15 s ends it as before.
