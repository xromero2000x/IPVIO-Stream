# T-655 Sound rescue

**Goal:** Approved by the repository owner on 29 Dec 2026 (FR-04, FR-12 of `docs/audit/formats-remaining-2026-12-29.md`, plan `docs/audit/formats-plan-2026-12-29.md`): a movie does not end because the TV, the receiver or the decoder of the device fails with its sound.

**Cause:** The sound goes compressed to the TV or receiver, else to the decoder of the device, else to the decoder inside the app. After an error the player prepared again on the same way, three times, then the title ended.

**What changed:**

1. `SoundRescue` holds the formats that only the decoder inside the app may take. The sound output then refuses them compressed (`NoPassthroughSink`) and the device names no decoder for them (`SoftAudio.deviceDecoders`). Media3 asks both each time it chooses the tracks, so the same player goes on; it is not built anew.
2. On an error of the sound output (5001 to 5004) or of an audio decoder, `soundRescue` in `PlayerScreen` puts the format there and continues at the same place with a short notice. It holds until the app is closed, for the next episode and for channels too. E-AC-3 with Atmos and DTS-HD go with their basic format.
3. Sound that had played for 30 seconds, or that breaks for the first time while playing, gets the ordinary retry first: a receiver that was switched off keeps Dolby.
4. If the app fails too, the format goes back to the usual ways and the rules from before apply. Once per title and format.
5. Audio menu: "No sound? Decode in the app" for AC-3, E-AC-3, DTS and TrueHD while "Sound output" is on Automatic. It sets "Always decode in the app" and changes the sound at once, without a new connection.
6. Found on the way: "Always decode in the app" answered only one of the two questions of the device's sound path, so that path could still send compressed sound. Both are answered now.

**Affected files:** `SoundRescueLogic.kt`, `DictT655.kt` (new), `SoftAudio.kt`, `Playback.kt`, `PlayerScreen.kt`, `PlayerPanels.kt`, `Lang.kt`.

**Acceptance criteria and device steps:** B-981, T535.

**Risks:** Medium. A receiver gets decoded sound instead of Dolby for this format until the app is closed. No stored data change; the menu line writes the existing setting. Decoding costs processor time; on the test server 0.2 s for 60 s of AC-3 5.1, not measured on a device.

**Test results:** `docs/testing/RescueLab.kt.txt` with the real player engine and a TV that announces AC-3 and fails: before, four errors and the end; now one error and the movie goes on at the same place. TV that breaks while playing: one retry, then the app. Audio menu: same connection, no pause to load. A TV that works keeps its compressed sound. Real player screen with an AC-3 decoder that refuses to start: the movie goes on. The decoder inside the app cannot run on the test server; a stand-in took its place there. Unit tests and builds: see WORK_STATE.

**Status:** done, not device tested.
