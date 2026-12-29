# T-671 Live TV at 50 Hz by itself

**Changed by T-679:** the display changes only when a title opens, no longer while a channel plays.

**Goal:** Ordered by the repository owner on 29 Dec 2026 (LT-07, `docs/audit/live-tv-rest-2026-12-29.md`): smooth Live TV on old Xiaomi boxes, old Fire TV sticks and Android TVs, automatic and without a question.

## Why

European channels send 25 or 50 pictures a second, the boxes run at 60 Hz. The old default "Only seamless" does nothing below Android 11, and nearly nothing above.

## Solution

1. "Match frame rate" has the new value "Automatic", the default for everybody whose setting was on and not "Always". For films and series it is the same as "Only seamless".
2. `LiveRateMachine` (pure logic) and `LiveRate` (Android side): when the display offers 50 Hz in the size it shows, a channel or catch-up with 25 or 50 pictures gets it as the display mode of the window, on every Android version. It stays between channels and in the menus. A film, a series, leaving the app, or 5 s of a channel with 30 or 60 pictures give the usual mode back.
3. The first change per display is a trial: after 20 s on one channel. Leaving the player within 30 s, or the end of the app in that time, is a bad sign; two of them in a row end it for this display. Whoever stays longer has seen a picture: the count starts again. Zapping inside the player never counts. After 3 minutes it counts as good. An unfinished trial always gives the mode back when the player closes.
4. Known and good: the change comes when the channel begins to load.
5. A device that does not follow within 4 s is asked twice, then no more.
6. For 6 s after a change the first error of the sound output does not count for T-655, and slow pictures do not count for T-654, T-663 and T-666.
7. Nothing happens on phones and tablets, on displays without 50 Hz, on displays at 50 or 100 Hz, and when "Match content frame rate" is off in the system (Android 12 and newer).
8. "Always" takes 50 Hz before 25 Hz for 25 pictures.
9. Report: display before, rates offered, asked, reached, given back and why.

## Changed after the plan was shown

The plan counted every channel left within 20 s after the first change. Looking through channels would then have switched the function off for good. So the first change waits until somebody stays on a channel, and the time for a bad sign was 60 s.

Changed on the owner's order after the merge: 30 s instead of 60 s, and only two bad signs in a row. Opening channels from the list and going back after 20 to 80 seconds, twice on any two days, had switched the function off for good. Limit: a viewer who waits longer than 30 s in front of a black TV is not counted, and the app tries again the next time.

**Affected files:** `LiveRateLogic.kt`, `LiveRate.kt`, `DictT671.kt` (new), `FrameRateModeLogic.kt`, `DisplayRate.kt`, `FrameRateProbe.kt`, `Playback.kt`, `PlaybackSummary.kt`, `PlayerBuild.kt`, `PlayerHandover.kt`, `PlayerScreen.kt`, `MainActivity.kt`, `SettingsHub.kt`, `SettingsReset.kt`, `Lang.kt`.

**Stored data:** new key `fps_auto` in `ipvio_playback`; new file `ipvio_display` (what is known about this display), on purpose not part of the backup. Nothing existing changed.

**Risks:** Medium. The app can not see whether the TV shows a picture: somebody who leaves a black TV on for more than 3 minutes would confirm it; "Match frame rate" > "Only seamless" ends it. Two early exits by chance switch it off; choosing "Automatic" again starts anew. A display change could make some devices restart the screen of the app (**unverified**).

**Test results:** 4,965 unit tests, 0 failed, 3 skipped (`LiveRateLogicTest`: 18 new); debug and bench builds green; all check scripts clean. Three existing tests asked for the new key in the reset and in the
lists of files outside the backup: both done. Laboratory, the real player screen: the first change is asked after 20 s on the channel, the channel goes on without a reconnect; a display known as good is asked while the
channel loads; a device that does not follow gets its mode back after 4 s; "never" in the system is respected; T-666 still takes the smaller version. Its display always says 60 Hz, so a change that succeeds is only
covered by the unit tests.

**Acceptance criteria and device steps:** B-989, T543. **Status:** done, not device tested.

After this change: 4,968 unit tests, 0 failed, 3 skipped; debug and bench builds green; all check scripts clean. Not device tested.
