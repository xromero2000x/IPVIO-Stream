# Audit: protection of the playlists, 2026-12-29

Read at `3fd520ec`. Findings and a proposal. T-683 and T-684 were ordered and coded the same day (task files); T-685 and T-686 wait for approval. Follows `playlist-loss-2026-12-26.md` (PX) and
`general-2026-12-26.md` (GA). Assumed devices: old Xiaomi boxes, old Fire TV sticks, Android TV sets; M3U Plus and Xtream logins.

Decision of the repository owner: the test signing key stays. PX-01 (permanent key) is closed and is not proposed again. Every
later APK must be signed with this same key; without it, an update means uninstalling, which deletes the playlists.

## What is protected already

| Event | Result today |
|---|---|
| Update with an APK of the same key | Everything stays |
| Power cut while the list of playlists is written | Second copy (T-633) and rescue copy (T-639) |
| Secure key of the device late or lost | Rescue copy (T-639) |
| Provider down, login refused, empty list, download cut off with a known size | The stored titles stay |
| Most categories missing (get.php without a size, or its movies and series) | Refused, or loaded through the API |

All copies are inside the app's own storage. They do not help after uninstalling, "Clear data" or a new box.

## What can still go wrong

| ID | Place | Severity | What happens |
|---|---|---|---|
| PP-01 (PX-06) | `loadInner`, `refreshCacheOnly`, `loadExtra` | high | Only a list with no entry at all is refused. A valid but much shorter list (one entry "subscription ended", an overloaded server) replaces the cache, the stored whole list and the database. The playlist entry stays; the titles return with the next good refresh. The refresh at every start (T-636) makes this more likely |
| PP-02 (new) | `reloadFromScratchNow` | high | "Reload playlist completely" deletes the stored files first and downloads afterwards. If the provider does not answer, nothing is left to show until it does |
| PP-03 (PX-07, GA-03) | `removeAsync`, `remove` | medium | Deleting takes the address, login and backup servers at once: no way back, no PIN even when one is set |
| PP-04 (PX-08) | `writeLists`, `finishSave` | medium | Storage full: the result of `commit()` only goes to the report. The app says nothing, and a playlist just added may be gone after closing. Small old devices are the likely place |
| PP-05 (PX-09) | `Backup.file`, `BackupUi.kt` | high for a new box | "Create backup" writes a file without playlists, which is deleted with the app. Only the phone page ("Include playlists with logins") or "Save backup with playlists" (needs a file picker, which many TV boxes lack) contain them. Nobody is told in time |
| PP-06 (UP-07) | `PhoneImport` `/backup` | medium | That phone file holds the login as plain text |
| PP-07 (new) | `Backup.MAX_BYTES`, `/restore` | low | A backup above 4 MB is created without a word and refused when restored |
| PP-08 (PX-10) | `importLists` | low | A playlist added as a file is in no backup. Addresses are not affected |
| PP-09 (PX-11) | `writeLists` | low | While an older list is unreadable, the second copy is replaced. The unreadable text itself is kept |

## Proposal

### T-683 Keep the good list (PP-01, PP-02)

- One check for every way of loading, in `buildOnce`: after the parse and **before** `CatalogWriter.finish`, because that call
  already replaces the database. A check in `loadInner` would come too late. Only for a list that was just downloaded, not for
  one read from the device again.
- Compared per kind (live, movies, series) with the counts of the last good load. Refused when a kind lost at least 50 entries and
  more than half. The limits are a proposal, not measured.
- Compared only under the same conditions: languages, content types and category choice. Without this, hiding a language would look
  like a loss. This needs a small stored mark beside the counts; without a mark nothing is refused.
- Refused = the way of a failed download: titles, database and favourites stay, and a message says that the provider sent an incomplete
  list. A streamed load must not then run a second time through the file path.
- A real reduction must get through: accepted when about the same short list came three times over at least 24 hours. "Reload
  playlist completely" accepts it at once.
- "Reload playlist completely" keeps the stored whole list until the new one is in place, and shows it again when the download fails.
  The new list is written beside the old one, so this needs room for both; without it the storage message appears and the old list stays.
- Weak and strong devices: the counts exist after the parse anyway, so there is no second pass and no second list in memory.

Not chosen: storing the short list and only telling the user (original project, T-730), because the titles are gone then; keeping
several old versions, because one list can take a large part of a small device's storage.

### T-684 Storage full (PP-04)

- Look at the result of the write. On failure free only what the app can load again (pictures, unfinished downloads), write again.
- Still no room: a message on screen, the playlist stays marked as "being added", and the app tries again at the next start.

### T-685 Deleting with a way back (PP-03)

- A deleted playlist stays for 30 days in an encrypted "Recently deleted" list (name, address, backup servers, end date). Restoring
  adds it and downloads its titles again; the large files go at once, so it costs almost no storage.
- Asks for the PIN when one is set. "Delete for good" is offered. The provider login therefore stays on the device for up to 30 days,
  which the screen must say. Reset and backup guard lists have to know the new key.

### T-686 Backup for a new box (PP-05, PP-06, PP-07)

- The phone page makes the backup with playlists protected by a password. The encryption exists (`SyncLogic.seal`, format 2).
  Restoring asks for the password; files of today can still be restored.
- One hint after the first playlist was added, and a line in the settings: "Last backup with playlists: never / date".
- A backup too large to be restored is reported when it is made.

Not chosen:

- An automatic copy in the public Download folder: new storage permission up to Android 9, and from Android 11 a reinstalled app
  cannot simply read its old file; many boxes have no file picker. Unprotected, any app with storage access could read the login.
- Android's own backup (`allowBackup`): needs a Google account, does not cover Fire TV, and sends the login to Google.
- An own server: running costs, and the logins of all users in one place.

## Order, risk

| Step | Protects from | Risk |
|---|---|---|
| 1. T-683 | Titles disappearing by themselves | Medium: playlist core, one additive stored mark. Wrong limits could hold back a real change for a day |
| 2. T-684 | Playlist lost on a full device | Low |
| 3. T-685 | Deleted by mistake | Low to medium: new stored key with a login, visible |
| 4. T-686 | New box, uninstalling, "Clear data" | Medium: phone pages, visible |

All four need approval (CLAUDE.md section 6). T-683 and T-684 work without the user doing anything.

What no solution can cover: the box breaks or is reset and no backup with playlists was made before.
