# T-689 The TV guide rests while a title plays

**Status:** done in code, not device tested. Ordered by the repository owner on 29 Dec 2026 after a report: on a Xiaomi TV A 43 (2025) a movie in H.264 with 5.1 sound stuttered at the start while the sound was fine, and ran smoothly when it was opened again later.

**Cause (likely, not proven on the device):** the guide load waited only for two seconds without a key and then downloaded and read the guide file, the heaviest work after the start. Watching a movie is just that: no keys. The playlist refresh already rested (T-649), the guide did not.

**Solution:** the load uses `RefreshRest`. A title opens: the download ends, and the file is loaded again after the player closed. Movies and episodes always; a channel only when a guide not older than 24 hours is shown, because its viewer may be waiting for one. "Reload" by the viewer never rests. In the background it goes on as before.

**Affected files:** Epg.kt, RefreshRest.kt, PlayerScreen.kt (the kind of the title is known before the background work looks). Nothing stored changes.

**Limits:** the short read of the stored guide at the start is not held back. Whoever opens one title after the other gets the new guide later; the stored one stays.

**Tests:** T555, B-1002. `docs/testing/GuideRestLab.kt.txt` (real load, slow local server): connection free after 0.2 s, nothing asked while the movie plays, whole guide afterwards; channel with and without a guide, reload by hand, stop during a rest.
5,033 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean.
