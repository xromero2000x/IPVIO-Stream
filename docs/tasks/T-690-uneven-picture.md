# T-690 A stuttering picture is opened anew once

**Status:** done in code, not device tested. Ordered by the repository owner on 29 Dec 2026 (same report as T-689).

**Goal:** the app does by itself what the viewer did by hand: open the movie anew at the same place when the picture stutters although the sound goes on. Before, it acted only on a standing picture (T-677) and on stills (T-663).

**Solution:** `UnevenPicture` looks at the pictures shown and dropped, in windows of about six seconds. Two in a row with at least a fifth dropped: the stream is opened anew at the same place, with a new decoder and a new sound output (`restartPicture` of T-677: the old connection ends first). Once per title. If it stutters on, `SlowPicture` looks for a smaller version as before. Above Full HD a picture of stills goes to the smaller version at once. After two titles in vain nothing more is tried until the app is closed: the device is too weak then.

**Not looked at:** Live TV and catch-up, a pause, loading, jumps, another speed, a file that cannot jump, the first seconds after a key press.

**Affected files:** UnevenPictureLogic.kt (new), PlayerScreen.kt.

**Risks:** Medium, player core. A false alarm costs a loading sign of a few seconds, once per title. A smaller version on a device that is really too weak comes about 15 to 20 seconds later up to Full HD. Pictures that are shown unevenly without being dropped are not noticed.

**Laboratory** (`docs/testing/PictureLab.kt.txt`, real player page, simulated decoder, sound off):

| Case | Result |
|---|---|
| Healthy movie | Nothing happens |
| Stutters, new decoder is fine | Opened anew at the same place, smooth afterwards; the version stays |
| Stutters on | Opened anew once, then the smaller version |
| Only stills, 4 pictures a second | Smaller version, as before |

**Tests:** T556, B-1003.
5,033 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean.
