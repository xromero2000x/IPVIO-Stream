# Audit: what else can go wrong on the Hitachi 65HAK5751 (30 Dec 2026)

Read at `13d7e3f6`. No app code changed by the audit itself. Everything comes from reading the code; nothing was seen on the TV. Assumed for the TV (not proven):
Android TV 9, four slow cores, 1.5 to 2 GB of memory, 8 GB of storage. The picture formats are covered by the audits of the same day.

## Findings

| ID | Severity | Finding | Where | Proven |
|---|---|---|---|---|
| HF-01 | high | **A download can fill the storage.** It starts with 2 GB free, whatever the size of the movie, and nothing looks at the free space while it writes. A movie of 4 GB fills a TV with 3 GB free. The part that arrived stays after the failure. The refresh of the playlist needs 256 MB plus 90 % of the size of the list and then stops; settings and favourites may not be saved | `DownloadLogic.hasRoom`, `DownloadStore.enqueue`, `failed` | code |
| HF-02 | medium to high | **Standby with a channel open.** Decoder and connection are released 8 s after leaving, with a timer that stands still while the device sleeps deeply (Android documentation). A TV that sleeps earlier wakes up with the old connection and decoder, and the app does not know how long it was away. Possible: black or standing picture until the read timeout (15 s) and the retry | `PlayerScreen.kt` 1737 to 1784, `BackgroundReleaseLogic`, `LiveReturnLogic` | code and documentation; whether this TV sleeps that way is unknown |
| HF-03 | medium | **With 2 GB the TV counts as normal** and gets the full look: animations, large background pictures, Home kept under a detail page. "Automatic" knows the memory only (up to 1.5 GB is weak), not the cores. T-651 took only the preview on Home out | `Mem.tierFor`, `DevicePerfLogic.profile` | code; the slowness is not measured |
| HF-04 | medium | **Movies with 24 pictures a second judder slightly** on a display at 60 Hz. "Automatic" changes the display for Live TV only; the way of Media3 for movies needs Android 11. "Always" does it by hand | `FrameRateModeLogic`, `LiveRate`, `PlayerBuild.kt` | code; the modes the TV offers are unknown |
| HF-05 | medium, only when used | **Two channels at once, multi view.** Each picture needs a decoder of its own. The app does not ask how many the TV has; the second picture then ends with a message | `DualView.kt`, `MultiView.kt` | code; number of decoders unknown |
| HF-06 | low | The Stop key of a remote does nothing in the player | no `MediaStop` in the code | code |
| HF-07 | low | With the app closed a reminder is an ordinary notification; Android TV may not show it on the screen. Not confirmed by a source for version 9 | `Live.kt`, `Reminders.notify` | unverified |

## Looked at and in order

- Off by default: rewinding in Live TV (writes on the storage all the time), trailers, preview in the guide, tunneled playback.
- The database, the live buffer and recordings each keep a part of the storage free (256, 400, 300 MB).
- Start with the TV needs no permission on Android 9. The place in a movie is saved every 5 s. A lost network opens the title again.
- Android 9 has no TLS 1.3 of its own; this matters only for a server that refuses 1.2.

## Proposals

**T-704, T-705 and T-706 were ordered and are in the code** (`docs/tasks/T-704-standby-slow-cores-film-rate.md`). T-703 was ordered later the same day and is in the code (`docs/tasks/T-703-download-free-space.md`). T-707 is not approved.

| Task | Solves | How | Risk |
|---|---|---|---|
| T-703 | HF-01 | Ask the server for the size before the start and refuse with a clear text when it does not fit; keep 1 GB free; look every few seconds while writing and pause with a message; delete the part of a movie that did not fit | low; a server without a size is only covered by the second check |
| T-704 | HF-02 | Remember the time of leaving with the clock that counts sleep; after more than 8 s open the title again at once, live at the live picture, a movie at its place | low to medium: the player; a short way with its own test |
| T-705 | HF-03 | "Automatic" also looks at the cores: up to 2 GB and only slow cores gives the light look. A choice by hand stays | low, visible: plainer pages on such TVs; a fast stick with 2 GB must keep its look |
| T-706 | HF-04 | First show the modes of the display in Diagnostics. If the TV offers 24 or 50 Hz, change once while the movie loads, never during it | medium: a short black picture before the start; decide after the report |
| T-707 | HF-05, HF-06 | Ask for the number of decoders and say it before the second picture opens; Stop leaves the player | low |

Order: T-703, T-704, T-705; T-707 small; T-706 after the report from the TV. HF-07 needs a look at the TV first.

Sources: https://developer.android.com/reference/android/os/SystemClock , https://developer.android.com/reference/javax/net/ssl/SSLContext
