# Audit: is the decoder of the app fast enough on the Hitachi 65HAK5751? (30 Dec 2026)

Read at `aaaa5c4b`. No app code changed. Question of the repository owner: the smoothness on the Hitachi was an estimate; H.264 with 10 bit in Full HD is the tightest case.

## Short answer

- **Nobody can prove it without the TV.** Its chip is not confirmed by any source. What could be measured is the work each film needs, and from which computing power on it plays smoothly.
- With the code of today H.264 10 bit in Full HD is **too tight**: at the lower half of the likely power of such a TV the app drops to about every second or third picture.
- Two changes lower the power that is needed by about a fifth to a quarter in 32 bit: more decoded pictures ahead, and more fast code. The second one exists as a prototype and gives the same pictures, bit for bit.
- Films in normal H.264, HEVC and HEVC 10 bit are not affected as long as the decoder of the TV plays them. The app decodes only what the TV cannot.

## What was measured and what was not

| | Kind |
|---|---|
| Instructions per picture, real film (Tears of Steel, three scenes, 432 pictures, 24 a second), shipped decoder, 32 and 64 bit | measured (emulator with a counter) |
| Same pictures before and after the prototype | measured: 430 of 430 pictures the same in three films, 32 and 64 bit |
| Smooth or not at a given power | simulated: four threads, four cores, 0.7 core for system, sound and app, 9 ms drawing per picture, late rules of the player, `Relief` of the app |
| Instructions per clock of a Cortex-A53 | not known. A model of the core gives 0.45 (every step waits) to 1.7 (nothing waits), both without memory. Memory costs extra: about 0.4 million accesses per picture go past a 512 KB cache (model without read-ahead) |
| Power of the Hitachi | not known. Four cores at 1.1 to 1.5 GHz and 0.5 to 0.8 instructions per clock give **2.2 to 4.8** thousand million instructions a second. Both ranges are assumptions |

## The work per film

Thousand million instructions per second of film, 32 bit, today's code. "Needed" = smallest power of all four cores together without a second that loses two or more pictures.

| Film in Full HD | average | worst second | needed today |
|---|---|---|---|
| H.264 10 bit, 720p, 2.8 Mbit/s | 0.87 | 1.08 | 2.0 |
| H.264 8 bit, 7.7 Mbit/s | 1.51 | 1.94 | 2.8 |
| H.264 10 bit, 2.8 Mbit/s | 1.63 | 2.07 | 3.4 |
| H.264 10 bit, 4.8 Mbit/s | 1.90 | 2.38 | 3.9 |
| H.264 10 bit, 8.7 Mbit/s | 2.29 | 2.78 | 3.8 |
| HEVC 8 bit, 4 Mbit/s | 2.58 | 3.20 | not simulated |
| HEVC 10 bit, 3.8 Mbit/s | 4.02 | 4.95 | not simulated |

"Needed" is far above the average because a single heavy picture costs two to three times the average and only four pictures are ready ahead.

## Findings

| ID | Where | Severity | Finding |
|---|---|---|---|
| FL-01 | `AppPictureRenderer.kt`, `room(4)` | high | Only four decoded pictures wait ahead, 160 ms. Every heavy spot makes the picture late although the average would do. With eight, the 4.8 Mbit/s film needs 3.3 instead of 3.9; twelve give hardly more (3.2). Cost: about 25 MB for four more pictures with 10 bit |
| FL-02 | library, 10 bit | high | Parts of the H.264 decoder still run without fast code: edges of the colours, both transforms and small colour blocks in 32 bit; in 64 bit also the edges and the motion of the picture itself, so **64 bit is slower than 32 bit** (2.37 against 1.90) |
| FL-03 | `AppPictureLogic.Relief` | medium | The app reacts only after at least two bad windows, 4 to 9 seconds of stutter, and starts from zero with every title, episode and reconnect |
| FL-04 | step `HALF` | medium | It drops every picture that no other needs. In files made with strong settings that is two of three: 37 % remain, gaps of 125 ms. A step that drops only as many as needed is missing |
| FL-05 | `AppPictureDecoder` (constructor) | medium, by reading the code | The decoder threads start on the playback thread and inherit its high (audio) priority. When all cores are busy they compete with sound and come before the remote and the menus. Not measured |
| FL-06 | `DecoderVideoRenderer` (Media3) | low | A late picture is dropped after it was decoded: the work is already spent. More than 500 ms late means a jump to the next key picture, up to ten seconds in some files. The simulation leaves this jump out, so a weak device looks slightly better in it than it is |
| FL-07 | library, HEVC 32 bit | low for the Hitachi | Real films need much more than the synthetic ones used before (10 bit: 4.0 instead of 2.35). On a TV **without** any HEVC decoder, Full HD HEVC with 10 bit will not be smooth in 32 bit. The Hitachi is sold as a 4K HDR TV and should decode HEVC itself |
| FL-08 | earlier audit `h264-4k-and-10bit-2026-12-30.md` | correction | "2.5 to 3 usable" was derived from synthetic films and 0.8 instructions per clock. Both were too friendly |

