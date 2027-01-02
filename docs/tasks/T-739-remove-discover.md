# T-739: the app without Discover

**Status:** analysed, **not approved**, no code. Asked for by the owner on 2 January 2027: Discover is not wanted in this app.

## What it is

Discover suggests titles of the playlist by genre, mood and time. It needs a TMDB key. Without a stored choice it counts as "on" as soon as a key works (`DiscoverSettingsLogic.effectiveOn`), so it came into the menu of every installation with the owner's key in the APK; a new installation is also asked about it after the first playlist (`DiscoverIntroLogic.askInSetup`).

## Places it is connected to

| Place | File |
|---|---|
| Menu entry, also in the menu settings of the studio | `Sidebar.kt`, `MenuLogic.kt`, `StudioPages.kt` |
| The screen, and freeing its data when it is left | `MainActivity.kt`, `DiscoverScreen.kt`, `DiscoverFlow.kt` |
| Question after the first playlist | `MainActivity.kt`, `DiscoverIntro.kt` |
| Tile and page in Settings, search in Settings | `SettingsHub.kt`, `DiscoverSettingsPage.kt` |
| Recommendations on the home screen of the TV (off by default, see `General.recommendRow`) | `PreviewRow.kt`, `SettingsHub.kt` |
| Stored data, backup, profiles | `ipvio_discover` in `Backup.kt`, `BackupCheckLogic.kt`, `Profiles.kt`, `SettingsReset.kt` |

`DiscoverLogic` must stay in every case: the genres of the categories use it (`CollectionRules.kt`, `SmartCatLogic.kt`). "New episodes", "Because you watched" and the TMDB descriptions do not depend on Discover.

## Ways

| Way | Content | For | Against |
|---|---|---|---|
| A, recommended | One fixed switch in the code, off: no menu entry, no question, no settings, no recommendations on the home screen of the TV, no list built. Cards already on that screen are taken away at the next start. Nobody can switch it on in the app | small change, easy to take back, stored data and backups stay valid, updates of the official project still fit | the unused code stays in the APK (small, not measured) |
| B | Delete the files, tests and texts as well | nothing left over | about 3,000 lines and 13 test files, later merges of the official project collide there every time; no gain in speed over A |

In both ways the key and the backup entry `ipvio_discover` and the menu number 13 stay, so old backups and stored menu orders keep working.
Register entries to change or remove with the code: B-360 to B-364, B-429, B-430, B-500 to B-503.
