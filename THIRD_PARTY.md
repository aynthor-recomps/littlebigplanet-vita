# Third-party code

| Component | Use | License |
|:--|:--|:--|
| [Nativ](https://github.com/TheLostPantheon/nativ) | The recompiler and runtime this port patches ([patches/](patches)); the converter fetches it from its own repository | GPL-2.0 or later; its own parts are in its [THIRD_PARTY.md](https://github.com/TheLostPantheon/nativ/blob/main/THIRD_PARTY.md) |
| [doa5-v-arm](https://github.com/hjcoggan/doa5-v-arm) | Where Nativ's Android target comes from | GPL-2.0 |

In the converter's download (`kit/`, with the licences in `kit/licenses`), built for Android:

| Component | Version | License |
|:--|:--|:--|
| [SDL](https://github.com/libsdl-org/SDL/releases/tag/release-3.4.16), with [our pipeline cache patch](nativ/runtime/platform/android/sdl-pipeline-cache.patch) | 3.4.16 | zlib |
| [FFmpeg](https://ffmpeg.org/releases/ffmpeg-7.1.1.tar.xz): libavcodec and libavutil, unmodified (H.264, AAC and MP3 decoders; how it was built: [docs/BUILD.md](docs/BUILD.md)) | 7.1.1 | LGPL-2.1 or later |
| SPIRV-Tools' optimizer, from the Android NDK | NDK 27.2 | Apache-2.0 |

This repository contains none of the game's files, and no keys or licences.
