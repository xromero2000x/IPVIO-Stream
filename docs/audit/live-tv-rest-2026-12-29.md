# Audit: what is left for Live TV (LT-07, LT-12, LT-13), 29 Dec 2026

Findings only, no code changed. Follows `live-tv-2026-12-29.md`. Nothing here was seen on a device.
How it was checked: reading the code, running `FrameRateModeLogic`, `LiveBundleLogic` and `EpgMatchLogic` on the JVM (the last two with the names and
guide identifiers of the French part of the test playlist), reading the class files of Media3 1.11.1, public documentation and forum reports.

## LT-07 Fluidity: 25 and 50 pictures a second on a 60 Hz output

Effect: slight judder in slow camera movements and news tickers. No error, no extra load, the same on weak and strong devices.

| ID | Severity | Finding | Proof |
|---|---|---|---|
| FL-01 | medium | On Android 12 and newer, "Always" in the app is not enough: the system switches with a short black picture only when the viewer has also allowed it in the system setting "Match content frame rate". The app neither reads that setting (`DisplayManager.getMatchContentFrameRateUserPreference`) nor mentions it | code, Android documentation |
| FL-02 | low | On Android 6 to 11, "Always" takes the lowest multiple: 25 Hz for 25 pictures a second when the TV offers it. A zap from a 25 to a 50 channel then switches again. With 50 Hz for both, one switch is enough for the evening | `pickMode` run on the JVM: 25, 50, 25, 50 gives 2 black pictures, 1 when 25 Hz is not offered |
| FL-03 | low | On Android 6 to 11, a channel whose rate the probe can not find gives the request back: 50 to 60 Hz, and again to 50 at the next channel | code; JVM: 3 black pictures for three channels |
| FL-04 | low | The report says "Frame rate: always, 50 fps via surface" when the app asked, not when the TV switched. Nobody can see whether it worked | code |

Proposal (T-671): 50 Hz before 25 Hz; keep the mode between channels; the report names the rate before and after, the rates the TV offers and the
system setting; the help text of "Match frame rate" names the system setting. The default "Only seamless" stays. Small, player area: needs approval.

## LT-12 TV guide: the identifier of another version

The current count is 15 channels, not 12 (T-670 joins more spellings). In the playlist part checked: 1,185 channels, 555 without an identifier, about 420 of
them event, pay-per-view, 24/7 and Pluto TV channels.

| Channels | Identifier of the other version | Verdict |
|---|---|---|
| C Star Hits France, DAZN 1 | CSTARHITS.fr, DAZN1.fr | already found by the name matching |
| RTS Deux, AB 3 | RTS2.ch, AB3.be | right, 2 channels would gain |
| My Zen Nature (3) | myzen.fr | plausible, unverified |
| Carac 3 (3) | bet.fr | wrong: another channel |
| TVM3 (2) | TVM.fr | doubtful: probably another channel |
| M6 International (2) | M6.fr | doubtful: probably not the same programme as M6 |
| Secret Story (1) | TMC+1.fr | doubtful: probably another channel |

The simulation knows the identifiers but not the display names in the provider's guide file, so the real app may find more by name.
Recommendation: no code. Copying would help 2 to 5 channels and give up to 8 others a wrong programme. A guide channel can already be chosen by hand (T-153).

## LT-13 Interlaced picture and teletext

| ID | Severity | Finding | Proof |
|---|---|---|---|
| IN-01 | medium, device | The app shows a 1080i picture as the video decoder of the device delivers it. A decoder that does not deinterlace shows comb lines on movement; one that drops every second field shows 25 instead of 50 movements a second. Owners report both for some boxes, also a change after a system update | no deinterlacing in the app; forum reports, **unverified** here |
| IN-02 | low | Neither the app nor the report says that a channel is interlaced. Media3 reads the flag from the stream (`SpsData.frameMbsOnlyFlag`) but does not pass it on in the format | class files |
| IN-03 | none | Deinterlacing in software: 1080i at 50 fields a second is far too much for a weak device | not worth a try |
| TX-01 | low | Teletext subtitles are ignored: the reader of Media3 knows the descriptor of DVB subtitles (0x59) but not the one of teletext (0x56). No error, the subtitle menu just does not list them | class files |
| TX-02 | - | A teletext decoder of its own would be a large change in the player core. Whether the provider sends teletext at all is unknown | **unverified** |

Proposal (T-672): one report line per channel, "may be interlaced" and "teletext subtitles present, can not be shown", nothing on screen. Then decide with facts:
if comb lines are real, prefer a version that is not interlaced on that device.

## Order

1. T-671, the only one with an effect for the viewer. 2. T-672, small, answers the open question. 3. LT-12: leave it.
