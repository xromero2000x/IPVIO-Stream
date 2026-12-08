# T-152 – Playlists lost after a box restart

Status: implemented 2026-12-08, released in 1.5.7 (versionCode 23). Not compiled, not device tested.

## Goal

Playlists must survive a restart of the box. A list that cannot be read must never be overwritten, and it must come back by itself.

## Cause

- Right after a box starts, the Android keystore is sometimes not ready. `Secrets.decrypt` of `lists_enc` then returns null.
- `PlaylistStore.ensureOnce` read an empty list, set `unreadable` and never tried again.
- When the user added the playlist again, `persist()` wrote a new `lists_enc` with only that playlist. The old copy was kept in `lists_enc_unreadable` only the first time; later copies were lost and nothing ever read the kept copy back.
- One damaged entry in the JSON array threw and lost every entry after it.
- `persist()` used `apply()`, so a power cut right after adding or removing could lose the change.

## Changes

| File | Change |
|---|---|
| `PlaylistListLogic.kt` (new) | pure rules: parse with damaged entries skipped, encode, merge (old order first, each address once), stash of unreadable copies, recovery over all copies, retry plan (2, 4, 8, 15, 30 s) |
| `PlaylistStore.kt` | `ensureOnce` uses the logic and tries the kept copies at once when the keystore works; `persist(now)` keeps every unreadable copy in the new key `lists_enc_stash` and can commit at once; new `recoverLists`, `recovered`, `resumeTick`, `onAppResume`; add, remove, import and clear commit at once |
| `MainActivity.kt` | retries for about one minute after the start and at every `onResume`; after a recovery the add screen that the empty list opened closes and the active playlist loads |
| `PlaylistListLogicTest.kt` (new) | 8 tests |

Stored data: one new key `lists_enc_stash` in SharedPreferences `ipvio` (JSON array of encrypted tokens). No key is renamed. `lists_enc_unreadable` (#112) is still read; it is removed only once its content was read and merged into the list. The format of `lists_enc` / `lists` is unchanged.

A clean-up function (`cleanupStale`, removes leftovers of aborted downloads) stays in `ensureOnce` unchanged; do not drop it when this code is changed again.

## Acceptance criteria

1. After a restart with an unready keystore, the playlists come back within about a minute without any action, or at the next return to the app.
2. Adding a playlist while the list is unreadable keeps the old list; both are there once it can be read.
3. A damaged entry does not hide the others.
4. Adding and removing a playlist survives a power cut right after.

## Risks

- Storage change (new key, additive only). Reviewed against CLAUDE.md section 5: no rename, no removal of user data.
- A playlist removed while an older unreadable copy is kept comes back when that copy becomes readable (documented limit).
- `commit()` on the main thread for add/remove/clear: small file, short block.
- On a device whose key is really lost, the unreadable copies stay in the stash and are tried at every return to the app (cheap).

## Test results

- `PlaylistListLogicTest` (8 tests) ran in a separate JVM Gradle project: passed. The Android build did not run here (no Android SDK).
- `behaviour-check.sh`: 320 markers, 0 missing. `protected-check.sh HEAD`: no change in protected identifiers.

## Device test steps

See B-145 in `docs/BEHAVIOUR-REGISTER.md`.
