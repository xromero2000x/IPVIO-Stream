# T-698 to T-702 The decoder of the app on a weak TV

**Status:** done in code, not device tested. Ordered by the repository owner on 30 Dec 2026 after `docs/audit/smoothness-hitachi-2026-12-30.md`.

**Goal:** H.264 with 10 bit in Full HD, which no TV decodes, needs less power, gives way gently and quickly on a weak TV, and the owner can see what a TV can do.

| Task | What |
|---|---|
| T-698 | Eight instead of four decoded pictures wait ahead when the system has memory for them (six times the need), else four as before |
| T-699 | More fast code for H.264 with 10 bit: edges of the colours, transforms, small colour blocks; all of it and the older code for 64 bit too |
| T-700 | New step `SOME`: every second picture that no other needs is left out. After a step down the decoder first makes up for its lag. The step of a kind of picture is kept in memory until the app is closed; one step up is tried once after 25 calm seconds of a later title. From `SOME` on the page looks for a smaller version, at the start of a later title at once |
| T-701 | The threads of the decoder run below the sound and the main thread (priority -4 instead of the one of the playback thread, -16) |
| T-702 | Settings > Diagnostics: "Test speed", and the lines "Hardware", "Decoders of the device", "Speed of the app" in the report (takes up T-691) |

**Affected files:** AppPictureLogic.kt, AppPictureRenderer.kt, AppPictureLoad.kt, AppCodec.kt, Mem.kt, PlayerScreen.kt (one condition), new AppSpeedLogic.kt, AppSpeedTest.kt and DictT702.kt, SettingsHub.kt, `native/picture-decoder/`, both libraries, `app/src/main/assets/speedtest.bin` (0.9 MB, two seconds of Tears of Steel, CC BY 3.0).

**Not stored:** nothing. No new key, no file.

**Checks**

| Check | Result |
|---|---|
| Every fast function against the plain code (qemu) | 32 bit 207,880, 64 bit 111,680 comparisons, 0 differences |
| Films, 32 and 64 bit against the old library: H.264 10 bit in Full HD and 720p, interlaced, HEVC, HDR, VP9, MPEG-2; damaged packets | Every picture equal, no crash |
| Work for one second of Full HD with 10 bit at 4.8 Mbit/s, counted instructions | 32 bit 1.90 to 1.67, 64 bit 2.37 to 1.31 thousand million |
| Power needed for that film, simulated | 32 bit 3.9 to 2.9, 64 bit 3.7 to 2.3 thousand million instructions a second for all cores |
| Step `SOME` in a film with usual B pictures | Every fourth picture is missing, evenly; plays from 2.0 to 2.2 on in the simulation |
| Threads take the priority of the thread that opens the decoder | Seen on Linux (qemu): four of four |
| Real player page: the decoder of the TV fails | The app takes over at the same place; the catching up (HALF, then PLAIN) is in the log |
| `docs/testing/SpeedLab.kt.txt` with the real library | A result, stops early, no thread left |

**Not checked:** a real TV: smoothness, memory, priorities and the result of the speed test there.

**Limits:** VP9 does not say which pictures are free, so `SOME` does nothing there. HEVC with 10 bit on a TV without a decoder for it stays too heavy for 32 bit (FL-07 of the audit). The limits of the verdict (42 and 24 pictures a second) come from a simulation.

**Risks:** Medium, player core. More memory while the app decodes (25 MB in Full HD with 10 bit). A step kept from a title that was slow for another reason holds until the try after 25 seconds or until the app is closed.

**Tests:** T560, T561, B-1007, B-1008.

5,059 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean.
