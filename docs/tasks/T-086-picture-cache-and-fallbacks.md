# T-086 Pictures: disk cache regardless of server headers; first available picture

## Goal

From the picture audit of 29 Nov 2026 (points 2, 5, 6, 7), chosen by the fork owner.

## Findings

- Coil respects the server's cache headers by default: pictures sent with `no-cache`/`no-store` never reach the disk cache,
  so they are downloaded again on every display and the prefetch of T-083 has no effect.
- `LiveBundleLogic.bundleNow`: a channel with several qualities shows the best variant; when that one has no `tvg-logo`
  the row has no logo although another variant has one.
- `M3uParser.parseLines`: a series took the `tvg-logo` of its first episode only.
- `buildHome` and the search: `PlaylistLogic.firstPerKey` keeps the first copy of a movie listed several times, with or
  without picture.

## Change

- `DevicePerf.kt`: `respectCacheHeaders(false)` on the image loader.
- `LiveBundle.kt`: `withLogoOf(rep, others)`; the bundled row takes the first logo among its variants when it has none.
- `Models.kt` (`SeriesAcc.logo` is now `var`): while the series has no picture, each further episode's `tvg-logo` is taken.
- `PlaylistLogic.kt`: `firstPerKeyWithLogo`; the kept copy (id, stream, title unchanged) takes the picture of a later copy
  when it has none. Used in `HomeScreen.kt` (`buildHome`) and `SearchScreen.kt`.
- `PictureFallbackTest.kt`: six tests.

## Not changed

The cache files (`PlaylistCacheIO`: a series picture is stored as before, only chosen better); which variant or copy is
kept and played; ids.

## Risks

- Pictures that the provider changes under the same address can stay old in the disk cache until Coil's cache evicts them.
- A copied item (`Item.copy`) is a new object: lookups by id are unaffected (checked in `LiveTab.kt`, `PlayerLive.kt`).
- The series fix applies after the next playlist parse (refresh), not to an already stored list.

## Acceptance criteria

1. Pictures shown once load from the disk afterwards, also from servers that send `no-cache`.
2. A channel whose best quality has no logo shows the logo of another quality.
3. A series whose first episode has no picture shows the picture of a later episode (after a playlist refresh).
4. A movie listed twice, first without picture, shows the picture of the second copy.

## Test results

`./gradlew testDebugUnitTest assembleDebug` on 29 Nov 2026: build successful, 831 unit tests green. `behaviour-check.sh`: 52 markers, 0 missing. `english-check.sh`: no German word. Not tested on a device.

## Status

Implemented, waiting for the device test.
