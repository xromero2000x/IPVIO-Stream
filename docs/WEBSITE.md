# Website: open changes

The website (https://emrodev.github.io/IPVIO-Stream/) holds the home page, the guides and the solutions for problems and error messages. The QR codes in the app open these pages, so an outdated page sends users the wrong way. It lives on the branch `gh-pages`; how to edit and build it is in the README there.

This file lists what the website still needs. Rule: `CLAUDE.md` section 20.

## When to add a row

Add a row in the same pull request when a change

- adds, removes or renames a function, a setting, a button or a menu path,
- changes how something is used (keys, phone page, setup),
- adds or changes an error message or an error code, or gives a problem a new solution,
- changes what is stored or sent (page `privacy`) or how the app is installed and updated.

A bug fix needs a row only when a page describes the old behaviour or a workaround. Internal changes need none.

## How a row is closed

1. The website shows the released version. Write the pages while the release is prepared, publish them together with the release.
2. Change the text in all ten languages (`_src/*.md`, home page in `_src/home.py` and `_src/lang/`), then run `python3 _src/build.py` there.
3. Never rename page names or error codes (`boomer-mode`, `403`): older app versions link to them.
4. A new error code in `HelpLinkLogic.kt` needs its answer on the website before the release.
5. Delete the row here when the change is online.

`.claude/scripts/pre-release-check.py` reports open rows as a warning.

## Open

| Task | Page | What to change |
|---|---|---|
| T-703 | page about downloads, storage | The window before a download (size, free space, warning, refusal below 1 GB) and the new message "Not enough storage. The loaded part was deleted." |
| T-704 | page about playback problems | After standby the channel or movie opens again by itself |
| T-705 | page about settings, slow devices | "Device performance: Automatic" gives the plain look also on TVs with 2 GB and a slow processor; "Strong device" for the full look |
| T-706 | page about stutter | "Match frame rate: Automatic" also for movies: one short black picture while loading; which rates the TV offers is in Settings > Diagnostics |
| T-692, T-695 | page about playback problems | "No picture" with old AVI files: XviD, DivX and WMV up to 720p now play in the app; `.wmv` files do not |
| T-694 to T-697 | page about playback problems | "No picture", "Format not playable": when the TV cannot decode H.264, HEVC, VP9 or MPEG-2 up to Full HD, the app does it itself; 4K still needs a decoder in the TV; 10 bit in Full HD can be too heavy for an old device |
| T-698 to T-701 | page about stutter | H.264 with 10 bit in Full HD on a weak device: the app shows fewer pictures by itself before it gives up |
| T-702 | page about playback problems | Settings > Diagnostics > "Test speed", and which formats the decoders of the TV take: what the three results mean |
| T-689, T-690 | page about stutter and playback problems | The guide waits until the player closes; a stuttering movie is opened anew once by itself |
| T-687 | page about Movies and Series, search | The bar on the category page finds titles and categories |
| T-683 | page about playlist problems | New message "The provider sent an incomplete list. The previous list stays": what it means, when the new list is accepted, "Reload playlist from scratch" |
| T-684 | page about playlist problems, storage | New message "Storage full: the playlists could not be saved": free up space, then open the app again |
| T-493 | `boomer-mode`, home page | The name on screen is now "Simple Mode". Keep the page name in the address |
| T-493 | `autostart` | What to do when "Open setting" opens nothing: the app shows the way by hand, with the adb command |
| T-483, T-492 | `google-drive`, `backup-transfer`, `app-slow` | Check the paths that start with "Settings > Memory": backup and Google Drive have moved |
| T-492 | `update-fails`, home page | "Updates" and "Downloads" have their own tiles in Settings |
| T-492, T-503 | `posters-ratings`, `find-subtitles` | "API keys": keys are shown as text, a red X deletes one key |
| T-483 | `remote-keys`, `rewind-record` | The red key of a remote does not record; the round "Record" button does |
| T-506 | `remote-keys` | Colour keys can run player actions; they are assigned on the phone page |
| T-502 | `phone-setup`, `phone-page` | Type into input fields on the TV with the phone keyboard |
| T-382, T-506 | `phone-setup`, `find-subtitles` | Phone remote: "Now playing" card, audio and subtitle tracks, quick start, online subtitle search |
| T-507 | `categories-languages` | "Titles: …" sorts the posters, "Categories: …" sorts the names |
| T-527 | `rewind-record` | New setting "Rewind time" (30 minutes to 4 hours, default "By buffer size"); how much storage an hour needs; why it can be shorter; "Storage for the buffer" (USB stick or SD card); a long stay outside the app drops the buffer |
| T-527 | `rewind-record` | Live TV: the rewind bar in the player (Up to the bar, hold Left or Right, OK); tap or drag on a phone |
| T-508 | `channel-not-playing`, `error-messages` | 403 on every channel since 1.5.8 although the playlist loads: update the app (not proven for every provider, issue #478) |
| T-489 | `channel-not-playing`, `buffering` | New buttons "Try again", "Other source", "Back" and "Previous channel" in the final error message |
| T-488 | `titles-missing` | Stalker portals: the search page shows how far the title index is; everything can be searched already |
| T-494 | `add-playlist` | The page "Your playlist is ready" is gone; "Choose content" is in Settings |
| T-497 | `design-menu`, home page | Eight new ready-made designs, five new backgrounds |
| T-490 | home page | Sports Hub: several channels per game, channel search |
| T-276 | `profiles-parental`, `categories-languages`, home page | Kids hub, Anime hub and smart categories: check what is described |
| T-526 | `profiles-parental`, `privacy` | Trakt is connected per profile; an existing connection stays with the main profile. Deleting a profile removes all its data |
| T-530 | `categories-languages`, home page | A movie or series in several languages has one Play button per language; more than four are behind "More languages" |
| T-533 | `categories-languages`, `playback` guides if they list the settings | New switch "Original language first" in Settings > Audio & subtitles |
| T-532 | `buffering` | With "Live TV: other quality on stutter" the player also switches after a 5 s hang or a failed start; up to 3 own fallback channels per channel (channel menu: "Choose fallback channel", then "Use as fallback for …" on the other channel) |
| T-531 | `categories-languages` | More languages are recognized from category names (Urdu, Bengali, Malayalam, Portuguese and others); check any list of languages |
| Redesign | home page, all guides with pictures | New screenshots in the new look |
| T-543 | `channel-not-playing`, `buffering` | A channel that does not start offers "Try again" after about 30 to 50 seconds; the app keeps trying behind it. Stalker portals: each retry asks for a new address |
| T-612 | `rewind-record`, `error-messages` | A broken-off recording shows its reason; a refused recording says which storage is too full; 4 GB limit on FAT32 sticks and cards |
| T-616 | pages that describe the reset buttons | They now cover all settings of the page or all settings pages |
| T-617 | pages that name "Memory" or a languages page | The tile is "Storage"; content languages are under Settings > Playlists > Content languages |
| T-618 | sports notifications | They need "Live results"; a competition must be switched on (except the own league of a favorite team) |
| T-619 | `phone-setup`, `phone-page` | A playlist can be deleted on the "Edit with phone" page |
| T-621 | `google-drive` | "Live sync" and the daily backup are separate switches; after the update switch the daily backup on again if it stopped |
| T-622 | `backup-transfer`, `privacy` | "Continue watching" is backed up and synced without stream addresses; older backup files still contain them |
| T-623 | `rewind-record` | The live buffer is released after 5 minutes in the background; recordings go on |
| T-624 | `google-drive` | A notification shows while a recording is copied; Android 15 limits the time for long copies |
| T-625 | `backup-transfer` | TV guide switches are backed up; the own guide address only in the encrypted Drive backup |
| T-633 | `backup-transfer` | The Drive backup waits while the saved playlists or the sync password cannot be read; the last good backup stays |
| T-632 | home page, `playback` guides about Live TV | New category "New" in Live TV: the channels the provider added in the last 7 days |
| T-631 | `categories-languages` or home page (maintainer picks) | New button on the series page: "Hide episode pictures" / "Show episode pictures", per series and profile |
| T-630 | guide pages about the TV guide / EPG | The TV guide without data now shows one panel with "Set up guide"; a missing EPG address is a warning in Settings > Live TV & guide |
| T-628 | `add-playlist`, `channel-not-playing`, `backup-transfer` | A playlist can have its own identifier (User-Agent): "Advanced" when adding, or "Edit playlist"; for providers that accept only a certain one |
| T-636 | guide pages about playlists | Playlists are refreshed at every start by default |
| T-637 | `update-fails`, `privacy`, home page | The app no longer looks for updates and has no "Updates" page; new versions are installed by hand |
| T-638 | guide pages about playlists | Remakes, VF and VOSTFR of a series have their own cards; series names with commas are whole |
| T-639 | `add-playlist`, `privacy` | New message when saved playlists cannot be read: wait a minute or restart, then they come back. Privacy: the playlist addresses are also stored without encryption in the app's private files |
| T-640 | home page, guide pages with pictures of Home, Movies or Series | The title stands under every poster |
| T-642 | home page, guide pages about Home or trending titles | The big picture shows only the latest additions |
| T-643 | guide pages about Movies, Series, the lists and the menu | New defaults: grid, Movies and Series open their categories, menu with text |
| T-644 | guide pages about Live TV categories | The genre categories are off by default; how to switch them on |
| T-646 | pages about playback errors and stalling | New message "The server cannot jump and loads the title from the start"; what it means and what helps (wait, other source, download) |
| T-647 | pages about playback errors and stalling | What the loading sign says (T-652): "Connecting to the server", "Preparing the video", percentage with "Loading", "The server is taking longer to respond" |
| T-648 | pages about playback errors, "Access denied" and maximum connections | The countdown after a refused connection: what it means (one connection per account), what helps (end the other device); the message after a minute |
| T-654 | pages about playback errors, black screen | "This device cannot show the picture of this title": the device has no decoder; another version, the external player (VLC) or "Play sound only"; "The picture of this title is too heavy for this device" |
| T-660, T-661, T-662 | page about playback problems | Jerky AVI films, AVI films over 1 GB that stopped too early, and MKV films without a picture that were made from an AVI: solved by the update |
| T-664 | page about playback problems | New messages "No readable sound was found in this title" and "This device cannot play the sound of this title": another source, the external player (VLC) or "Play without sound". "External player" also when a movie does not open because of its format |
| T-655 | page about playback problems | No sound with a TV or receiver: the app changes to its own decoder after an error; for silence without an error audio menu > "No sound? Decode in the app", back under "Sound output" in the settings |
| T-663 | page about playback problems | Stuttering or missing picture on a weak device: the app takes a smaller version by itself ("Switch automatically on problems"); without one: other source in the player menu or the external player |
| T-656 | page about missing sound | AVI files with AC-3 5.1, MP3 and MP2 sound play |
| T-653 | pages about playback errors and jumping | "This file does not allow jumping": the file has no index; another source can help; the saved place stays |
| T-649 | page about updating the playlist | A refresh waits while something plays; new titles appear after the player is closed |
| T-651 | page about slow devices ("Device performance") | "Weak device" also ends the live preview on Home; "Automatic" keeps it off up to 2 GB; how to switch it on again |
| T-665 | page about Live TV, page about slow devices | A weak device opens channels in Full HD at most; 4K is in the menu of the channel (hold OK); "Always the highest" opens 4K again |
| T-666 | page about playback problems | Stuttering or missing picture of a channel: the app takes a smaller version by itself; the two messages and what to do |
| T-668 | page about playback problems (code 458) | The new waiting message, what "all connections in use" means, and that the app tries again by itself for about a minute |
| T-671 | page about playback problems, page about the player settings | "Match frame rate": new value "Automatic" (Live TV at 50 Hz, one short black picture when a channel opens, never while watching), what to do when the box offers only 60 Hz, "Only seamless" to switch it off |
| T-673 | `phone-setup`, `phone-page` | The code on the TV has 6 digits |
| T-676 | page about the player settings | Trailers are off after a new install; where to switch them on |
| T-678 | page about playback problems; settings page | Slow line: the app takes a smaller source by itself; the setting "Internet connection"; the message "Data is arriving too slowly" and what to do (cable instead of Wi-Fi, router closer) |
| T-680, T-682 | page about playback problems | several presses are one jump, OK jumps at once; the title pauses when another app or the voice assistant needs the sound |
| T-677 | page about playback problems | Picture freezes, sound goes on: the app opens the stream anew by itself; the new message and what to do |
| T-669 | page about playback problems | New message "This channel is not sending anything at the moment": event channels, the app looks again for about 4 minutes |
| T-708 | none | Nothing to operate |
| T-709, T-711 | none | Nothing to operate |
| T-713, T-714 | none | Nothing to operate |
| T-715 | Home, languages | "Recently added" on Home shows the audio and app languages first; every language is behind "Show all" |
| T-716 | Home | Rows "New releases · Movies" and "New releases · Series": where they come from (category name), move or hide them in "Customize home" |
| T-717 | Live TV | "All channels" for French viewers: national channels by number, then Canal+, then the playlist |
| T-718 | Live TV | "All channels" for French viewers: after Canal+ come beIN, Ligue 1+, DAZN and other sport, then themes; event channels near the end |
| T-719 | Live TV | For French viewers Live TV opens on the numbered channel list; digits on the remote open the channel with that number |
| T-720 | Player, problems with playback | A quality picked by hand stays; new message "The connection is not enough for this quality. The player menu has a smaller quality." |
| T-727 | Player, problems with playback | New messages "Damaged part skipped" and "The provider's file is incomplete: it cannot go on from here."; after an outage the movie goes on by itself |
| T-726 | none | Nothing to operate |
| T-725 | Player, problems with playback | Movies load up to 2 GB ahead; free space on the TV matters (1 GB or more, best 4 GB). The technical info shows "Movie on the storage" and why it is off |
| T-724 | none | Nothing to operate |
| T-722, T-723 | Player, problems with playback | A channel is connected anew behind the picture; new switch "Small reserve for Live TV" in the player settings (3% slower at the start, picture 3 to 5 seconds later) |
| T-721 | Player, problems with playback | Movies and series load ahead on the storage (switch "Load movies and series ahead" in the player settings); new message "This title arrives more slowly than it plays." with "Load ahead", "Watch now", "Other source", "Download" |
| T-667 | none | Nothing to operate |
| T-740 to T-743 | every page with screenshots of Home or the player | Black and red by default, "Top 10 today" as a ranking for movies and series, a picture while a movie loads, the logo at the start. This repository's app only: nothing to publish on the official site |
| T-735 | none known | An episode picked from the list goes on at its place; if a page says that only "Resume" does this, change it |
| T-739 | every page that names Discover or the recommendations on the TV home screen | Both are gone in this repository's app. The website belongs to the official project, which keeps them: nothing to publish there |
| T-734 | none | Nothing to operate: the posters beside the category list no longer end after 40 |
| T-730 | API keys | TMDB is optional and only adds what the provider does not send (cast, similar titles, missing texts and pictures) |

The list was started on 2026-12-23 from the CHANGELOG since 1.5.8. The page texts were searched for these topics, not read line by line. Only the English source was searched.
