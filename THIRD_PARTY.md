# Third-party code

| Component | Use | License |
|:--|:--|:--|
| [Nativ](https://github.com/TheLostPantheon/nativ) | The recompiler and runtime this port patches ([patches/](patches)); the converter has its stages | GPL-2.0 or later; its own parts are in its [THIRD_PARTY.md](https://github.com/TheLostPantheon/nativ/blob/main/THIRD_PARTY.md) |
| [doa5-v-arm](https://github.com/hjcoggan/doa5-v-arm) | Where Nativ's Android target comes from | GPL-2.0 |

In the app:

| Component | Version | License |
|:--|:--|:--|
| [SDL](https://github.com/libsdl-org/SDL/releases/tag/release-3.4.16), with [our pipeline cache patch](nativ/runtime/platform/android/sdl-pipeline-cache.patch) | 3.4.16 | zlib |
| [FFmpeg](https://ffmpeg.org/releases/ffmpeg-7.1.1.tar.xz): libavcodec and libavutil, unmodified (H.264, AAC and MP3 decoders; how it was built: [docs/BUILD.md](docs/BUILD.md)) | 7.1.1 | LGPL-2.1 or later |
| SPIRV-Tools' optimizer, from the Android NDK | NDK 27.2 | Apache-2.0 |
| [Dear ImGui](https://github.com/ocornut/imgui) and what else Nativ's runtime includes | | MIT and others: Nativ's [THIRD_PARTY.md](https://github.com/TheLostPantheon/nativ/blob/main/THIRD_PARTY.md) |

In the app and the converter, unmodified:

| Component | Version | License |
|:--|:--|:--|
| [Python](https://www.python.org), with OpenSSL | 3.14 (Android), 3.12 (Windows) | PSF-2.0; Apache-2.0 |
| [Zig](https://ziglang.org), with LLVM and musl's headers | 0.17.1 | MIT; Apache-2.0 with LLVM exceptions |
| [Capstone](https://www.capstone-engine.org) | 5.0.9 | BSD-3-Clause |
| [PyCryptodome](https://www.pycryptodome.org) (Windows, Mac) | 3.24.0 | BSD-2-Clause, public domain |

This repository contains none of the game's files, and no keys or licences.
