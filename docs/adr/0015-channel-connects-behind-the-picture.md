# ADR 0015: A channel is connected anew behind the picture

## Status

Accepted (repository owner, 30 Dec 2026, T-722). Not device tested.

## Context

Servers of channels close, break or go silent. The player noticed a silent one after 10 s, and a new connection repeated or lost some seconds. Audit: `docs/audit/live-no-interruption-2026-12-30.md`.

Options: (1) shorter time limits and the queued copy (T-267): stops stay, repeated seconds stay. (2) A second connection in reserve: many providers allow only one. (3) One lasting source that connects anew itself and joins the streams.

## Decision

- Option 3, on the loading thread of the player, without a queue of its own: what is held in memory stays under the rules of the load control.
- The clock of the stream (PCR) decides what is new. Never two connections.
- Hidden for at most 12 s and only after the first picture. Everything else goes the way before, which stays complete.

## Consequences

Laboratory, 70 s each, a server with 3 s in reserve, time without a running picture (stop + standing picture):

| Server | before | T-722 | with T-723 |
|---|---|---|---|
| closes every 20 s | 4.8 s, 2.4 s twice | 0 | 0 |
| closes every 20 s, one connection, free after 2 s | 0.7 s | 0 | 0 |
| breaks every 45 s, free after 4 s | 0.9 s | 1.7 s | 0.4 s |
| silent after 25 s | 11.9 s | 2.2 s | 2.5 s |
| silent after 25 s, one connection | 13.7 s | 4.3 s | 2.6 s |
| nothing for 4 s every 20 s | 2.9 s | 2.8 s | 0.7 s |
| nothing for 7 s after 60 s | 3.6 s | 4.6 s | 2.7 s |

- A gap that ends by itself after more than 3 s may lose seconds, because the connection was replaced.
- TECH-DEBT 23 (a) is done for MPEG-TS channels over http.
