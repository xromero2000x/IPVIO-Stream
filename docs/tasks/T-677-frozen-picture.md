# T-677 The picture stands while the sound goes on

**Status:** done in code, not device tested.

**Goal:** Ordered by the repository owner on 29 Dec 2026 after `docs/audit/frozen-picture-2026-12-29.md`: the app opens the stream anew by itself.

**Solution:** `FrozenPicture` notices a decoder that finishes nothing for 8 seconds while playback time goes on. First hang: new decoder at the same place. Second within ten minutes: smaller version, else the software decoder where it can follow, else anew. Third: message. `SlowPicture` no longer takes a hang for a heavy picture.

**Affected files:** `FrozenPictureLogic.kt`, `VideoDecoderSwitch.kt`, `DictT677.kt` (new), `PlayerScreen.kt`, `PlayerBuild.kt`, `PlayerHandover.kt`, `SoftAudio.kt`, `NoPictureLogic.kt`, `Lang.kt`. The detection limits and the decoder switch follow the original project `Emrodev/IPVIO-Stream` (GPL-3.0, its T-674).

**Different from the plan:** a file that cannot jump would start from the beginning, so it gets the message at once. "Switch automatically on problems" off, or a version taken by hand: no smaller version, only the new decoder.

**Risks:** Medium, player core. A false alarm costs a loading sign of a few seconds. A provider that stops sending pictures: after the new start nothing moves, so the app does not try again. When the firmware hangs, a new decoder does not help.

**Laboratory** (real player page, simulated decoder, sound off):

| Case | Result |
|---|---|
| Channel, hangs once | Picture back at the same channel, one new connection after the old one ended |
| Channel with the live buffer | Picture back, no new connection |
| Channel that hangs again | Opened anew, then the smaller version |
| Movie, hangs once | Picture back at the same place |
| Movie that hangs again, smaller version exists | Opened anew, then the smaller version |
| Movie that hangs again, one version | Opened anew, software decoder, message; nothing more after that |

A run with sound could not be used: the test environment plays it unevenly.

**Tests:** T548, B-994. 4,988 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean. The laboratory runs of T-663 and T-666 (healthy, slow, hanging from the start, radio with a still) show no false alarm. Not device tested.
