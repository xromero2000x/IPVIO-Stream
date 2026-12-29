# T-666 Help when the picture of a channel is too heavy

**Goal:** Ordered by the repository owner on 29 Dec 2026 (LT-02 of `docs/audit/live-tv-2026-12-29.md`): the app goes to a lighter version by itself, otherwise a clear message.

## Audit

| Case | Before | Cause |
|---|---|---|
| Decoder too slow | Stills for ever, no word | T-663 left out Live TV |
| Decoder shows nothing | Endless reconnects, "Connection stalled" | Media3 waits for the first picture; the watchdog took it for the network |
| No decoder for the picture | Notice only | The versions were used only with "Live TV: other quality on stutter", off by default |
| Radio channel with a still | not affected | Would have been a **false alarm** with the rule for movies |

## Solution

1. Too slow: the rule of T-663 (about 15 s, still slow at the last look), and in Live TV the decoder must also be late (`LatePictures`: dropped pictures, or finished too late on average). A channel that sends few pictures itself is never late.
2. Lighter version, at most twice per channel visit (4K to Full HD to HD); never a larger one. Without one: "The picture of this channel is too heavy for this device", with or without the hint at the player menu.
3. Nothing shown although 2 s are loaded, for about 10 s: the other kind of picture first (H.264 instead of HEVC). Without one the channel is opened anew once, then held with a message; the connection is given back. "Play sound only" connects again.
4. While the decoder is being watched, the watchdog does not reconnect.
5. The lighter version is remembered until the app is closed: the next visit opens it at once. Never a circle (`PictureMemory.playInstead`).

**Why not "Live TV: other quality on stutter":** that switch is about the line and may go to own fallback channels. This is about the device, so "Switch automatically on problems" (on by default) decides, as for movies, and only versions of the same channel count.

**Affected files:** `LiveVersionLogic.kt` (new), `NoPictureLogic.kt`, `PlayerRecoveryLogic.kt`, `PlayerScreen.kt`, `DictT666.kt` (new), `Lang.kt`.

**Not changed:** a version chosen in the player menu stays; two pictures at once and catch-up as before; one connection at a time; stutter of the line (T-667) is another task.

**Risks:** Medium (player). A wrong alarm would cost picture size; the larger version can be taken again in the menu and stays. A 4K channel that had to give way counts for the learned 4K limit.

**Acceptance criteria and device steps:** B-984, T538.

**Test results:** `LiveVersionLogicTest`, `NoPictureLogicTest`. `docs/testing/LiveLab.kt.txt`, real player page with simulated decoders: hanging decoder with a smaller version: the smaller one plays; without one: opened anew once, then the message, connection given back, "Play sound only" plays the sound. Slow decoder: 47 pictures in 15 s, then the smaller version; another channel and back: the smaller one was opened at once. Slow without a smaller version: the message. A channel with 2 pictures a second and an available smaller version, 40 s: nothing changed. The clock of the laboratory runs unevenly, so the times come from the rules, not from it.

**Status:** done, not device tested.
