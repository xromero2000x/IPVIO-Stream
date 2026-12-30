# T-704, T-705, T-706 Standby, TVs with 2 GB, movies at the rate of the film

Ordered by the repository owner on 30 Dec 2026 from the audit `docs/audit/other-functions-hitachi-2026-12-30.md` (HF-02, HF-03, HF-04). Reference device: Hitachi 65HAK5751.

## T-704 Back from standby

- Cause: decoder and connection are released 8 seconds after leaving, by a timer that stands still while the device sleeps deeply. After a night the old connection and decoder were used again.
- Change: `AwayClock` notes the time of leaving with the clock that counts sleep. Back after 8 seconds or more with the player still open: it is stopped and the title is opened again at once by the code that already did this after a release, live at the live picture, a movie at its place. After 5 minutes the live buffer is given up too. The same for the second picture of two channels at once.
- A paused movie stays paused. A window of the system in front of the app (paused, not stopped) counts only when the device slept.
- Files: `BackgroundReleaseLogic.kt`, `PlayerScreen.kt`, `SecondStreamLogic.kt`, `DualView.kt`.

## T-705 "Device performance: Automatic" looks at the cores

- Cause: only the memory counted (up to 1.5 GB is weak), so an entry-level TV with 2 GB got every animation.
- Change: with 1.5 to 2 GB, only small ARM cores (Cortex-A7, A35, A53, A55) and at most 1.55 GHz, "Automatic" gives the plain look. When the device does not tell the clock, small cores alone count as slow. Unknown cores change nothing. The picture cache, the buffers and loading of playlists stay as before. "Strong device" and "Weak device" are unchanged.
- Known limit: a stick with small cores at more than 1.55 GHz that does not tell its clock gets the plain look too; "Strong device" brings the full one back.
- Files: `SlowCpuLogic.kt`, `DevicePerf.kt`, `DevicePerfLogic.kt`, `SettingsHub.kt`, `DictT705.kt`.

## T-706 "Match frame rate: Automatic" for movies and episodes

- Cause: 24 pictures a second on a display at 60 Hz stand two and three pictures long in turn. "Automatic" changed the display for channels only.
- Change: the rate is read from the times of the first second of pictures while the title loads (MKV files do not state it). If the TV offers a fitting mode in the size it shows (24, 48, 120 Hz for films, 50 Hz for 25 pictures), the app takes it and the title waits for the TV before it starts. Nothing changes once a title plays. The next episode needs no change. Closing the player, leaving the app or opening a channel gives the usual mode back.
- Safety: leaving within 30 seconds of the first change, twice in a row, or a device that ignores the request twice ends it for this display. Choosing the setting again starts anew. Every wait has its own end (display 5 s, rate 10 s or 2 s of loaded film).
- Diagnostics: the line of the display names its mode and the rates it offers.
- New keys in `ipvio_display` (`film_tv`, `film_ok`, `film_bad`, `film_missed`, `film_trial`). This file belongs to the device and is not in a backup. No existing key changed.
- Known limit: a TV that offers only 60 Hz to apps shows films as before.
- Files: `FilmRateLogic.kt`, `FilmRate.kt`, `PlayerBuild.kt`, `OnDemandLoadControl.kt`, `PlayerScreen.kt`, `MainActivity.kt`, `LiveRate.kt`, `SettingsHub.kt`.

## Checks

| Check | Result |
|---|---|
| Unit tests, debug and bench builds, check scripts | 5,079 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean |
| Real player page on a simulated Android 9 TV that sleeps for 10 minutes (`docs/testing/FilmLab.kt.txt`) | The channel and the movie are opened again at once; the movie goes on at its place |
| The same page with a film of 23.976 pictures in an MKV file, line of 12 Mbit/s | With 60, 50 and 24 Hz offered: one change to 24 Hz while loading, none later. With 60 Hz only: no change |

Known limit of the wait: when the store is full before the TV has changed (a line much faster than about 100 Mbit/s), Media3 starts the title anyway; up to a second of it can then pass behind the black picture.

Not device tested. Device steps: B-1009, B-1010, B-1011. Translations not checked by native speakers.
