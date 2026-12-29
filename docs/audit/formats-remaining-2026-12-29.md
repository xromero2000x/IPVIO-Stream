# Picture and sound formats: what is still wrong (29 Dec 2026)

Ordered by the repository owner: which format errors remain after T-654 and T-656, with a solution for each, **for weak devices**. **Update:** T-660, T-661 and T-662 (FR-01, FR-02, FR-03, FR-09) and T-664 (FR-08, FR-10, FR-11) and T-655 (FR-04, FR-12) and T-663 (FR-05, FR-06, FR-07) were approved and done the same day; the text below is the state before. Plan for the rest: `docs/audit/formats-plan-2026-12-29.md`. Read at `e8319196`.
Follows `formats-2026-12-29.md`. No real device and no real title of the provider: how many titles are affected is **unknown**.

## How it was checked

- 24 new files: made with ffmpeg, MKV files made with mkvmerge 82 from AVI files (as people convert them), one AVI of 1.4 GB. Read by the real readers and engine of the app (`docs/testing/FormatLab.kt.txt`).
- Order of pictures: `docs/testing/avi-order.py` applies the rule of Media3 (a picture more than 30 ms late is dropped) to the times it gives.
- Source of the app and of Media3 1.11.1.

## Findings

| ID | Severity | Problem | Proof |
|---|---|---|---|
| FR-01 | **high** | **AVI: jerky picture.** Media3 numbers the pictures in the order of the file. XviD, DivX and H.264 with B pictures store them in another order, so every third or second picture comes too late and is dropped | shown: 25 a second without B pictures, **12.6** with one, **16.7** with two, 16.4 for H.264. The same H.264 in MKV has right times. Some devices may sort the times themselves: **unverified** |
| FR-02 | **high** | **AVI over 1 GB ends too early.** Such files have a second part ("AVIX"), which Media3 never reads. The app then takes the title for watched and goes on to the next episode | 1.4 GB file of 82 s: the last picture is at 64 s, the player reports the end at 82 s |
| FR-03 | **high** | **MKV made from an old AVI: no picture.** mkvmerge keeps the AVI name of the format (`V_MS/VFW/FOURCC`); Media3 knows only DIVX, H263 and WVC1 there. DIVX becomes "video/divx", for which hardly any device names a decoder (**unverified**), although it is the same as MPEG-4 | XVID and DIV3: "video/x-unknown". T-654 now shows a message although many devices could play it |
| FR-04 | **high** | **The sound path fails and nobody helps** (FM-02). A device or TV accepts AC-3 or DTS and then reports an error: the same way is tried three times, then the title ends. The decoder inside the app could play it | read in the code; frequency **unverified** |
| FR-05 | medium | **Decoder too slow:** T-654 only says so. The viewer has to change by hand, also when a smaller version exists; the next episode starts slowly again | read in the code |
| FR-06 | medium | **10-bit pictures on an 8-bit decoder** (H.264 10 bit, HEVC Main 10): the device has "a decoder", so the app tries. The result can be an error, black, or a broken picture without an error | the check accepts formats above the stated abilities; result per device **unverified** |
| FR-07 | medium | **The decoder starts and never shows a picture:** the app takes it for a network problem and reconnects the same file | read in the code |
| FR-08 | medium | **Silent movie without a word:** WMA in AVI or DTS in TS gives no sound track at all, and the silence check only looks at tracks that exist. For a movie with an unknown track the text speaks of a "channel", and plain AAC is called "AAC (LATM)" | WMA in AVI and DTS in TS: picture, 0 sound pieces, no message |
| FR-09 | medium | **DTS in AVI** is still cut by bytes: T-656 repairs AC-3, MP3 and MP2 only | 3.2 s of sound out of 12 s; with whole frames 12.0 s |
| FR-10 | low | **DTS in TS** is switched off in Media3 by default (it shares its number with a signal for advertising) | track missing |
| FR-11 | low | **MPG with MPEG-1** and **FLV with the old H.263 or VP6** do not open: "The stream is faulty or not supported", without the button "External player" | both files: error. The list has about 112 MPG and 40 FLV; share **unknown** |
| FR-12 | low | A TV or receiver that announces AC-3 or DTS and stays silent can not be detected (FM-06) | - |

Fine as they are: AAC, AC-3, E-AC-3, TrueHD, FLAC, ALAC in MKV and MP4, DTS in MKV, PCM; H.264 8 bit; subtitles packed by mkvmerge do not stop a movie. Dolby Vision profile 5 without a decoder gets the message of T-654.

Not repairable in the app on a weak device: HEVC, AV1 or 4K without a hardware decoder, WMV, special XviD options (GMC, Qpel) that a decoder does not know, interlaced channels a decoder does not smooth.

## Solutions

| Task | Solves | Solution | Weak device | Risk |
|---|---|---|---|---|
| **T-660** AVI picture order | FR-01, FR-09 | Look at the kind of each picture (one byte after its mark) and give it its real time; a picture waits for the one behind it, only its time, not its data. Proven on the three XviD files: 0 of 900 times wrong. H.264 in AVI needs a second rule (step 2). DTS joins the cutting of T-656. Guard: without a recognised mark the times stay as today | no decoding, a few bytes per picture; fewer lost pictures for the same work | medium, every AVI |
| **T-661** AVI over 1 GB | FR-02 | After the first part, read the following ones with the same tracks and go on counting. Jumps beyond the first part use the small index of each part. Until then at least: an end before the real one is not "watched" | one small request per part | medium |
| **T-662** MKV from AVI | FR-03 | Give the known names (XVID, DX50, DIVX, FMP4, DIV3, H264 ...) their format, with the table of T-656, in the MKV wrapper of the app. The set-up data of H.264 need care | nothing to compute | low: only files that show no picture today |
| **T-655** sound rescue | FR-04, FR-12 | When the sound path fails: once more at the same place with the decoder inside the app, remembered until the app is closed. In the audio menu one line that names "Always decode in the app" for silence (T-658) | AC-3 5.1: 0.2 s of processor time for 60 s of film on the test server, light | medium; a receiver then gets PCM |
| **T-663** weak picture help | FR-05, FR-06, FR-07 | (a) too slow for 10 s: take a smaller version by itself at the same place when "Switch automatically on problems" is on, else the notice of today; the app remembers format and size until it is closed. (b) 10 bit that the decoder does not name: another version first; without one play as today, with a notice. (c) enough data but no picture for 10 s: another version, else the message of T-654 | made for them | medium |
| **T-664** clear words | FR-08, FR-10, FR-11 | A movie without a sound track is told once; "title" instead of "channel", "AAC"; another version when the sound can not be played. Button "External player" also when a movie does not open or its format is refused. DTS in TS for movies only, never for channels | nothing to compute | low |

A decoder for MPEG-1, WMV, VP6 inside the app (T-659) stays **not recommended**: large, and rare titles.

**Order:** T-660, T-662, T-661 (AVI and MKV from AVI: real repairs), T-655, T-663, T-664.

## Limits

- No picture was seen on a device. Before the work on T-660 it is worth watching one AVI episode with a moving camera: jerky there and smooth in VLC on the same device means FR-01.
- FR-02 and FR-03 depend on how the provider made the files. The file names do not say it.
