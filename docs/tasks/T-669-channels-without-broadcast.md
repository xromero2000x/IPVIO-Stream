# T-669 Channels that send nothing

**Goal:** Ordered by the repository owner on 29 Dec 2026 (LT-06 and LT-09 of `docs/audit/live-tv-2026-12-29.md`).

## Audit

244 French channels are "PPV" or "EVENTS" channels. Without an event the server answers with nothing, a page or a 404. That was retried up to 50 times (about 8 minutes) as a lost connection, without a reason; a 404 marked the channel "Broken" at once, other failures the second time. With "Hide broken titles" it then disappeared.

| Solution looked at | Result |
|---|---|
| Stop after three answers | Rejected: an event that begins, or a server that is empty for some seconds, would need a key press |
| **Say it after three answers, then look again slowly** | Taken: 5 s, 10 s, then every 30 s, about 4 minutes in all |
| Only for channels known by name | Only for the 404 and the mark "Broken"; an empty answer says the same on every channel |
| HLS: judge by the content type | Rejected: panels often send a wrong one |
| **HLS: the first bytes "#EXTM3U"** | Taken: one comparison per connection |

## Solution

1. `SilentChannelLogic`: the answer was accepted, less than 64 KB came and nothing can be read, or a 404 or 410 of an event channel. A real file the player cannot read is no such case.
2. An event channel (PPV, EVENT, EVENTS, or "LIVE" and a number, in name or category) never gets the mark "Broken". Marks from before go when the channel plays, or with "Clear list" in the settings.
3. A channel that is accepted but brings nothing at all: the same text at the third round of the watchdog.
4. `HlsAnswers`: such an address is opened once more as HLS, later at once; in memory only.

**Affected files:** `LiveWaitLogic.kt` (new), `GateDataSource.kt`, `PlayerStream.kt`, `PlayerScreen.kt`, `DictT669.kt` (new).

**Not changed:** with "Rewind live TV" the live buffer has its own connection: an empty channel shows "Connection stalled" and an HLS list without an ending does not play.

**Risks:** Low to medium. A page of the internet provider that blocks an address looks the same as an empty channel.

**Test results:** `LiveWaitLogicTest`. Laboratory: empty answer: 6 requests in about 45 s and the message (before: 9 without a reason). Page for 12 s, then a stream: plays by itself. HLS list without an ending: plays (before: never). From a good channel to an event channel known by its category (404): not marked; the next one without a category (404): marked as before.

**Acceptance criteria and device steps:** B-988, T542. **Status:** done, not device tested.
