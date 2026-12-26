# Audit: what can still make a playlist disappear (2026-12-26)

Read at commit `df2739a7`, after T-633 to T-638. **Findings only, no app code was changed.** Based on reading the code; nothing was tested on a
device. **PX-02, PX-03 and PX-04 were fixed later in T-639.** Line numbers without a file name are in `PlaylistStore.kt`. "Entry" = the saved playlist (name and address), "titles" = its channels,
movies and series.

## Findings

| ID | Where | Severity | Finding | Proposal | Needs approval |
|---|---|---|---|---|---|
| PX-01 | `build.gradle.kts` (`signingConfigs`), `build.yml`, `release.yml` (pinned digest) | critical | This fork has no release, no workflow run and no signing key of its own set up in the repository. A debug APK is signed with the key of the machine that built it, and a cloud machine makes a new one each time. Android refuses an APK with another signature, the old app has to be uninstalled, and that deletes the playlists. The release job accepts only the digest of the original project, so it cannot publish for this fork as it is | One permanent key for the fork, kept as a secret and as an offline copy; every APK signed with it. Moving to it costs one last uninstall | Yes (signing, CI) |
| PX-02 | `Secrets.kt`, `writeLists` | high | The secure key of the device is gone for good (seen on some boxes): both copies of the list are encrypted with it, so neither can be read (T-633, finding 7) | A copy that does not depend on that key | Yes (logins, storage) |
| PX-03 | `Secrets.key` with `mayCreate = true`, `writePending`, `writeLists` | high | If a box reports the key as missing while the keystore is still starting, adding a playlist at that moment creates a new key in the place of the real one. The older list is kept, but can then never be read. T-633 closed this for reading only. Whether a box really does this is **unverified** | Do not create a key while a stored encrypted list cannot be read; store the new one the way it is done without a keystore | Yes (secrets) |
| PX-04 | `MainActivity.kt:662-683`, `savedListMissing` | high | While the list cannot be read, the app shows "Add playlist" as if nothing had been saved. It does not say that the list still exists. The user adds the playlist again, which is the trigger of PX-03 | A message: saved playlists cannot be read yet, restart the device before adding them again | Yes (visible) |
| PX-05 | `PlaylistListLogic.savedListMissing`, `Backup.exportSync`, `DriveAutoBackup.kt` | medium | The guard of the daily Drive backup works only while no playlist is in memory. With one playlist added in the meantime, the backup with only that one replaces the good one | Wait as long as any stored copy is unreadable | No |
| PX-06 | `loadInner`, `LoadLogic.missingCategories` | medium | The provider answers with a valid but much shorter list (for example an expired account): it replaces the stored titles. Only an empty list, an error, a cut download or most categories missing are refused. The entry stays; the titles return with the next good refresh. The refresh at every start (T-636) makes it more frequent | Keep the old list when the new one is much smaller, and say so | Yes (IPTV core) |
| PX-07 | `PlaylistEditDialog.kt:173`, `RemoteMore.kt:61`, `PhoneEdit.kt:71` | medium | Deleting needs two presses of OK on the TV or one confirmation on the phone. No PIN is asked, and it cannot be undone: address, titles and backup servers go at once | Keep a deleted playlist for some days, or ask for the PIN when one is set | Yes (visible) |
| PX-08 | `writeLists` (`commit`) | medium | Storage full: the change is not stored, only a line in the report says so. A playlist that was just added is there until the app closes, then it is gone. Playlists saved earlier stay | Show a message and try again | Yes (visible) |
| PX-09 | `Backup.kt` (`file`), `BackupUi.kt` | medium | The normal backup does not contain the playlists (the screen says so), and the file on the device is deleted with the app. Google Drive needs own client IDs in the build; an APK of this fork without them has no Drive backup | Ask for a backup with playlists after the first playlist was added | Yes (visible) |
| PX-10 | `importLists`, `ImportFiles.kt` | low | A playlist added as a file is in no backup, and its file is lost with the app. Playlists added by address are not affected | A hint in the backup | Yes (visible) |
| PX-11 | `writeLists` | low | While an older list is unreadable, a write replaces the second copy with the new list; the older one is then only in the preference file | Put the waiting copies in the second file too | Yes (stored format) |
| PX-12 | `loadInner`, `failPending` | low | A new playlist whose first load never succeeded is not saved. The app offers to add it again | None, as designed | - |

Outside the app: uninstalling, "Clear data" in the Android settings, a factory reset, and installing an older version (Android refuses it, so
the app is uninstalled first). `android:allowBackup` is off, so Android keeps no copy.

## Checked and fine

- No network, server error, error page, empty answer or cut download: entry and stored titles stay.
- App killed or power cut during a write: the entry is written at once, one after the other, with a second copy.
- Damaged preference file: the list comes back from the second copy.
- End date of a playlist (`PlaylistExpiry`): only reminders, nothing is deleted.
- Restoring a backup, transfer from another device: playlists are added, never removed or replaced.
- Leaving demo mode: only the sample titles go. `PlaylistStore.clear()`, which empties the list, has no caller.
- Changed address: the old one goes only after the new one was loaded.
- "Clear cache" and clearing "Playlist cache" in the app: the entry stays, the titles are downloaded again.
- Deleting or switching a profile: playlists are shared by all profiles and stay.

## Recommended order

PX-01 first: it affects every update. Then PX-02 to PX-04 together (one cause), PX-05, PX-06, PX-08, PX-07, PX-09.
Until then: before every new APK, Settings > Backup > File, save the backup with playlists to a USB stick or another place outside the app.
That file holds the logins in plain text.
