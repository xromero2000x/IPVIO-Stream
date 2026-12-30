# T-703 A download never fills the storage

Ordered by the repository owner on 30 Dec 2026 (HF-01 of `docs/audit/other-functions-hitachi-2026-12-30.md`), with the wish for a plain question: "this takes x GB, y GB stay free".

## What was wrong

| Place | Finding |
|---|---|
| Start | 2 GB free were enough, whatever the size of the movie. A season started all episodes after the same look |
| Queue | Waiting downloads were not counted |
| While loading | Nothing looked at the free space |
| Storage full | The part stayed on the storage, so it stayed full: the refresh of the playlist stops below 256 MB plus 90 % of the list, settings may not be saved |
| "Retry", "Resume" | No look at the space at all |

## Ways compared

| Way | Verdict |
|---|---|
| Question only | A press on OK without reading still fills the storage; nothing when the provider names no size |
| Look while loading only | Safe, but the viewer loses an hour of loading without a warning |
| **Both** | Chosen. The question informs, the look while loading covers retry, resume, a restart, an unknown size and everything else that writes |

Size: the same request as the download itself, closed as soon as the length is known. HEAD and byte ranges are refused by some providers. For many episodes three are asked one after the other and the rest is estimated, so that a season does not open twenty connections. It gives up after 12 seconds.

## Change

- `DownloadSpaceLogic.kt` (rules), `DownloadAsk.kt` (the window, above the app like the short messages), `DownloadStore.kt` (`room`, `watchSpace`, `dropForRoom`), `DownloadUi.kt`, `MainActivity.kt`, `DictT703.kt`.
- Reserve 1 GB on the storage of the device, 100 MB on an SD card or a USB stick. While loading a quarter of it is play for other writes.
- Nothing new is stored: the sizes asked and the reason of a stopped download live until the app is closed.
- The fixed limit of 2 GB before a start is gone.

## Risks and limits

- A provider that allows one connection may refuse the question while another download or title runs; the size is then "not known" and the look while loading protects.
- HLS and DASH: size not known before the start.
- With an unknown size the storage reaches 1 GB before the download ends and its part is deleted.
- Translations not checked by native speakers.

## Checks

5,085 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean. The real engine with a local server (`docs/testing/DownloadLab.kt.txt`): one request for a movie, three for five episodes; a movie of 900 GB is refused, and when started anyway it is stopped, its part deleted, the next one loads to the end; repeat, removal and a file without a length work.

The windows were looked at in pictures (French), except the short one while the size is asked: the picture tool does not cope with the turning circle there.

Not device tested. Device steps: B-1012.
