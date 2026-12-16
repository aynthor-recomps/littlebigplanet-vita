# Building it yourself

Two things are made: the app, which has nothing of the game, and the converter, which makes the game's folder from the
player's files. Both come from [Nativ](https://github.com/TheLostPantheon/nativ) at [patches/BASE_COMMIT](../patches/BASE_COMMIT),
with [patches/nativ-thor.patch](../patches/nativ-thor.patch) applied and [nativ/](../nativ) copied over it:

```sh
git clone https://github.com/TheLostPantheon/nativ work/nativ && cd work/nativ
git checkout $(cat ../../patches/BASE_COMMIT) && git apply ../../patches/nativ-thor.patch && cp -R ../../nativ/ .
```

## The app

With `ANDROID_HOME`, `ANDROID_NDK_HOME` (27.2), `JAVA_HOME` (21) and the kit (below) set, from `work/nativ`:

```sh
export TARGET=android GAMEPACK=1 RECOMP_PACK_SOURCES=$PWD/packs/PCSF00021/hooks.c:$PWD/packs/PCSF00021/server.c
export RECOMP_RUN_ENV="RECOMP_DRM_OWNED_ONLY=1 RECOMP_GAME_OPTIONS=online RECOMP_NET_SERVERS=lbpvita.online.scee.com,lbpvita-beta.online.scee.com RECOMP_NP_ENTITLEMENTS=LBPVNETPASSK0001 RECOMP_ONLINE_DHT_DEFAULT=0 RECOMP_GAME_LANGUAGES=english_us,french,german,italian,spanish,portuguese_pt,dutch,russian,polish,swedish,danish,norwegian,finnish"
python3.12 runtime/build.py /tmp/host /tmp/libmain          # /tmp/libmain.so: the runtime alone (runtime/core/gamepack.c)
python3.12 ../../converter/make_kit.py tools . /tmp/tools
python3.12 ../../converter/make_kit.py android /tmp/tools PYTHON ZIG LIBCAPSTONE.so /tmp/extra
HOST_SO=/tmp/libmain.so EXTRA=/tmp/extra ICON=../../docs/images/icon-256.png python3.12 android/make-apk.py PCSF00021
```

`PYTHON` is the `prefix` folder of [python.org's Python 3.14 for Android](https://www.python.org/downloads/android/); `ZIG`
the `ziglang` folder of the `ziglang` 0.17.1 wheel for aarch64 Linux; `LIBCAPSTONE.so` capstone 5.0.9 (its source package),
built with the NDK's CMake toolchain. `make-apk.py` reads where the game starts from a converted copy's
`analysis/eboot.data.json` (`ENTRY_JSON`).

## The converter

[converter/convert.py](../converter/convert.py) runs Nativ's own stages on the player's files, then compiles the result with
[zig](https://ziglang.org)'s clang: the same on Windows, on a Mac and on the Thor. `make_kit.py mac TOOLS OUT.zip` and
`make_kit.py windows TOOLS WHEELS OUT.zip` make the downloads.

## The kit

`kit/` has three libraries for Android (not in the repository; `ATIV_ANDROID_TOOLCHAIN`, `ATIV_ANDROID_FFMPEG` and
`ATIV_ANDROID_SPIRV_OPT` name them). To build them, with
`ANDROID_NDK_HOME` set, run from `work/nativ`:

```sh
export ATIV_ANDROID_TOOLCHAIN=$PWD/../../kit/sdl3-android
runtime/platform/android/setup-toolchain.sh
JOBS=1 runtime/platform/android/build-spirv-opt.sh
```

and, in FFmpeg 7.1.1's source, with `T` the NDK's `toolchains/llvm/prebuilt/<system>/bin`:

```sh
./configure --prefix=<this repo>/kit/ffmpeg-android/arm64 --target-os=android --arch=aarch64 --enable-cross-compile \
  --cc=$T/aarch64-linux-android26-clang --cxx=$T/aarch64-linux-android26-clang++ --ar=$T/llvm-ar --nm=$T/llvm-nm \
  --ranlib=$T/llvm-ranlib --strip=$T/llvm-strip --extra-cflags=-fPIC --enable-static --disable-shared --enable-pic \
  --disable-everything --disable-programs --disable-doc --disable-network --disable-autodetect --disable-avdevice \
  --disable-avformat --disable-swscale --disable-swresample --disable-avfilter --disable-debug \
  --enable-decoder=h264 --enable-decoder=aac --enable-decoder=mp3float --enable-parser=h264 --enable-parser=hevc
make -j8 install
```