## What the changes give

Share of all pictures shown on time over 36 seconds; columns = power of the four cores together. 32 bit.

| H.264 10 bit, 4.8 Mbit/s | 2.4 | 2.8 | 3.2 | 3.6 | 4.2 |
|---|---|---|---|---|---|
| today | 46 % | 46 % | 93 % | 99 % | 100 % |
| 8 pictures ahead | 46 % | 46 % | 99 % | 100 % | 100 % |
| fast code | 46 % | 95 % | 100 % | 100 % | 100 % |
| both | 46 % | 100 % | 100 % | 100 % | 100 % |

| H.264 10 bit, 8.7 Mbit/s | 2.4 | 2.8 | 3.2 | 3.6 | 4.2 |
|---|---|---|---|---|---|
| today | 35 % | 38 % | 91 % | 96 % | 100 % |
| both | 37 % | 90 % | 100 % | 100 % | 100 % |

Needed power, 4.8 Mbit/s: 3.9 today, 2.9 with both (32 bit); 3.7 today, 2.3 with both (64 bit). Work per second of film with the prototype: 1.90 to 1.67 (32 bit), 2.37 to 1.31 (64 bit).

Below about 2.8 in 32 bit nothing shows every picture. There only an evenly thinned picture (FL-04), another version of the film, or a file in HEVC helps.

## Proposals (approved and done on 30 Dec 2026: `docs/tasks/T-698-smooth-on-weak-tv.md`)

| Task | Change | Gain | Risk |
|---|---|---|---|
| T-698 | Eight pictures ahead where memory allows, four otherwise | FL-01 | small; 25 MB more while such a film plays |
| T-699 | Take over the prototype (now in `native/picture-decoder/fast32/`), 32 and 64 bit, with comparison tests as for `fast32/` | FL-02 | small; same pictures proven, new library build |
| T-700 | Remember the step of a format until the app closes; a step between `PLAIN` and `HALF` that drops only as many pictures as needed | FL-03, FL-04 | small; memory only, nothing stored |
| T-701 | Decoder threads one level below sound and remote | FL-05 | small; to be watched on the device |
| T-702 | Speed test in Diagnostics: decodes a few seconds of a built-in clip and shows pictures per second and the decoders of the TV (takes up T-691) | the only proof for the Hitachi, ten seconds, without a film | new row in Diagnostics, about 1 MB in the app |

Not recommended now: fast code for HEVC 10 bit in 32 bit (large work, FL-07, the Hitachi does not need it).
Recommendation: T-698 to T-702 together.

## Sources for the TV and comparable chips

- Android TV 9, no chip named: https://www.kitele.com/en/tv-hitachi-65hak5751
- MT5893 (possible, **not proven** for this TV): four cores, 1.5 GHz: https://browser.geekbench.com/v5/cpu/20000356 ; slightly weaker or equal to four Cortex-A53: https://www.cpubenchmark.net/compare/4976vs4815/ARM-Cortex-A53-4-1908-MHz-vs-MT5893
- Four Cortex-A53 with this format in Full HD: users report full load and lost pictures (anecdotes): https://discourse.osmc.tv/t/hi-10bit-anime-using-vero4k/78486 , https://discourse.coreelec.org/t/is-hi10p-playback-ok-with-ce-on-ng-boxes/10210

## How to repeat

`packets.py` makes the packet file; a QEMU 8.2 plugin counts the instructions between two packets; `docs/testing/smoothness-sim.py.txt` holds the simulation.
