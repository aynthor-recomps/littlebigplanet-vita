#!/usr/bin/env python3
"""The game's files for a player to copy to the handheld: the decrypted game with its update layered in, as one folder
the app imports at its first start (android/thor/ImportActivity.java checks it against the APK's own list).

    export-game.py <title> <out folder>
"""
import os, shutil, sys

def main():
    if len(sys.argv) != 3: sys.exit(__doc__)
    title, out = sys.argv[1], sys.argv[2]
    lib = os.environ.get("NATIV_LIBRARY") or os.path.expanduser("~/Library/Application Support/ProjectNativ/Nativ/library")
    W = os.path.join(lib, "decrypted", title)
    src = os.path.join(W, "app0_patched") if os.path.isdir(os.path.join(W, "app0_patched")) else os.path.join(W, "app0")
    if not os.path.isdir(src): sys.exit(f"{title}: no decrypted game in {W}")
    dst = os.path.join(out, title)
    if os.path.exists(dst): sys.exit(f"{dst} exists: remove it first")
    n = size = 0
    for root, _, files in os.walk(src):
        for f in files:
            if f.startswith("._") or f == ".DS_Store": continue
            s = os.path.join(root, f); d = os.path.join(dst, os.path.relpath(s, src))
            os.makedirs(os.path.dirname(d), exist_ok=True); shutil.copyfile(s, d)
            n += 1; size += os.path.getsize(s)
    print(f"{dst}: {n} files, {size / 1e9:.2f} GB -- copy this folder to the handheld (Download is fine) and pick it in the app")

if __name__ == "__main__": main()
