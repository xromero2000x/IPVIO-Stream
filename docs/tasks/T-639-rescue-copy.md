# T-639 – Playlists survive a late or lost secure key

## Goal
PX-02, PX-03 and PX-04 of `docs/audit/playlist-loss-2026-12-26.md` (finding 7 of T-633). Approved by the repository owner on 26 Dec 2026,
including the copy that is not encrypted.

## Changes
- `PlaylistStore.kt`, `PlaylistListLogic.kt`: rescue copy `ipvio_lists.rescue` (JSON: `active`, `mark`, `lists`) in the app's private files,
  written after every change of the list. `mark` is the SHA-256 of the encrypted text stored with it.
  - Encrypted list unreadable, mark fits: the playlists are taken from the copy at once. After up to a minute of tries the list is stored anew.
  - Mark does not fit (the last write of the copy failed): its playlists are shown, the unreadable list is kept and waited for as before.
  - Preferences and second copy both gone: the list comes from the rescue copy.
- `Secrets.kt`: `holdKey`. While the saved list could not be read, no new key is created, so a key that is only late is not replaced. With a
  fitting rescue copy this ends after the minute; without one after three starts in vain (key `lists_key_misses`), because sign-ins need a key.
- `AddPlaylistScreen.kt`, `ImportFlowLogic.kt`, `HelpLinkLogic.kt`, `DictT639.kt`: message above the ways to add a playlist while the saved ones
  cannot be read, in all 16 languages (not checked by native speakers).

## Not changed
Existing preference names and keys, `ipvio_lists.copy`, backup format, encryption of all other logins.

## Risks
- The logins in the playlist addresses are readable for anyone with root access, or with `adb` in a debug build. The stored provider lists
  usually hold the same logins already. The file is in no backup and no report.
- If the key is really lost, Trakt, Google Drive, MDBList and VPN have to be set up again.
- A box that needs longer than a minute for its key gets a new one; the playlists stay, the other logins are lost then.
- Without a rescue copy (first start of this version with a key that is lost already) the list cannot be brought back.
- While the key is held back, a new playlist is stored as plain text until the key is there.

## Acceptance criteria
The steps of B-961 pass.

## Documentation
CHANGELOG, BEHAVIOUR-REGISTER B-961, TESTING T515, SECURITY, WEBSITE.

## Test results
Cloud container, JDK 25, 26 Dec 2026: `testDebugUnitTest assembleDebug` successful, 4,770 tests, 0 failed, 3 skipped, debug APK built. behaviour-check, ui-check,
focus-check and untranslated-check clean; protected-check names only the permission removed on purpose in T-637. The recovery runs in
`PlaylistStoreWorkTest` with the real `PlaylistStore`. **Not device tested**; release build and lint not run.

## Status
Implemented, waiting for the device test.
