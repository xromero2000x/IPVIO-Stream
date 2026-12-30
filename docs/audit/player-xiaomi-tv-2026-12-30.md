# The player on a Xiaomi TV with 43 inches of 2024 (30 Dec 2026)

Ordered by the repository owner: find the parts of the TV online, adapt the tests to it, then check which movies and series the player can play there. **No app code changed, nothing approved.**
Read at `96fe0d3e` (with T-689 and T-690, which are not in `main` yet).

## The TV

The owner named an OLED model. No Xiaomi TV with 43 inches and OLED was found; the 43 inch models found are QLED. Assumed here: **Xiaomi TV A Pro 43 2025**, sold since the summer of 2024.
Source: search results that quote the pages of Xiaomi; the pages themselves can not be opened from here.

| Part | Stated |
|---|---|
| Screen | QLED, 3840x2160, 60 Hz (a database says 50 and 60 Hz) |
| Processor, graphics | 4 x Cortex-A55, Mali-G52 MC1. Name of the chip: **not found** |
| Memory, storage | 2 GB, 8 GB |
| System | Google TV, version **not found** |
| Picture formats | AV1, H.265, H.264, H.263, VP8, VP9, MPEG-1, MPEG-2, MJPEG. **MPEG-4 (XviD, DivX) is not in the list** |
| HDR | HDR10, HLG. No Dolby Vision |
| Sound formats | Dolby (MS12), DTS, DTS:X, MP3, FLAC, AAC, OGG, ADPCM, Opus |

Sources: mi.com FAQ KA-142690, KA-257138, KA-160071 and the specification page of the model; displayspecifications.com `ccea470f`. Largest size and speed per format: not stated.

## How it was checked

`docs/testing/XiaomiTvLab.kt.txt`: the real main player on a device with 2 GB, a 4K screen and exactly these decoders. 31 files: picture and sound formats, 4K, 10 bit, 60 pictures a second, two languages, subtitles.
The decoders are simulated: it shows what the player finds, chooses and delivers, **not** what the chip shows. Sound decoders inside the app were checked in `formats-2026-12-29.md`.

What the app takes this TV for: medium memory, "weak" for Live TV (Full HD at most by itself), movies up to 4K, live preview on Home off, normal look with animations.

## Result

| Movie or series | Result |
|---|---|
| H.264 with AC-3 5.1, E-AC-3 5.1, AAC 2.0 and 5.1 (MKV, MP4) | plays |
| H.264 with DTS, MP3, FLAC, Vorbis, PCM; DTS in TS | plays |
| H.264 with TrueHD, ALAC, MP2 | picture by the TV, sound by the decoder inside the app |
| HEVC 8 and 10 bit, Full HD; HEVC 4K HDR10 with E-AC-3; H.264 4K | plays; H.264 4K depends on the chip |
| 1080p with 60 pictures; 576i | plays; smoothing of interlaced pictures by the TV |
| AV1, VP9 with Opus; MPEG-2 (MPG) | plays |
| Two languages, SRT and ASS subtitles | all found; French sound taken on a French device |
| H.264 with 10 bit | tried although the TV does not name it: may be broken; the app takes another version or tells it |
| **MPEG-4 (XviD, DivX) in AVI, MKV, MP4** | **no picture if the TV really has no decoder**: another version, else the message with "External player" |
| DivX 3, WMV | no picture, message |
| Dolby Vision profile 8 | plays as HDR10 |
| Dolby Vision profile 5 and 7 | message |

The owner's list by file name: 53,318 movies (570 AVI) and 344,391 episodes (19,260 AVI). French: 152 of 12,435 movies and **9,212 of 103,595 episodes (9 %)** are AVI; only 246 of these episodes exist as another kind of file. 286 French series.
Most AVI files of that time are XviD; how many here is **unknown**.

## Findings

| ID | Severity | Finding |
|---|---|---|
| XT-01 | **high, unverified** | XviD is not in the list of the maker. Up to 9 % of the French episodes could show no picture, nearly always without another version. The Android system may bring a simple software decoder of its own; whether this TV has it, and whether it copes with XviD, only a test shows |
| XT-02 | low | Dolby Vision profile 7 (copies of 4K discs) gets the message, although its base picture is plain HDR10 that this TV can show |
| XT-03 | low | Movies have 24 pictures a second, the screen 60: slow camera moves are slightly uneven on every such TV. Not an error of the app |
| XT-04 | medium | 2 GB and four small cores: the report of 29 Dec (picture stutters at the start) fits this class of TV. T-689 and T-690 are made for it and wait for the merge |
| XT-05 | low | A movie opens in 4K by itself, a channel at most in Full HD. Right for the chip as stated; T-663 takes a smaller version when it is too heavy |

## Proposal (waits for approval)

1. **First a test of two minutes on the TV**: one AVI episode. Picture: XT-01 is closed. Message "no picture (MPEG-4 / DivX)": go on with 3.
2. **T-691 (was T-657)**: Settings > Diagnostics lists what the device can decode, so every TV of a customer answers this question itself. Small, no risk.
3. **T-692, only if the test fails**: a software decoder for XviD inside the app, only for small pictures and only without a decoder of the device. Old episodes are small, so four A55 cores should do (**not measured**). A new, larger dependency: needs its own plan.
4. **T-693**: play the base picture of Dolby Vision profile 7. Small.
