# T-633 – Playlists are always kept

## Goal
Find the ways in which the app can lose its saved playlists, and close them.

## Findings
| # | Weakness | Result |
|---|---|---|
| 1 | The list cannot be read at the start (keystore late). If the keystore works again before the next write (add, rename, choose), the old list was readable at that moment, so it was not kept, and the new list replaced it for good | fixed |
| 2 | The list is stored only in the preference file `ipvio`. Android reads a damaged file as empty | fixed: second copy |
| 3 | A stored text was never read back; if the device cannot decrypt it, the list was gone at the next start | fixed: checked first |
| 4 | Reading a value could create a new key while the keystore reports the alias as missing, in the place of the real one | fixed: only writing creates a key |
| 5 | The daily Drive backup could replace a good backup with one without playlists while the list or the sync password was unreadable | fixed |
| 6 | A failed write (storage full) was not noticed | logged only |
| 7 | The secure key is gone for good (seen on some boxes): every encrypted copy is unreadable | **open, needs a decision** |
| 8 | Uninstall, "Clear data" and an APK with another signature delete everything (`allowBackup="false"`). An APK built in a fork has another signature | not solvable in the app; Drive backup with sync password |
| 9 | A playlist whose first load never showed a title is not in the list; the app only offers the interrupted add again | unchanged, as designed |

## Changes
- `PlaylistStore.kt`, `PlaylistListLogic.kt`: 1, 2, 3, 6. New file `ipvio_lists.copy`, additive; the preference keys are unchanged.
- `Secrets.kt`, `SecretsLogic.kt`: 3, 4.
- `Backup.kt`, `DriveAutoBackup.kt`, `DriveLogic.kt`, `DriveSync.kt`: 5.

## Not changed
Preference names and keys, backup format, cache formats, UI strings.

## Acceptance criteria
The steps of B-953 and B-954 pass.

## Risks
- The second copy holds the same text as the preferences: encrypted, or plain on devices without a working keystore. No new exposure there.
- 3: a device that encrypts but cannot decrypt now stores plain text, with the existing hint in the settings. Before, it lost the list.
- An app downgrade ignores the copy.

## Open
Finding 7. Option: also keep a copy in the app's private files that does not depend on the keystore. It survives a lost key, but anyone with
root access or a debug build could read the logins. The stored provider lists (`pl_*.m3u.gz`) usually hold the same logins in their stream
addresses already. Section 6 of `CLAUDE.md` asks for the maintainer's approval.

## Documentation
CHANGELOG, BEHAVIOUR-REGISTER B-953 and B-954, TESTING T508, WEBSITE, SECURITY.

## Test results
Cloud container, JDK 25, 25 Dec 2026:
- `testDebugUnitTest assembleDebug`: successful, 4,728 tests, 0 failed, 3 skipped, debug APK built.
- behaviour-check, ui-check, focus-check, untranslated-check, protected-check and english-check against `origin/dev`: clean.
- Finding 1 with a real keystore that comes back late is covered only by the logic test. **Not device tested.** Release build and lint not run.

## Status
Implemented, waiting for the device test.
