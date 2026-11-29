# T-081 Movie and series posters stay empty after a playlist load

## Goal

Fork owner's report (29 Nov 2026): while and after the playlist loads, only the first movie and series pictures appear;
the others stay empty.

## Findings

- `PosterCard` (`Components.kt`), `PosterTile` and the wide card in `HomeParts.kt` showed no picture for a movie or series
  until `rememberMetaState` was `done`, that is until the TMDB search for that title had finished. Only then did they fall
  back to the provider's picture (`tvg-logo`).
- `Classifier.run` (`Store.kt`) starts after every playlist load (delay `DevicePerf.profile.genreDelayMs`) and asks TMDB for
  every movie and series not yet known, 12 at a time, plus a second pass for countries. It runs whatever the
  "Automatic genres" switch says (ratings, Top rated and the genre rows use its results).
- Both used the same request queue (`MetaRepo.gate`, 6 slots). The cards on screen therefore queued behind the background
  requests. The first cards were asked before the background pass started; the rest waited, empty.
- Not verified on a device or with the owner's playlist: the order of events is read from the code (**unverified** cause).

## Change

- `PosterLogic.kt` (new, pure): `cardImage(live, logo, tmdbPoster)`: TMDB poster when known, otherwise the provider picture at once.
- `Components.kt` (`PosterCard`), `HomeParts.kt` (`PosterTile`, wide card): use `PosterLogic.cardImage`.
- `Meta.kt`: second request queue `bgGate` (3 slots) for background requests; `basic(ctx, item, bg)` and `get(url, bg)`
  take the queue; `fillCountry` uses it.
- `Store.kt` (`Classifier.run`): asks with `bg = true`.
- `PosterLogicTest.kt`: four tests.

## Not changed

The TMDB cache files, the matching rules, the Classifier order and pauses, the card layout and placeholders.

## Risks

- A card can switch from the provider picture to the TMDB poster a moment later (one image change).
- The background matching gets at most 3 parallel requests instead of 6 (shared with the cards); a first full pass over a
  large library can take longer. Cards on screen are faster.

## Acceptance criteria

1. After adding or refreshing a playlist with `tvg-logo` pictures, all movie and series cards that come into view show a
   picture right away (provider picture or TMDB poster), also while the background metadata matching is running.
2. With a TMDB key, cards switch to the TMDB poster shortly after.
3. Without any picture the placeholder (title on a coloured surface) shows as before.

## Test results

`./gradlew testDebugUnitTest assembleDebug` run by the assistant on 29 Nov 2026 (result in the commit message). Not tested on a device.

## Status

Implemented. The picture order was changed again by T-082 (provider picture first, TMDB as fallback).
