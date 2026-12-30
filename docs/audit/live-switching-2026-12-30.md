# Audit: the app leaves a 4K channel by itself (30 Dec 2026)

Asked by the repository owner: a channel that plays well must not be disturbed. Seen on a TV: some seconds after a 4K channel starts, the app goes to Full HD; loading circle or "Connection stalled". Read at `56598f6b`. No app code changed. **T-720 was approved and coded on the same day.** Which message stood on the screen is not known, so which case it was on that TV is **unverified**.

## What changes the stream of a channel (default settings)

| | Cause | When | Message |
|---|---|---|---|
| LS-01 | `ReserveWatch` / `lineTooSlow` (T-678) | the reserve is below 1.5 s three times in 10 minutes, or less than 95 % arrives for 20 to 30 s | "Data arrives too slowly – switching to ..." |
| LS-02 | `SlowPicture` + `LatePictures` (T-666) | less than 8 pictures a second for 14.5 s | "Stuttering – switching to ..." |
| LS-03 | `HungPicture` (T-663) | loaded, but no first picture for 9.5 s | "Format not playable – switching to ..." |
| LS-04 | `FrozenPicture` (T-677) | the picture stands for 8 s: opened anew; the second time a smaller version | "Stuttering – switching to ..." |
| LS-05 | `PictureMemory.insteadOf` (T-666) | the 4K version is opened again after LS-02 to LS-04, until the app is closed | none |

## Findings

1. **LS-01 can fire while nothing is wrong (high).** A low reserve counts although the picture never stopped. A live server sends in real time, and playback starts with 1 to 1.5 s, so the reserve of a good channel can stay small. Simulation with `ReserveWatch` (JVM, 200 runs each, 20 minutes, the server sends exactly what is played): bursts of 2 or 2.8 s with a reserve of 3 s: switched in 200 of 200 runs, after 49 to 59 s, without a single stop. Reserve 4 s and bursts of 2.8 s: 200 of 200. Reserve of 5 s and more: none. A short dip every 2 to 3 minutes that the viewer never sees: switched in 102 to 200 of 200, after about 8 minutes.
2. **A 4K version chosen by the viewer is only respected when it was chosen in the player menu (high).** `byHand` is set in one place. Choosing it in the menu of a channel in Live TV, in the channel list of the player or in the search does not count.
3. **The switch opens the new connection while the old one closes (high).** `ZapCalm` gives a rest of 250 to 700 ms only when the channel changes, not for another version. A provider with one connection may then refuse or send nothing; after 10 s the watchdog shows "Connection stalled – retrying (1)". Effect at this provider: **unverified**.
4. **What was learned stays (medium).** After LS-01 on two titles the limit applies to all channels and movies for a day or more; two LS-02 cases in 4K limit all titles to Full HD until reset in the settings.

## Proposal T-720

- A channel whose picture runs is never changed. Only stops the viewer sees count: three within two minutes, or a steady lack with stops. The reserve alone counts for nothing.
- A version chosen by the viewer, anywhere, is never replaced. When it really cannot follow, a short message names the lighter version in the player menu. Only when no picture comes at all does the app act.
- When a switch is needed: first close, a short rest, then open; at most one switch per channel and visit.
- Nothing is learned from a case without visible stops. A 4K channel chosen again opens in 4K.
- Files: `LineLogic.kt`, `PlayerScreen.kt`, `NoPictureLogic.kt`, `LiveTab.kt`. Player core: needs approval. Movies keep their rules.

Risk: on a line that is truly too slow, the first stops are seen before the app reacts (today it may react before the first one).
