# Audit: the picture stands while the sound goes on

29 Dec 2026, commit `feaf0263`. Findings and a proposal only; no app code was changed.

**Correction:** `docs/audit/upstream-1.6-2026-12-29.md` (UP-06) said that T-663 and T-666 notice this after 15 seconds. That is true for movies and episodes only. In Live TV nothing notices it.

## What was run

The real player page with a simulated video decoder that works for a while and then gives nothing back (`docs/testing/LiveLab.kt.txt`, `docs/testing/PictureLab.kt.txt`, tests `Freeze*`). The sound track was off, because that of the test environment runs unevenly. No device.

| Case | Result |
|---|---|
| Channel, a smaller version exists | Picture stood for 60 s until the end of the run: no switch, no message, no line in the report |
| Channel, stopped and connected again by the test after 25 to 30 s | Picture back in about 5 s, one new connection |
| Movie, a smaller version exists | After 15 to 25 s the smaller version, and the picture runs |
| Movie, one version | A notice only; the picture stood until the end of the run |
| Movie, stopped and opened again at the same place by the test | Picture back in about 5 s, at the same place |

A run of the channel with sound was not usable (the player waited for data again and again).

## Findings

| ID | Severity | Finding | Cause |
|---|---|---|---|
| FZ-01 | high | Live TV: a standing picture is never noticed | `LatePictures.late` asks for dropped or late pictures. A decoder that stands drops none and is late with none. The rule is right for a radio channel with a still, and wrong here |
| FZ-02 | high | Movie or episode with one version: only a notice | `SlowPicture` leads to `lighterVersion` or `PICTURE_SLOW`, never to a new decoder |
| FZ-03 | medium | A single hang counts as "too heavy": the smaller version is kept for the series until the app is closed, and a 4K title counts for the learned 4K limit | "no picture at all" and "too few pictures" take the same path |
| FZ-04 | low | Up to about 29 s pass before anything happens | The window of 14.5 s starts anew, so a hang inside a window is seen at the end of the next one |

The watchdog for stalls does not help: playback time goes on, so the player is not waiting.

## Proposal (T-677, approved and done on 29 Dec 2026)

A check of its own for "stands", apart from "too slow".

**Noticed when all of this holds for 8 seconds:** no new picture; playback time went on; the picture had moved before on this stream (5 pictures a second or more). Not looked at while paused or loading, in the background or with the screen off, in the preview, with tunneled playback, and while the TV changes its frame rate.

| Step | Weak device | Strong device |
|---|---|---|
| 1st time | New decoder at the same place, loading sign only | the same |
| 2nd time | Smaller version, when there is one | the same |
| 2nd time, no smaller version | Up to 1280x720 in H.264: the software decoder. Larger: a new decoder once more | Software decoder up to 1920x1080 in H.264 |
| 3rd time | Message, no further tries | the same |

- Ten minutes with a running picture clear the count, so an evening on one channel is not cut short.
- Only the second hang counts as "too heavy" (FZ-03).
- One connection at a time: the old one is closed before the new one opens. A recording of the same channel goes on; whether the live buffer has to be kept for that is to be checked while coding.

**Different from the original project** (its T-674: restart, then twice the software decoder, then nothing): an old box cannot decode Full HD in software without stutter, so the smaller version comes first; and there the viewer gets no message at the end.

**Risks:** medium, player core. A false alarm costs a loading sign of a few seconds. A channel whose provider stops sending pictures gets two restarts and then the message. Restarting helps when the decoder hangs; when the firmware itself hangs, only the message remains.

**Files:** new `FrozenPictureLogic.kt` with a test, `NoPictureLogic.kt`, `PlayerScreen.kt`, `SoftAudio.kt` (order of the video decoders), one text in a `Dict*.kt`.
