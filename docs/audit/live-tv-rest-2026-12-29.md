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

## Second round for LT-07: old Xiaomi boxes, old Fire TV sticks, Android TVs

Devices, from public sources; the display modes they offer are **unverified** here.

| Device | Android | What the app does today |
|---|---|---|
| Fire TV Stick 2nd gen (2016 to 2019) | 5.1 | the app can not be installed (`minSdk` 24) |
| Fire TV Stick 4K 1st gen | 7.1 | "Only seamless" has no effect below Android 11; "Always" changes the display mode |
| Fire TV Stick 3rd gen, Lite | 9 | same |
| Mi Box S 1st gen | 8.1, 9, or 12 after the last update | 8.1 and 9: same. 12: "Always" also needs the system setting |
| Android TVs | 8 to 12 and newer | as above by version; some may offer one mode only |

More findings:

| ID | Severity | Finding | Proof |
|---|---|---|---|
| FL-05 | medium | Below Android 11 the default "Only seamless" does nothing at all, so nearly all old devices judder on every French channel unless someone finds the setting | code |
| FL-06 | medium | "Always" switches back at every close of the player: ten channels opened from the list give 20 black pictures | simulation, `restore` in `PlayerScreen.kt` |
| FL-07 | low | Live MPEG-TS declares no rate, so the switch comes after the picture has appeared: picture, black, picture | class files, `FrameRateProbe` |
| FL-08 | low, possible | A display switch can interrupt sound passed on to a receiver. An output error in the first 30 s would make T-655 decode that format in the app until it closes | code; whether a switch causes it is **unverified** |
| FL-09 | info | When a box offers 60 Hz only, no app can help; its own display setting can sometimes be put on 50 Hz | forum reports |

Simulation (rules of the app in a small script, 60 Hz output, TV offers 24 to 60 Hz), black pictures and channels that judder:

| Evening | Today's default | "Always" today | Proposal | Box set to 50 Hz by hand |
|---|---|---|---|---|
| 20 channels by zapping | 0, all judder | 8, none | 2, none | 0, none |
| 10 channels from the list | 0, all judder | 20, none | 2, none | 0, none |
| One match | 0, judders | 2, none | 2, none | 0, none |

Compared: (1) only correct "Always": still off for almost everybody. (2) Set the box to 50 Hz by hand: best picture for Live TV, but by hand on each device,
and films with 24 pictures and 60 Hz content judder. (3) Switch without asking: a TV that stays black leaves the viewer helpless.
(4) Compute pictures in between: far too heavy. (5) 50 Hz for Live TV, asked once, with a way back: recommended.

Plan T-671 (needs approval):

1. New choice "Live TV at 50 Hz" in "Match frame rate". New stored key, existing keys and values stay.
2. Asked once per device at the first channel with 25 or 50 pictures, only when the display offers 50 Hz in the same size: try it. After the switch: keep it?
   Without an answer in 15 s the old mode returns. No is final; the choice stays in the settings.
3. One switch per evening: 50 Hz stays between channels and in the Live TV list, also when a channel's rate is unknown. Back to the system mode for films and series,
   on leaving Live TV and in the background.
4. After the first evening the switch comes while the channel loads, not after its picture.
5. The display mode of the window is used from Android 7 on, also on 12 and newer, where Android's documentation names it for heavy switches on TVs.
   That it works when the system setting forbids switching is **unverified**.
6. Two seconds after the request the app reads the real mode. Not reached twice: it stops asking and says so in the report.
7. For 5 s after a switch, a sound output error does not count for T-655 and slow pictures do not count for T-666.
8. Report: rates offered, before, asked, reached. "Always" gets points 5 to 8 and 50 before 25 Hz.
9. When 50 Hz is not offered: no question; the help text names the display setting of the box.

Risk: medium, player area. Tests: the rules as pure logic on the JVM (all rows above), the player screen in the laboratory. Only a device shows the black
picture, its length and the modes offered.

State: done as T-671 the same day, but automatic instead of asked (order of the repository owner); the rules are in `docs/tasks/T-671-live-tv-50-hz.md`.
