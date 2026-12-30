# Decoder inside the app (T-692, T-695, T-696, T-697)

`decoder.c` becomes `libipviocodec.so`: FFmpeg decodes XviD/DivX, DivX 3, WMV 1 to 3, VC-1, H.264, HEVC, VP9, MPEG-2 and WMA, OpenGL ES puts the picture on the screen. The app calls it through `AppCodec.kt`. Which formats it gets: `AppPictureLogic.kt`. Why it exists: `docs/adr/0013-own-picture-decoder.md`.

The built libraries for `armeabi-v7a` and `arm64-v8a` are in `app/src/main/jniLibs/`, so Gradle and CI need no NDK. On other processors the library is missing and the device decodes as before.

## Build

Needs Linux, `curl`, `make` and the Android NDK r27c. FFmpeg is downloaded; version and checksum stand in `build.sh`. Build again after every change of `decoder.c` or of the FFmpeg version, and commit the libraries with it.

```bash
./build.sh /path/to/android-ndk-r27c
```

## Fast code for ARM (T-697, T-699)

FFmpeg has no NEON code for 10 bit on 32 bit ARM, nor for the colour planes of HEVC with 8 bit; on 64 bit it lacks most of it for H.264 with 10 bit. `fast32/` holds it: `hevc_mc_fast32.c` and `h264_fast32.h`; `apply.py` puts both into the sources after unpacking and stops when these are not as expected. `h264_fast32.h` serves 32 and 64 bit, the HEVC part 32 bit only. Not covered: the smoothing of edges inside intra blocks, weighted prediction.

`fast32/test.c` compares every function with the plain code: random and extreme values, all block sizes and positions, odd places in memory. Build it statically for `armv7a-linux-androideabi29` and `aarch64-linux-android29` with the folders and libraries of the two builds and run it with `qemu-arm` and `qemu-aarch64`; it must say "0 differences". Run it after every change here and after every new FFmpeg version.

FFmpeg is used under the LGPL 2.1 or later (no GPL or non-free parts are switched on), text in `licenses/LGPL-2.1_FFmpeg.txt`; the files in `fast32/` have the same licence as FFmpeg; `decoder.c` is GPL-3.0 like the app.

## Check without a device

`packets.py` (needs PyAV) writes the packets of a film, `check.c` decodes them and prints a checksum per picture. Built for the computer (`./build.sh <ndk> host`) it also paints a picture with OpenGL. For ARM: a static program with `-DNO_SCREEN`, target Android 29, run with `qemu-aarch64` or `qemu-arm`.
The library of the `host` build also loads in the JVM: `docs/testing/AppCodecLab.kt.txt`. The way to the screen of a TV (`draw`) runs on a device only.
