# Black screen with sound, and silent AVI files (29 Dec 2026)

Ordered by the repository owner: deep analysis and proposal for weak decoders, FM-01 and FM-03 of `formats-2026-12-29.md`. **Update:** T-656 and T-654 were approved and done the same day; the text below is the state before.
Read at `f1e7c636`. No real device, no real title of the provider: how many titles are affected is **unknown**.

## How it was checked

- AVI files built like those of older programs: sound counted in bytes, half a second of sound ahead, pieces that do not respect the sound frames; with and without index, with the
  classic and the "extensible" 5.1 header, MP3, MP2 and AC-3, picture XviD and "DIV3".
- The player engine of the app reads them; every sound piece it hands to the decoder is kept (`docs/testing/AviSoundLab.kt.txt`). The pieces then go one by one through FFmpeg
  (libavcodec 61.3; the app carries 60.3), and the share of clean tone is measured. A prototype of the repair runs through the same test.
- Source of Media3 1.11.1 and of the app.

## Part 1: black screen with sound

| Case | What the engine does | What the app does today |
|---|---|---|
| A. The device has no decoder for the picture | leaves the picture out, plays the sound, no error | nothing |
| B. The reader does not know the picture format (AVI "DIV3", WMV) | no picture track at all | nothing |
| C. AVI taken for an MP3 or AC-3 file | plays the first sound only (0.5 to 7 s in the test) | nothing |
| D. A decoder exists, the file is above its stated limit (4K, 10 bit) | tries it; mostly an error | other source or error text: fine |
| E. The decoder starts and never delivers a picture | keeps loading, no sound | reconnects the same file, then a message |
| F. The decoder is too slow (often a software decoder of the device) | drops late pictures: stills with sound | nothing; only loading pauses count as stutter, not dropped pictures |
| G. The decoder delivers black or broken pictures | nothing | can not be detected |

- A is the case shown in `formats-2026-12-29.md`. Weak devices meet A, D and F most.
- C: Media3 asks its MP3 and AC-3 readers before the AVI reader, and they accept a file when they find sound frames near its start. It happens only when neither the address nor the server names
  the file an AVI. The addresses in the playlist end in ".avi", so it needs a redirect to an address without the ending. Likelihood **unverified**.
- **The existing change of source would often refuse:** `QualityLogic.fallback` never takes a larger picture (made for stutter). An old AVI in SD with an MKV in Full HD as second version: no change.
- Second versions in the owner's newer list, by name (approximate): AVI episodes about 30 % (5,704 of 19,260) have an MKV or MP4 of the same name, AVI movies 2 % (11 of 570). So the message is needed as well.

## Part 2: silent AVI files

Four separate causes. The first two were not known before:

| Cause | Test file | Today | Prototype |
|---|---|---|---|
| 1. Sound cut in the middle of its frames | AC-3 5.1 | 29.8 s of sound, **0.4 s of 30 clean** | 29.9 s clean |
| | MP3 | **739 of 740 pieces refused**, 0.5 s of sound | 29.9 s clean |
| 2. Sound counted in bytes and no index | AC-3, MP3 | all 30 s of sound get times between 0.00 and 0.05 s | 0 to 30 s |
| 3. "Extensible" header (0xFFFE), written for more than two channels | AC-3 5.1 | no sound track | 29.9 s clean |
| 4. MP2 sound (0x50) | MP2 | no sound track | 29.9 s clean |

- Cause 1 was measured with FFmpeg, the decoder inside the app. Many devices decode MP3, and some AC-3, themselves first; whether those cope with cut frames is **unverified**. A receiver that gets AC-3
  unchanged (passthrough) expects whole frames too.
- **Cause 2 is a gap in T-653:** files without an index play since then (before: an error), but when their sound is counted in bytes the sound times are wrong. The test files of T-653 counted in frames and did not show it.
- Jump to 15 s: with the prototype the sound starts at 15.00 or 15.01 s. The picture starts at its key picture before, as today.

## Weak devices: what is possible

Processor time to decode 60 s of film on one core of the test server (only the proportions count, a TV stick is much slower):

| Work | Time |
|---|---|
| AC-3 5.1 | 0.2 s |
| XviD, 720x400 | 0.6 s |
| HEVC 1080p | 13.4 s (measured on 20 s) |

- Repairing the sound copies a few KB per second: no noticeable load.
- **Correction to `formats-2026-12-29.md`, FM-05:** a picture decoder in the app is hopeless for HEVC or 4K on weak devices, but not for old SD formats. It would need an own FFmpeg build, because the
  library in the app has no picture decoder: a new dependency, a larger app, an own way to draw. Worth it only when Diagnostics show many such titles.

## Done differently from the proposal

- The sound frames are cut by own code instead of Media3's readers: those trust a mark of two bytes, which also occurs by chance inside a frame after a jump.
- The app remembers the kind of file per title or series, not per picture format: the format is not known before a file is opened.
- Only versions in the same language are taken without asking.

## Proposal (approved)

**T-656, AVI sound and recognition (first: repairs instead of explaining)**
1. Cut AC-3, MP3 and MP2 sound into whole frames with Media3's own readers; the frames give the time (causes 1 and 2).
2. Read the "extensible" header and the MP2 tag (causes 3 and 4).
3. Ask the AVI reader first: its test is 12 exact bytes (case C).
4. Name "DIV3" and its relatives MP43, so devices with such a decoder can play them and the others get the message below (case B).

**T-654, no picture**
1. As soon as the tracks are known, before the first second is heard: a movie or an episode without a playable picture (A, B), a channel whose picture has no decoder. A radio channel has no picture track and is never touched.
2. Another version of the same title at the same place, by a rule of its own: MKV and MP4 before AVI, larger pictures allowed up to what the device can show.
3. No other version: pause and say "This device cannot show the picture of this title (HEVC)." with the buttons "External player" (exists already; VLC brings its own decoders), "Sound only" and "Back".
   The title is not marked as watched and the saved place stays.
4. The app remembers for this run which picture formats failed, and takes the other version at once the next time.
5. Slow decoder (F): sound runs for 10 s without a jump and less than a third of the pictures were shown: the same help is offered once, nothing is stopped.
6. One line in Diagnostics: format, size, decoder name or "none".

| | Weak device | Powerful device |
|---|---|---|
| Good file | as today | as today |
| Picture without decoder | other version, else message and external player | rare, same way |
| Picture too slow | offer after 10 s | does not trigger |
| AVI sound | repaired, decoded by device or app | repaired, 5.1 goes unchanged to the receiver |

**T-659, later and only with numbers:** a small picture decoder for old SD formats. Not recommended now.

## Risks

- T-656 changes the sound path of every AVI (about 19,800 titles), also of those that work today. Guards: only known sound formats; when no frame is found in the first pieces, back to the way of today, because otherwise the
  title would never start. The prototype has this guard not yet.
- T-654 could stop a title wrongly when a device reports its decoders wrongly: "Sound only" goes on, and nothing is stored beyond the run.
- Case G stays undetected. B-frames of XviD (order of the pictures) were not examined.
- Order: T-656, T-654.
