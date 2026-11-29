# T-082 Posters: the playlist's picture first, TMDB as fallback

## Goal

Fork owner's wish (29 Nov 2026): movie and series cards (home page portraits, rows, grids) show the picture from the
IPTV playlist first; the TMDB poster is used last. Report: on the home page many portrait cards stay empty.

## Findings

- After T-081 the cards preferred the TMDB poster and showed the playlist picture (`tvg-logo`) only until TMDB answered.
- `RowPosterCard` and `PosterTile` (`HomeParts.kt`, the home page portraits) drew the placeholder only when there was no
  picture address at all. A picture address that did not load (dead link, slow or refusing image server) left the card
  empty: only the background gradient showed. `PosterCard` (`Components.kt`) already drew the placeholder under the picture.
- None of the cards tried a second picture when the first one failed.
- The owner's playlist could not be fetched from the assistant's environment (plain HTTP is not allowed there), so the
  reason why provider pictures fail is **unverified**.

## Change

- `PosterLogic.kt`: `cardImages(live, logo, tmdbPoster)` returns the pictures to try in order: the playlist picture, then the
  TMDB poster (movies and series); the logo only (live). Blank and repeated addresses are left out. `cardImage` returns the first.
- `DemoMode.kt` (`ArtImage`): optional `onError`.
- `Components.kt` (`PosterCard`), `HomeParts.kt` (`PosterTile`, `RowPosterCard`): try the pictures in order; when one fails
  to load, the next is taken. Movies and series draw the placeholder under the picture, so a failed picture shows the title.
- `PosterLogicTest.kt`: tests for the order, blank and repeated addresses, live channels.

## Not changed

Landscape cards (`LandscapeCard`: TMDB scene image first, it is a wide picture the playlist does not provide), the big
picture at the top, the detail page, TMDB matching and its cache, live channel logos.

## Risks

- Playlist pictures are often lower quality than TMDB posters; cards look as the provider made them.
- A failed playlist picture is asked again when the card comes back into view (Coil does not remember failures).

## Acceptance criteria

1. Movie and series cards on the home page, in rows and in grids show the playlist picture when it loads.
2. When the playlist has no picture or it does not load, the TMDB poster shows (with a TMDB key).
3. When neither loads, the card shows the title on a coloured surface, never an empty card.
4. Live channel cards look as before.

## Test results

`./gradlew testDebugUnitTest assembleDebug` on 29 Nov 2026: build successful, 816 unit tests green. `behaviour-check.sh`: 39 markers, 0 missing. `english-check.sh`: no German word. Not tested on a device.

## Status

Implemented, waiting for the device test.
