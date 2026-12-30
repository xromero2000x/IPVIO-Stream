# T-694, T-695 (Full HD), T-696, T-697 A picture whatever the decoder of the TV can do

**Status:** done in code, not device tested. Ordered by the repository owner on 30 Dec 2026 after `docs/audit/h264-4k-and-10bit-2026-12-30.md`.

**Goal:** the worst case, a TV that has no decoder for a format or one that fails: H.264, HEVC (8 and 10 bit), VP9 and MPEG-2 up to Full HD show a picture without a choice for the viewer. H.264 with 10 bit in Full HD plays or gives way with a clear message. 4K with H.264 gives way at once when the TV does not name it.

**Solution**

| Task | What |
|---|---|
| T-694 | The hardware decoders are asked for size and rate before the first picture; a smaller version of the same language plays at once. Trouble with H.264 in 4K is counted apart, in memory only: no new stored key |
| T-696 | HEVC, VP9, MPEG-2 and H.264 in the decoder of the app. The device comes first; the app takes over when it has no decoder, reports an error, shows no first picture or stands for the second time. HDR (PQ, HLG) becomes normal colours, interlaced pictures lose their comb |
| T-697 | NEON code for 32 bit ARM where FFmpeg has none (`native/picture-decoder/fast32/`) |
| T-695 | H.264 with 10 bit up to Full HD goes to the app after another version. Too slow: no smoothing, half of the pictures or a smaller version, then the message |

**Affected files:** AppPictureLogic.kt, AppPictureRenderer.kt, AppCodec.kt, new AppPictureLoad.kt and LargePictureLogic.kt, NoPictureLogic.kt, Playback.kt, SoftAudio.kt, VideoDecoderSwitch.kt, PlayerScreen.kt, `native/picture-decoder/`, both libraries.

**Checks**

| Check | Result |
|---|---|
| Every fast function against the plain code of FFmpeg (qemu) | 193,160 comparisons, 0 differences |
| Whole films, 32 bit ARM against the computer: 13 in H.264, HEVC, VP9, small and odd blocks, interlaced; 3 of them with damaged packets | Every picture equal |
| Simulated TV with a decoder for H.264 only | HEVC, HEVC 10 bit, HDR, VP9, MPEG-2 and H.264 10 bit up to Full HD play; HEVC 4K does not |
| Real player page: decoder refuses, fails at the first piece, fails after 28 seconds, shows nothing | The app decodes, same place |
| Real player page: 4K with H.264 on a decoder for Full HD | The smaller version at once |

A first version of the fast code ended the app with some HEVC films (a store of 32 bits at an odd place). `fast32/test.c` finds this.

**Cost** (counted instructions for one second of Full HD, 32 bit, in thousand millions, measured with the prototype): HEVC 8 bit 1.6, HEVC 10 bit 2.35, H.264 10 bit 1.75 to 2.7, H.264 8 bit 1.2 to 2.2; with half of the pictures about half. The reference TV is assumed to have 2.5 to 3 to spare. Not measured on a device.

**Not checked:** a real TV; smoothness, heat and memory there; drawing on the graphics chip of a TV.

**Limits:** 4K in a format the TV cannot decode, AV1 and Dolby Vision without a normal picture stay as they are. x86 devices have no library. The last few pictures of a film are not shown when the app decodes.

**Risks:** Medium, player core. FFmpeg now reads more formats from the files of a provider, so updates for security matter more (ADR 0013).

**Tests:** T558, T559, B-1005, B-1006.

5,050 unit tests, 0 failed, 3 skipped; debug and bench builds and check scripts clean.
