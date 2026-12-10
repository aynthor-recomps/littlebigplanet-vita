# Building it yourself

The converter ([converter/convert.py](../converter/convert.py)) is the build: it gets [Nativ](https://github.com/TheLostPantheon/nativ)
at [patches/BASE_COMMIT](../patches/BASE_COMMIT), applies [patches/nativ-thor.patch](../patches/nativ-thor.patch), copies
[nativ/](../nativ) over it, and runs Nativ's own stages on the player's files.

```sh
python3.12 converter/convert.py <folder with your files> --out <folder>
```

`--check` only looks whether everything is there. Its working files are in `work/`.

## The kit

`kit/` has three libraries for Android (in the converter's download, not in the repository). To build them, with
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
