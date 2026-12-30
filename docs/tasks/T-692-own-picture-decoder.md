# T-692, T-695 (up to 720p) A picture decoder inside the app

**Status:** done in code, not device tested. Ordered by the repository owner on 30 Dec 2026 after `docs/audit/rare-picture-formats-2026-12-30.md`.

**Goal:** XviD, DivX 3, WMV (SD and 720p) and H.264 with 10 bit in 720p show a picture on every TV, without a choice for the viewer. 10 bit in Full HD, H.264 in 4K and the other formats: T-694.

**Solution:** ADR 0013. A native library with FFmpeg 9.0.2 (only these formats) and OpenGL ES; a video renderer before the one of the device; a sound renderer for WMA; the AVI and MKV readers name WMV and WMA. When a tenth of the pictures comes too late, those that no other one needs are left out.

**Affected files:** new `native/picture-decoder/`, `app/src/main/jniLibs/`, AppCodec.kt, AppPictureLogic.kt, AppPictureRenderer.kt, AppSoundRenderer.kt, AviWmaTrack.kt; changed SoftAudio.kt, AviSoundLogic.kt, AviPictureTrack.kt, AviIndexExtractor.kt, MkvPictureLogic.kt, NoPictureLogic.kt, PlayerScreen.kt (one line in the error path).

**Reference device** (owner, 30 Dec 2026): Hitachi 65HAK5751 (`docs/tasks/WORK_STATE.md`); second one TCL 65C715, four Cortex-A55 at 1.1 GHz, 2 GB, Android TV 9. The formats its chip decodes are not published; H.264 with 10 bit is asked for at run time.

**Checks**

| Check | Result |
|---|---|
| Pictures against FFmpeg's own decoder (XviD, Qpel, DivX 3, WMV 2) | All 1,997 equal |
| ARM 32 and 64 bit (qemu) against the computer, 10 films and sounds | Same number; values differ by 1 of 255 at most |
| Colours drawn with OpenGL against FFmpeg's conversion | 39 to 41 dB, three films |
| 1 to 20 broken bytes in every packet | No crash |
| Real player, simulated TV without MPEG-4 decoder | XviD, DivX 3, WMV 1 and 2, WMA, MPEG-4 V2 and V3, 10 bit in 720p play |
| 12 jumps, screen away and back, app decoder and device decoder in turn, damaged and cut films, library switched off | As expected, no thread left |

Cost on the computer: XviD 720p 3 to 4 % of a core, 10 bit in 720p about 16 %. On the reference device this is an estimate: half a core, and one to two of four cores.

**Not checked:** the way to the screen on a real TV (`draw`), real WMV 3 and VC-1 films (no sample; the encoder does not exist in FFmpeg), stutter on a slow device.

**Risks:** Medium, player core. A fault of the graphics driver shows on a device only. The last one to five pictures of a film are not shown. WMA sound can be up to 0.1 s late. x86 devices have no library.

**Tests:** T557, B-1004.

5,042 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean.
