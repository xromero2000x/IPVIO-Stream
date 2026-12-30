# Decoder inside the app (T-692, T-695)

`decoder.c` becomes `libipviocodec.so`: FFmpeg decodes XviD/DivX, DivX 3, WMV 1 to 3, VC-1, H.264 and WMA, OpenGL ES puts the picture on the screen. The app calls it through `AppCodec.kt`. Which formats it gets: `AppPictureLogic.kt`. Why it exists: `docs/adr/0013-own-picture-decoder.md`.

The built libraries for `armeabi-v7a` and `arm64-v8a` are in `app/src/main/jniLibs/`, so Gradle and CI need no NDK. On other processors the library is missing and the device decodes as before.

## Build

Needs Linux, `curl`, `make` and the Android NDK r27c. FFmpeg is downloaded; version and checksum stand in `build.sh`. Build again after every change of `decoder.c` or of the FFmpeg version, and commit the libraries with it.

```bash
./build.sh /path/to/android-ndk-r27c
```

FFmpeg is used under the LGPL 2.1 or later (no GPL or non-free parts are switched on), text in `licenses/LGPL-2.1_FFmpeg.txt`; `decoder.c` is GPL-3.0 like the app.

## Check without a device

`packets.py` (needs PyAV) writes the packets of a film, `check.c` decodes them and prints a checksum per picture. Built for the computer (`./build.sh <ndk> host`) it also paints a picture with OpenGL. For ARM: a static program with `-DNO_SCREEN`, target Android 29, run with `qemu-aarch64` or `qemu-arm`.
The library of the `host` build also loads in the JVM: `docs/testing/AppCodecLab.kt.txt`. The way to the screen of a TV (`draw`) runs on a device only.
