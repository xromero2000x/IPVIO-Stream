# T-663 Help when the picture is too heavy

**Goal:** Approved by the repository owner on 29 Dec 2026 (audit, solution and fix; FR-05, FR-06, FR-07 of `docs/audit/formats-remaining-2026-12-29.md`): a weak device helps itself instead of showing stills or a black screen.

## Audit

| Case | Before | Cause |
|---|---|---|
| No first picture although the film is loaded | Loading sign, two reconnects of the same file, then "no data" after about 90 s | Media3 stays in buffering until the first picture; the watchdog of the app took that for the network |
| Decoder much too slow | A notice; the next episode slow again | T-654 only told it |
| Picture freezes while the sound runs | Nothing | The check left out "no picture at all" because of a screen that is off |
| 10 bit the decoder does not name | Tried like any other | Media3 accepts formats above the stated abilities |
| Time of day corrected after the start of a box | Could look like a long wait | The check used the time of day |

A large list from practice (names compared, approximate): 3,922 movies and 4,957 episodes state 4K; 2,836 (72 %) and 4,335 (87 %) of them have a smaller version.

## Solution

1. `HungPicture`, `pictureHangs`: loaded for 5 s ahead (or the buffer is full), waiting, no first picture, and the decoder finished nothing for 10 s: other version, else opened anew once, else held with the message of T-654. "Play sound only" switches the picture track off, because the player waits for it otherwise.
2. `SlowPicture`, `lighterVersion`: 15 s instead of the planned 10 s, and still slow at the last look: a short load of the device, such as the playlist update at the start, must not change the version. Never a larger version, once per title. 4K counts for the learned limit of the device as with stutter.
3. `PictureMemory`: series and stated quality, until the app is closed.
4. `deepPicture`: another version of at most the same size, once per title; else a notice, once per series.
5. A version taken in the player menu stays.

**Affected files:** `NoPictureLogic.kt`, `PlayerScreen.kt`, `DictT663.kt` (new), `Lang.kt`.

**Not changed:** Live TV and catch-up; titles with one version only get the message or the notice; versions whose size the list does not state are only taken next to Full HD or 4K.

**Acceptance criteria and device steps:** B-982, T536.

**Risks:** Medium. A wrong alarm would change to a smaller picture; the viewer can take the larger one in the menu and it stays. No stored data change except the existing learned 4K limit ("Quality" settings, can be reset).

**Test results:** `docs/testing/PictureLab.kt.txt`, real player screen with simulated decoders: hanging decoder with an HD version: HD plays; without one: opened anew once, message, "Play sound only" plays; decoder with 4 pictures a second: HD at the same place, opened again it starts with HD without a connection to the heavy file; 10 bit: HD, or the notice; healthy decoder: nothing changes. The slow case ran without sound, because the audio track of the test environment runs too fast. Unit tests and builds: see WORK_STATE.

**Status:** done, not device tested.
