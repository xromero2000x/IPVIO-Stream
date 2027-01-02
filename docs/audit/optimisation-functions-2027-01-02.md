# Audit: what can still be made lighter (2 January 2027)

Read at `dfb238a9`. Findings only, no app code changed. Goes on from `optimisation-2026-12-30.md` and `small-devices-2026-12-30.md`; what stands there is not repeated.
Reference device: Hitachi 65HAK5751 (1.5 to 2 GB memory, 8 GB storage). **Nothing here was measured on a TV.** "Measured" means on the build computer, which is much faster: the numbers compare two ways of doing something, they are not the time on the device.

**OF-04 and OF-05 were looked at again the same day: `details-and-files-2027-01-02.md` corrects both, and the proposals T-730 and T-731.**

## Findings

| ID | Function | Severity | State | Finding |
|---|---|---|---|---|
| OF-01 | Movies, episodes | medium | files measured, effect on a TV not | While a title plays, the place is saved every 5 seconds (`PlayerScreen.saveProgress` from the tick). Each time two whole files are written again: `ipvio_eprog` (up to 400 titles) and `ipvio_watch` (30 entries). That is 1,440 file writes an hour, on the storage the reserve of the movie (T-721) uses at the same time. Size per round: 22 KB with 60 titles, 92 KB with 400. The list of started titles also changes in memory each time, so what is calculated from it is calculated again |
| OF-02 | Playlist | high if it applies, else none | code; cost measured | A get.php login loads through the provider's API first, without the lines of the episodes. If the API answers incompletely, or with HTTP 401/403, and get.php works, `xt_api_<key>` = false is stored and the API is not tried first again. One bad moment of the provider is enough: from then on the whole list (81 to 83 MB) is loaded. Whether the owner's devices are in this state is unknown |
| OF-03 | Playlist | medium | measured | An unchanged list costs almost nothing. 50 more movies cost the whole work again: every entry is read and the whole database written. See the table below |
| OF-04 | Detail page | low to medium | code only | `MetaRepo.details` asks one service after the other and hands over the result at the end. The description and genres wait for the rating service (OMDb), although they are there already. Applies only when a key for OMDb is built in and the rating is not known yet |
| OF-05 | Storage | low | code only | Each title with details has its own file in `meta3`. When a title leaves the playlist only its entry in the index goes (`dropGone`), its file stays for good. It grows slowly; the size on the owner's devices is unknown |
| OF-06 | Opening a movie, jumps | low to medium | connections measured | Opening an MKV at a stored place takes 2 connections when its index is at the front and 4 when it is at the end. If the provider redirects each request, every one of them counts twice: 4 and 8 requests. With 200 ms per answer, the last one started 0.9 s and 1.7 s after the first. Whether this provider redirects is unknown |

### Loading the list (OF-02, OF-03)

Real list of the owner: 69,094 titles, 328,792 episodes. Measured with `docs/testing/ChangeLab.kt.txt`, one run.

| Case | Whole list, 83 MB | One line per series, 15 MB |
|---|---|---|
| Nothing changed | 0.26 s | 0.07 s |
| 50 more movies | 4.4 s (9.9 s of processor time) | 2.0 s (3.8 s) |

The right column stands for the way through the API; the API itself answers in another format, so it is an approximation. Without the download from the provider, which comes on top.
In the small list about half of the work is the database: ranks 21 %, finishing 15 %, rows 14 % (samples, rough). Each row is written once and then changed once more for its rank.

Between the two lists of the owner: no entry gone, 23,617 new, 77 changed. So most of what is written again is the same as before.

## In order, nothing to do

- An unchanged list is recognised after the download; neither read nor written again.
- The programme guide is kept for 12 hours and rests while something plays; the short guide asks at most 6 addresses at a time and not twice for the same one.
- Pictures: small colour format, two decoders, bounded storage.
- Finding genres, the row of the TV's home screen and the silent refresh wait while something plays.
- Start buffers of the player are already short (1.0 to 1.5 s); shorter would risk stops.

## Proposals, in this order

| Task | What | Gain | Risk |
|---|---|---|---|
| T-728 | OF-01: keep the place in memory every 5 s, write it every 30 s and at once on pause, jump, end, next episode, Back and leaving the app | 6 times fewer writes during a movie | Small: after a power cut a title may start up to 30 s earlier than now |
| T-729 | OF-02: when a login is on the whole list, try the API again once a week, in the background, never while something plays. The shown list stays if it fails | 5 times less to load and about half the work, only for devices in this state | Medium: playlist core. Existing key and meaning stay; the time of the last try needs a new key |
| T-730 | OF-04: show description, genres and trailer at once, the rating when it comes | One answer less to wait for | Small; the rating appears a moment later |
| T-731 | OF-05: delete the files of titles gone for a long time, in small steps while nothing happens | Storage only | Small: a title that comes back is asked for again |

Not proposed now:
- OF-03, writing only what changed: the largest gain when a list changes, but it rebuilds the heart of the playlist. It belongs to T-522 and needs the times of a real TV first.
- OF-06, remembering where the provider redirects to: such addresses may be valid only briefly, and a wrong one costs more than it saves. Only if the provider is known to redirect.

## What the owner can look up

Settings > Diagnostics, after a start, the line of the provider:
- "Xtream, loaded through the provider's API": OF-02 does not apply, T-729 brings nothing.
- "loading through get.php", or no line about the API: OF-02 may apply.

The lines "Speed S7" and "Load stats" there give the real times of the TV, needed for OF-03.

## Not checked

Times on a TV; how long the storage needs for one write of OF-01; the times of TMDB and OMDb. An MP4 with its index at the end was not measured (the test file could not be made).
