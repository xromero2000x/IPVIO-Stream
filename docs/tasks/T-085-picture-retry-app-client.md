# T-085 Pictures: try again after a failure; use the app's network client

## Goal

Fork owner's report (29 Nov 2026): in the Movies and Series grids, playlist pictures (`tvg-logo`) do not show; after
opening a title and going back, they do.

## Findings

- A picture request that failed was never repeated while the card stayed on screen. Going back rebuilds the cards, which
  starts the request again; the second request then works. This matches the report.
- Coil used its own HTTP client: the system DNS instead of the DNS chosen in the app (`AppDns`), no provider backup
  servers (`HostFailover`), and the user agent "okhttp/…". The playlist itself is loaded with the app's client.
- The cause of the first failure could not be checked (the owner's provider uses plain HTTP, which the assistant's
  environment cannot reach). Likely: the provider's image server refuses or drops requests when many arrive at once,
  or the DNS difference. **Unverified.**

## Change

- `CardPicture.kt` (new): `rememberCardPicture(item, live, forceLookup)` holds the picture state of a card (T-082 to T-084
  logic, moved out of three cards) and tries a failed playlist picture again after 1.5 s and 5 s (`attempt`).
  After the last try it falls back and writes one diagnostics line (at most 10 per app run, no address).
- `PosterLogic.kt`: `retryDelayMs`, `failureNote`.
- `Components.kt` (`PosterCard`), `HomeParts.kt` (`PosterTile`, `RowPosterCard`): use `rememberCardPicture`; the image is
  wrapped in `key(attempt)` so a retry starts a new request.
- `DemoMode.kt` (`ArtImage`): `onError` passes the error.
- `DevicePerf.kt`: Coil uses `Net.base` (shared pool, `AppDns`) without `HostFailover.Interceptor`, plus a browser user agent.
  `HostFailover` marks a server as failed on 401/403/404; with it, one dead picture link on the provider's server could
  switch the streams to a backup server.
- `Net.kt`: `BROWSER_UA`.
- `PosterLogicTest.kt`: two tests.

## Not changed

Picture order, TMDB rules of T-084, prefetch, landscape cards, the detail page.

## Risks

- Up to two extra requests for a picture that is really broken (dead link).
- Pictures do not use the provider's backup servers.
- Pictures now share the app's HTTP connections; a slow image server shares the per-host limit only with requests to the
  same host.

## Acceptance criteria

1. After a playlist load, cards in the Movies and Series grids get their picture without leaving the screen, also when the
   first request fails.
2. A dead picture link ends with the TMDB poster or the title, and one diagnostics line.
3. With an own DNS set in Settings > General, pictures load like the playlist.

## Test results

`./gradlew testDebugUnitTest assembleDebug` on 29 Nov 2026: build successful, 825 unit tests green. `behaviour-check.sh`: 48 markers, 0 missing. `english-check.sh`: no German word. Not tested on a device.

## Status

Implemented, waiting for the device test.
