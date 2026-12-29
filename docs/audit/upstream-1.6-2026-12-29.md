# Comparison with the original project, version 1.6 and later (29 Dec 2026)

Read in the source of `Emrodev/IPVIO-Stream` (`v1.6` and `dev` at `410d08bd`) and in this fork (`main` at `ddd84083`). No app code was taken over. "Confirmed" = the code that was corrected there is still in this fork.
Nothing was tried on a device, neither here nor, by their own words, for most points there.

The common base is `ed6b1cf7` of 25 Dec 2026, 17:27. The notes of 1.6 describe everything since 1.5.8, so most of it is in this fork already: the design, hubs, live rewind, "Delete automatically", backups without the PIN,
sound output, portal search, separate profiles. Missing are about 35 commits up to 1.6 and about 95 after it. A test merge stops in 20 to 40 app files, first the player, the playlist store and the settings.

## Worth taking over

Done since: UP-06 without HTTP 407 (T-677), UP-01 (T-673, without the change of the QR code), UP-02 (T-675), UP-03 (T-674), UP-08 trailers (T-676).

| ID | Original | State here | Why |
|---|---|---|---|
| UP-01 | T-667, T-655: phone pages with a code of 6 digits, requests of other web pages refused, the QR code no longer carries the code | confirmed (GA-07): 4 digits, no check of the origin | a web page opened on a phone or PC at home could send requests to the TV; the code still protects |
| UP-02 | T-664: another ESPN address for the Sports Hub | confirmed: the old address in 8 places | Sports Hub empty where ESPN refuses the old one; not seen on every network |
| UP-03 | T-670: side menu not reachable with the remote on boxes without the Android TV mark | confirmed | cheap boxes; the menu, and with it the settings, cannot be opened |
| UP-04 | three corrections of the playlist store: new address of a playlist shown next to the main one, deleted playlist still visible, content choice ignored for titles added later | confirmed | only with several playlists shown together, or a content choice |
| UP-05 | T-672: the player asks for the audio focus | confirmed: nothing asks | sound of two apps at once, voice assistant not heard |
| UP-06 | T-674: a picture that freezes while the sound goes on is restarted; HTTP 407 counts as a connection limit | partly: movies and episodes take a smaller version or show a notice, Live TV does not notice it at all, nothing is restarted (`frozen-picture-2026-12-29.md`); 407 is missing | weak decoders |
| UP-07 | T-668 there: the backup with playlists is encrypted with a password | here the phone backup with playlists is open text | goes together with PX-09 |
| UP-08 | T-642: trailers off for new installs; T-635: no full-screen tint behind the channel list | trailers on; the tint is off on weak devices already | less load, one connection fewer to other servers |
| UP-09 | T-639, T-641: a channel enters "Recently watched" only when it plays; cursor after Back | confirmed | small |
| UP-10 | T-660, T-657, T-659: 4K TV with Full HD menus, relay addresses, further playlists on the categories page | confirmed | small; UP-10 changes which version opens on a 4K TV |
| UP-11 | work moved off the main thread (four commits of 29 Dec), old remote shortcut runs hours later, "Watch Next" does not start a movie | confirmed for the lines replaced | small |

## Only with a decision

- T-676, the last picture stays while a channel changes: nicer, but one more picture in memory on weak devices; the player here was changed by T-665 to T-671.
- T-686, preload of the next episode: on by default there; it opens a connection ahead of time, against the calm use of connections of T-648 and T-668.
- T-702, wrong time zone of the guide; T-688, Kids profile; T-707, planned recordings; T-706, picture-in-picture: new functions, large, not tested on a device.
- T-690 (live sync), Google Drive: this fork has no Drive access.

## Not needed

Category rows with the newest first (T-663 there) is T-634 here. Connection limits 429, 458 and 509 are T-668 here. The signing key of the original does not fit this fork: its APK cannot be installed over this one.

## How

Point by point, each with its tests; no merge of the whole. The numbers of tasks from T-633 on mean other things in the two projects: always name the project.
