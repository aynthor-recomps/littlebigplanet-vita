#!/bin/bash
# The converter's download: what is committed here, and kit/ (docs/BUILD.md) -> dist/LittleBigPlanet-Converter.zip
set -euo pipefail
cd "$(dirname "$0")/.."
[ -f kit/sdl3-android/lib/libSDL3.so ] || { echo "no kit/: docs/BUILD.md says how to build it" >&2; exit 1; }
mkdir -p dist; rm -rf dist/zip dist/LittleBigPlanet-Converter.zip; D="dist/zip/LittleBigPlanet Converter"; mkdir -p "$D"
git archive HEAD | tar -x -C "$D"
COPYFILE_DISABLE=1 cp -R kit "$D/kit"
(cd dist/zip && zip -qrX ../LittleBigPlanet-Converter.zip "LittleBigPlanet Converter" -x '*/._*' '*/.DS_Store')
rm -rf dist/zip; ls -l dist/LittleBigPlanet-Converter.zip
