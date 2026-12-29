# Audit: spaced jumps, raw names, sound of two apps (29 Dec 2026)

Ordered by the repository owner. Read: `PlayerScreen.kt`, `PlayerHandover.kt`, `PlayerBuild.kt`, `DualView.kt`, `LivePreview.kt`, `DetailScreen.kt`, `SearchScreen.kt`, `PosterCaptionLogic.kt`.
Tried: `docs/testing/SoundFocusLab.kt.txt` (the real player screen without a device).

| ID | Finding | Cause | Solution |
|---|---|---|---|
| MJ-03 | Ten presses to the right with short pauses open a connection for nearly every press outside of what is loaded | The jump starts 450 ms after the last press, whatever the viewer does | T-680: 450 ms when the place is already loaded, 700 ms after one press, 1.1 s in a series of presses or while the jump before still loads. OK jumps at once |
| GA-10 | "FR ★ Title - 2023" in the search and on the detail page; two marks in some names | Only the line under a poster was cleaned | T-681: the same rule in both places. Mark and year stay visible beside it. Stored titles, search, favorites and metadata keys are not touched |
| UP-05 | Two apps can be heard at the same time; the voice assistant and a call are not heard | No player asks the system for the sound | T-682: the player of the player screen asks. Short loss: pause, then on by itself. Another app takes over: pause until Play |

## Traps found on the way

- **A box that refuses the sound to every app:** the player would never start. After a refusal before the first sound it plays without asking, as before.
- **Another app that never gives the sound back:** Play would do nothing, because the player already "wants" to play. Play pauses first, then asks anew.
- **Player kept for the next title or used as a preview:** it must stop asking, or a preview without sound would stop the music of another app.
- **Second picture with sound:** it is muted while the player has lost the sound.
- **Two results that differ only by the mark:** the search shows the mark beside the quality.

## Not covered

The multi view (several pictures at once) does not ask for the sound. The banner on Home and the title bar of the player show the whole name. Digits (10 to 90 %) jump at once, one connection each.
