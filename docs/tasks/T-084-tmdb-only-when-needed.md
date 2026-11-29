# T-084 TMDB only when a card has no working picture; pictures in card size

## Goal

Fork owner's wish (29 Nov 2026): less network traffic. TMDB is asked only when a title has no picture; no TMDB search over
the whole library. Also from the image audit of the same day: pictures in card size, and no empty card while TMDB is asked.

## Findings

- Every movie and series card on screen started a TMDB search (`rememberMetaState`), also when its playlist picture loaded.
- `Classifier.run` asked TMDB for every movie and series after each playlist load, whatever "Automatic genres" said.
- Providers often give TMDB pictures in a large size as `tvg-logo`; only the app's own TMDB posters were asked in card size
  (`cardPoster`).
- A card whose pictures all failed while its TMDB search was still running showed no placeholder for a moment.

## Change

- `PosterLogic.kt`: `cardSize`, `own`, `needsTmdb`, `pick` (replaces `cardImages` / `cardImage` of T-082);
  `newestPictures` takes `small` and returns card-size addresses.
- `Components.kt`: `rememberMetaState(item, lookup)`: with `lookup = false` no TMDB search, only stored data, state done.
  `PosterCard` asks TMDB only via `needsTmdb`, tracks failed playlist and TMDB pictures, and always draws the placeholder
  under movie and series pictures.
- `HomeParts.kt`: `PosterTile` and `RowPosterCard` the same; `RowPosterCard` also asks when it is opened as a preview
  (the preview shows rating and description). `LandscapeCard` is unchanged (it shows TMDB scene images by design).
- `PosterPrefetch.kt`: prefetches the card-size addresses (the cards ask the same ones).
- `Store.kt` (`Classifier.restart`): runs only while `AppSettings.ipvioFilter` is on.
- `MainActivity.kt`: the Classifier effect also restarts when "Automatic genres" is switched.
- `PosterLogicTest.kt`: rewritten for the new functions.

## Not changed

The detail page, the big picture at the top, "Continue watching", the TMDB cache and its files, landscape cards.

## Risks

- With "Automatic genres" off (the default), "Top rated" rows and rating badges only show titles already known from earlier
  passes or opened detail pages; a fresh install has few or none.
- Cards show the playlist picture; its quality is the provider's.

## Acceptance criteria

1. With a TMDB key and the default settings, scrolling Movies with working playlist pictures causes no TMDB requests.
2. A card without a playlist picture, or with a broken one, shows the TMDB poster (or the title).
3. Switching "Automatic genres" on starts the pass over the library; switching it off stops it at the next list change.
4. No movie or series card is ever empty.

## Test results

`./gradlew testDebugUnitTest assembleDebug` on 29 Nov 2026: build successful, 823 unit tests green. `behaviour-check.sh`: 46 markers, 0 missing. `english-check.sh`: no German word. Not tested on a device; traffic not measured.

## Status

Implemented, waiting for the device test.
