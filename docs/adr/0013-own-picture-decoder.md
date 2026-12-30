# ADR 0013: A small picture decoder inside the app

## Status

Accepted (repository owner, 30 Dec 2026: T-692 and the part of T-695 up to 720p). Not device tested.

## Context

XviD, DivX 3, WMV and H.264 with 10 bit have no decoder on many TVs; others name one that fails on real films. The list of the owner has more than 9,000 episodes in AVI, most without another version. The FFmpeg library in the app decodes sound only. Measurements: `docs/audit/rare-picture-formats-2026-12-30.md`.

Options: (1) NextLib, a ready library: about 5.5 MB per processor kind, without DivX 3 and WMV 3. (2) An external player: another app, no Continue watching. (3) An own build of FFmpeg with these formats only.

## Decision

- Option 3: `native/picture-decoder/` holds the C source, a build script with a fixed FFmpeg version and checksum, and checks. The built libraries for the two ARM kinds are in the repository, so Gradle and CI stay as they are.
- The app decodes only what costs little (up to about 1280 x 720). Larger pictures and everything else stay with the device.
- Added on 30 Dec 2026 (T-695, T-696, approved by the repository owner): HEVC, VP9, MPEG-2 and H.264 up to Full HD, as a net below the decoders of the device: only when the device has none or it fails. 4K stays with the device.
- Added on 30 Dec 2026 (T-697): own NEON code for 32 bit ARM (`fast32/`), put into the FFmpeg sources by the build script, because FFmpeg has none for 10 bit there. A new FFmpeg version must pass `fast32/test.c`.
- OpenGL ES draws, with public calls only, so the screen can go back to a decoder of the device at any time.
- No library or a failure while drawing: the app goes on as before, with the decoders of the device.

## Consequences

- The APK grows by about 8.5 MB.
- FFmpeg must be updated by hand when it gets security fixes: raise the version in `build.sh`, build, commit. Input comes from the provider's files, so this matters.
- Reference for the cost is an entry-level TV (four Cortex-A55 at 1.1 GHz, 2 GB).
