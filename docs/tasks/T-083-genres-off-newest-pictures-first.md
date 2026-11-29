# T-083 Genres off once; pictures of the newest titles first

## Goal

Fork owner's wish (29 Nov 2026):
1. The automatic genres are switched off, so the provider's categories show everywhere.
2. Pictures (posters, portraits, logos) of the most recently added content load first.

## Findings

- Movies and series: `AppSettings.ipvioFilter` ("Automatic genres", key `ipvio_filter` in `ipvio_settings`) defaults to off,
  but a stored "on" is kept.
- Live TV: `LiveSettings.genres` (key `genres`) defaults to off since T-079. `LiveSettings.save` writes this switch together
  with every Live TV setting, so an install updated from 1.5.2 (default on) that ever saved a Live TV setting keeps "on".
- Card pictures load only when a card is on screen; nothing was loaded ahead. `Classifier.run` asked TMDB for all series
  first, then all movies, in playlist order.
- "Recently added" uses the provider's added date (`Item.added`), or the playlist order (last entry first) without dates
  (`RecentSortLogic`).

## Change

- `Store.kt` (`AppSettings.init`): one-time switch-off of `ipvio_filter`, marked by `genres_off_v1` (per profile).
- `LiveTimeshift.kt` (`LiveSettings.init`): one-time switch-off of `genres`, marked by `genres_off_v1`.
- `RecentSortLogic.kt`: `interleave(a, b)`.
- `PosterLogic.kt`: `newestPictures(movies, series, n)`.
- `PosterPrefetch.kt` (new): after a playlist load (1.5 s after the first screen), loads the playlist pictures of the
  80 newest movies and 80 newest series (30 each with "Weak device") into Coil's disk cache, two at a time, newest first;
  pauses while something plays; a new list stops the old run. Memory cache is not used for these requests.
- `MainActivity.kt`: starts `PosterPrefetch` for every new list.
- `Store.kt` (`Classifier.restart`): newest movies and series first, in turns.
- Tests: `RecentSortLogicTest`, `PosterLogicTest`.

## Not changed

Storage names; the meaning of both switches; the card layout; live channel logos (channels have no added date);
the order of rows on the screens.

## Risks

- Visible change for users who had switched the genres on: they are off once and have to be switched on again.
- Up to 160 extra picture downloads after every playlist load (also after a daily refresh; most are disk cache hits then).
- Prefetch decodes each picture once at a small size; on very weak devices this is some extra work in the first minute.

## Acceptance criteria

1. After installing over an install with genres on: movies, series and Live TV show the provider's categories.
2. Switching the genres on again in the settings is kept after a restart.
3. Right after a playlist load, the "Recently added" row on the home page and in Movies and Series shows pictures at once.

## Test results

`./gradlew testDebugUnitTest assembleDebug` on 29 Nov 2026: build successful, 819 unit tests green. `behaviour-check.sh`: 43 markers, 0 missing. `english-check.sh`: no German word. Not tested on a device; the speed effect is not measured.

## Status

Implemented, waiting for the device test.
