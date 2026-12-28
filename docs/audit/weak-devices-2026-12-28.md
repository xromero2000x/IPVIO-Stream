# Audit: what can go wrong on a weak device (2026-12-28)

Question of the repository owner: which problems are to be expected on less powerful devices? Read at `5c06c65e` (T-648 included). **Findings only, no app
code was changed.** Based on the code, on the real M3U Plus list of the owner (23 MB, 109,288 entries; no address or title is repeated here), on the Media3 engine
with a local server, and on the emulator run in `docs/quality/weak1-autotest-2026-12-16.md`. **Nothing was measured on a real device.** One run per case.

## Not a problem with this list

| Point | Measured |
|---|---|
| Memory for the playlist | the whole list keeps 11 MB (18,856 titles); a weak device keeps fewer (1,877 channels, up to 5,000 movies and series, 4 MB estimated). Budget with a heap of 192 MB: 123 MB |
| Memory for playback | 24 MB with a heap of 192 MB, never above that in 40 jumps (`many-jumps-2026-12-28.md`) |
| Storage | about 290 MB free are asked for, of which 268 MB are the reserve |
| Weak device recognised | up to 1.5 GB of memory: no animations, small pictures, no preview on Home, search index later |

## Findings

| ID | Severity | Finding | Proven |
|---|---|---|---|
| WD-01 | high | **The refresh goes on while a movie plays.** It does not start during playback, but `pauseForKeys` pauses a running one only for keys. With "at every start" it begins about 8 s after Home, so a movie opened then shares processor, line and storage with the download, the parse and the database. On the weak emulator a whole load took 25 to 47 minutes, with a much larger list and a test build. An unchanged list is recognised after the download, and the rest is skipped | code |
| WD-02 | high, only with a strict provider | **The next title right after another one can end at once.** T-648 waits only for a title the server has answered before. When the provider still counts the connection of the movie, the channel or the preview before, the first request of the next title gets 403 and "Access denied" appears. Once a pause was learned in the same player, it works | engine: next title ended with 403; with a learned pause it played after 3 s |
| WD-03 | high for some files | **A file without an index cannot jump, and the player does not say so.** AVI: 9,216 episodes and 159 movies of the list. With an index every jump was right. Without one, each jump and each "Resume" starts at 0; the saved place is then overwritten. How many files have no index is unknown | engine: jump to 100 s showed second 0. Overwriting: code |
| WD-04 | medium | **The test APK measures all the time.** The `bench` build takes a stack sample every 50 ms during every load, and has a text made for every message of the main thread as long as it runs. On the emulator the samples took 651 of 2,432 s of the parse. The build for users has none of this | code; time from the emulator run |
| WD-05 | medium | **TVs with 2 GB count as normal.** "Automatic" is weak up to 1.5 GB only and does not look at the processor. A slow TV with 2 GB gets animations, the kept Home page and the preview on Home, which opens a second connection and a second decoder. "Weak device" by hand switches the look, but the small loading way (`leanLoad`, `weakWindow`) and the player buffer still follow the detected memory | code |
| WD-06 | medium | **4K.** 2,279 movies and episodes and 179 channels carry 4K in their name. The app prefers a smaller source, if there is one. Where 4K is the only one, a device without the decoder shows an error or stutters; there is no warning before. A buffer of 24 MB holds about 8 s at 25 Mbit/s | list, code, calculated |
| WD-07 | low | AVI opens with three connections (header, index at the end, film). With a strict provider the start took 7 s instead of 1 s; it worked | engine |
| WD-08 | low | Old picture formats in AVI (XviD, DivX) are often decoded by the processor, or not at all. **Unverified** on a device | - |
| WD-09 | low | After some time in the background a TV with little memory ends the app. The place in a movie is saved every 5 s, so little is lost; the start page comes again | code |

## Proposal

| Task | Content | Weak device | Strong device | Approval |
|---|---|---|---|---|
| A (WD-01) | A running refresh pauses while the player is open, at the same steps as for keys, and goes on afterwards. An open download connection may be cut by the server meanwhile; then it resumes or starts again | pause until the player closes | the same | yes, playlist core |
| B (WD-02) | The first request of a title waits as well, if this app closed a connection to the same provider less than 30 s ago. A title that is really refused would be reported up to a minute later in that case only | the same | the same | yes, player core |
| C (WD-03) | When the player knows that a file cannot jump: say so, ignore the jump, keep the saved place | the same | the same | yes, visible |
| D (WD-04) | Switch off samples and message texts in the test APK, unless a measurement is asked for | the same | the same | no, test build only |
| E (WD-05) | "Weak device" by hand also uses the small loading way. "Automatic" up to 2 GB: only the preview on Home off | both | unchanged | yes, visible |
| F (WD-06) | A note on the detail page when only 4K exists and the device cannot decode it | where it applies | where it applies | yes, visible |

Solution for A, D and E: `weak-devices-solution-2026-12-28.md` (it corrects task E: the small loading way brings nothing with this list).

Order: A and D (felt every day), B, C, E, F.

## What the owner can do today

1. Settings > General > "Device performance": "Weak device" on a slow TV, also with 2 GB.
2. After the start wait until the refresh has ended before a movie, or refresh once a day instead of at every start.
3. "Live preview on the home screen" off.
4. Choose the Full HD version instead of 4K.

## On the device

1. Start the app, open a movie after 15 s and watch 10 minutes: stutter in the first minutes points to WD-01.
2. An episode as AVI: jump to the middle. A start at 0 is WD-03.
3. A movie, Back, at once another movie; the same after a channel. "Access denied" is WD-02.
4. Settings > Diagnostics after an evening: lines "Refresh:", "Provider:", "Jump:", and the last end of the app.
