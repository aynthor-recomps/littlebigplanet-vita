#!/usr/bin/env python3
"""The optimized shaders a build's own play made (shader_cache/*.spv on the handheld), as one file its APK brings along, so
that another handheld's first visits don't make them again. They are the game's own programs, translated: like the rest of
a game's build they stay with it (android/build, out of the repository).

  adb pull /sdcard/Android/data/<package>/files/shader_cache <folder>
  android/spv-pack.py <title> <folder>          -> android/build/spv-<title>.pack, which make-apk.py picks up
"""
import os, struct, sys
title, folder = sys.argv[1], sys.argv[2]
out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "build", f"spv-{title}.pack")
mods = []
for f in os.listdir(folder):
    if len(f) != 20 or not f.endswith(".spv"): continue
    b = open(os.path.join(folder, f), "rb").read()
    magic, _, n = struct.unpack_from("<3I", b)
    if magic == 0x4F565053 and len(b) == 12 + 4 * n: mods.append((int(f[:16], 16), b[12:]))
mods.sort()
at = 2 + 4 * len(mods)
with open(out, "wb") as o:
    o.write(struct.pack("<2I", 0x4B565053, len(mods)))
    for key, m in mods:
        o.write(struct.pack("<4I", key & 0xFFFFFFFF, key >> 32, len(m) // 4, at)); at += len(m) // 4
    for _, m in mods: o.write(m)
print(f"{len(mods)} shaders, {at * 4 / 1e6:.1f} MB -> {out}")
