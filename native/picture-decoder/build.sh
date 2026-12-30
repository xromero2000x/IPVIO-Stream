#!/usr/bin/env bash
# Builds libipviocodec.so (T-692) for the app: ./build.sh <folder of the Android NDK r27c> [abi ...]. Result: app/src/main/jniLibs/<abi>/.
# "host" as abi builds one for the tests on a computer, into the work folder. WORK = work folder (default: a new one).
# T-697: fast32/ holds fast code for 32 bit ARM that FFmpeg lacks; it goes into the sources once, after unpacking.
# The version of FFmpeg and its checksum stand here, so everybody can build the same library again (LGPL).
set -euo pipefail
VERSION=n9.0.2
SHA256=6e374ed621e48faa40639307dff48ba6fe574a509977956d2cce9669b7cc27e9
HERE=$(cd "$(dirname "$0")" && pwd)
NDK=${1:?folder of the Android NDK}; shift
[ $# -gt 0 ] || set -- armeabi-v7a arm64-v8a
WORK=${WORK:-$(mktemp -d)}
mkdir -p "$WORK"
[ -f "$WORK/ffmpeg.tar.gz" ] || curl -fsSL -o "$WORK/ffmpeg.tar.gz" "https://codeload.github.com/FFmpeg/FFmpeg/tar.gz/refs/tags/$VERSION"
echo "$SHA256  $WORK/ffmpeg.tar.gz" | sha256sum -c -
[ -d "$WORK/ffmpeg" ] || { mkdir "$WORK/ffmpeg"; tar xzf "$WORK/ffmpeg.tar.gz" -C "$WORK/ffmpeg" --strip-components=1; python3 -I "$HERE/fast32/apply.py" "$WORK/ffmpeg"; }
BIN=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin
DECODERS="mpeg4 msmpeg4v1 msmpeg4v2 msmpeg4v3 wmv1 wmv2 wmv3 vc1 h264 wmav1 wmav2 wmapro hevc vp9 mpeg2video"
for abi in "$@"; do
  case $abi in
    armeabi-v7a) cc=$BIN/armv7a-linux-androideabi24-clang; target="--arch=arm --cpu=armv7-a --enable-neon" ;;
    arm64-v8a) cc=$BIN/aarch64-linux-android24-clang; target="--arch=aarch64 --cpu=armv8-a" ;;
    host) cc=gcc; target="--disable-x86asm" ;;
    *) echo "unknown abi $abi"; exit 1 ;;
  esac
  out=$WORK/$abi; mkdir -p "$out"; cd "$out"
  # The folder of the build must not stand in the library: it would differ on every computer
  cflags="-ffile-prefix-map=$WORK=."
  if [ "$abi" = host ]; then strip=strip; libs="-lEGL -lGLESv2 -lm -lpthread"; java="-I${JAVA_HOME:?}/include -I$JAVA_HOME/include/linux"
  else
    strip=$BIN/llvm-strip; libs="-lEGL -lGLESv2 -landroid -llog -lm -Wl,-z,max-page-size=16384"; java=
    target="$target --target-os=android --enable-cross-compile --cc=$cc --nm=$BIN/llvm-nm --ar=$BIN/llvm-ar --ranlib=$BIN/llvm-ranlib --strip=$strip"
  fi
  # shellcheck disable=SC2086
  "$WORK/ffmpeg/configure" $target --extra-cflags="$cflags" --disable-everything --disable-autodetect --disable-programs --disable-doc --disable-avformat --disable-avdevice \
    --disable-avfilter --disable-swresample --disable-swscale --disable-network --disable-debug --enable-pic --enable-pthreads \
    $(for d in $DECODERS; do echo "--enable-decoder=$d"; done) > configure.log 2>&1
  # FFmpeg writes the call above, with the folders of this computer, into the library
  sed -i 's|^#define FFMPEG_CONFIGURATION .*|#define FFMPEG_CONFIGURATION "see native/picture-decoder/build.sh"|' config.h
  make -j"$(nproc)" > make.log 2>&1
  echo '{ global: Java_com_ipvio_stream_AppCodec_*; local: *; };' > exports
  # shellcheck disable=SC2086
  $cc -shared -fPIC -O2 -Wall -Wextra $cflags $java -I"$WORK/ffmpeg" -I. "$HERE/decoder.c" -o libipviocodec.so \
    libavcodec/libavcodec.a libavutil/libavutil.a -Wl,--version-script=exports -Wl,--gc-sections -Wl,-Bsymbolic -Wl,--no-undefined $libs
  if [ "$abi" = host ]; then continue; fi
  $strip libipviocodec.so
  mkdir -p "$HERE/../../app/src/main/jniLibs/$abi"
  cp libipviocodec.so "$HERE/../../app/src/main/jniLibs/$abi/"
done
echo "built in $WORK"
