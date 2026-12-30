# H.264 in 4K, H.264 with 10 bit, XviD, DivX 3 and WMV: a solution the player finds by itself (30 Dec 2026)

Ordered by the repository owner: think of the worst case for each format, find a solution without a question to the viewer, propose it. **No app code changed, nothing approved.** Read at `bc888aaa`, with T-689 and T-690.
Follows `player-xiaomi-tv-2026-12-30.md`.

Measured again for ARM the same day: `h264-4k-and-10bit-2026-12-30.md` replaces the estimates for H.264 here.

## Cause

The app decodes sound itself when the device cannot (FFmpeg), but never the picture: the bundled library holds sound decoders only, and the picture class in it is an empty shell (read in the library). Without a decoder of the device there is only another version or the message.

## Measured

Time of one core on the computer here (Xeon 2.1 GHz), noisy moving test pictures, FFmpeg. A core of a cheap TV is assumed to be about 8 times slower (Geekbench 5: 124 for an Amlogic box with 1.9 GHz, the computer here not measured). **An estimate, not a measurement on a TV.** Decoding only, without putting the picture on the screen.

| Picture | Here | Estimate for a TV with 4 small cores | Decode in the app? |
|---|---|---|---|
| XviD 640x352 (with Qpel) | 0.9 % (1.7 %) | about a tenth of one core | yes, everywhere |
| XviD 1280x720 | 2.8 % | about a quarter of one core | yes |
| DivX 3, WMV 2 640x352 | 0.8 %, 1.1 % | about a tenth of one core | yes, everywhere |
| H.264 10 bit 1280x720 | 9 % | most of one core | probably |
| H.264 10 bit 1920x1080 | 26 to 28 % | 2 of 4 cores or more | on the edge |
| H.264 3840x2160 | 135 % | about 11 cores | **impossible** |

The owner's list: 833 French titles in 4K, 706 of them also in a smaller version (127 without); 1,403 French 4K episodes, 1,235 with a smaller one. 9,212 French AVI episodes and 152 AVI movies, nearly none in another kind of file. No name states 10 bit; no `.wmv` file. Which format is inside is **unknown**.

## Today and the worst case

| ID | Format | Today | Worst case |
|---|---|---|---|
| RP-01 | H.264 4K | Tried although the decoder may state a smaller limit. Too slow is noticed after about 15 s, nothing shown after about 10 s; then a smaller version | No smaller version: stutter and a notice |
| RP-02 | H.264 4K | Every 4K title that gives way counts, whatever its format: after two, **all** 4K movies open in Full HD | Two bad H.264 files switch off HEVC 4K, which the TV plays well |
| RP-03 | H.264 10 bit | Another version, else tried on the 8-bit decoder with a notice | Green or broken picture without an error: the app cannot see that |
| RP-04 | XviD, DivX 4 to 6 | Decoder of the device if there is one, else another version, else held with a message | A decoder that only knows the simple kind: wrong picture without an error. Or none: up to 9 % of the French episodes without a picture |
| RP-05 | DivX 3 | Message on nearly every device | Always the message |
| RP-06 | WMV in AVI or MKV | The reader does not know the names; "no picture" message, WMA sound silent | Always the message |

## Choice of the decoder

| Way | Reads | Adds to the APK (32 and 64 bit, packed) | Verdict |
|---|---|---|---|
| **Own small FFmpeg build**, picture only | XviD, DivX 3, WMV 1 to 3, VC-1, H.264 10 bit, WMA | **about 1.5 MB** (built here for both, 0.74 and 0.79 MB) | **recommended** |
| NextLib 1.11.1-0.19.0 (GPL-3, fits Media3 1.11.1) | XviD, WMV 2, H.264 10 bit; **not** DivX 3, WMV 3 | about 11 MB | good model for the code, too large, two formats missing |
| VLC as a second player | nearly all | 83 MB library for four kinds of processor | too large; second player, second set of errors |
| Send to an external player | depends | 0 | not by itself, not installed at the customers |

## Proposal: one ladder, silent, the same place in the film

1. Decoder of the device, when it really states the format and the size.
2. Decoder inside the app, when the picture is small enough for the device.
3. Another version of the same language.
4. Message, as today. Only here the viewer has to do something.

Per format:

- **T-692, XviD, DivX, DivX 3, WMV up to 720p: always the decoder inside the app**, also when the device names one. It costs nearly nothing, looks the same on every TV, and the wrong picture nobody can detect (RP-04) cannot happen. Larger: device first, app when it fails. The names of WMV are added to the AVI and MKV readers. A file `.wmv` itself stays unreadable (none in the list).
- **T-694, H.264 4K:** the limits of the decoder are asked before the first picture. Stated too large and a smaller version exists: taken at once instead of after 15 s of stutter. No smaller one: tried, as today, then the message. The memory of trouble is kept apart for H.264 and HEVC (RP-02). No decoding in the app.
- **T-695, H.264 10 bit** (needs T-692): another version first (8 bit is light). None: decoder inside the app, never the 8-bit decoder. Full HD: when it is too slow, pictures nothing depends on are left out (measured here: 14 % instead of 27 %), then the message. Devices with 1.5 GB or less: up to 720p only, a Full HD picture of this kind needs much memory.

Order: T-694 (small, no library), T-692, T-695. T-691 (list of decoders in Diagnostics) helps to prove all three.

## Risks

- A new native library: approval needed (CLAUDE.md section 6). FFmpeg is LGPL, which fits GPL-3. The build script and the exact source version belong into the repository.
- Changing between the decoder in the app and that of the device on the same screen surface can fail on some devices; the surface has to be made anew on a change. Must be tested on a TV.
- Damaged files reach C code: the size is limited, but a crash of the whole app cannot be ruled out. Only the few formats named are built in.
- Speed on a real TV is not measured. The checks for slow, frozen and hanging pictures stay in force for the new decoder too.
- With the setting "Switch automatically on problems" off, versions are not changed, as today.
