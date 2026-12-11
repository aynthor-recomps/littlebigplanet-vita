#!/usr/bin/env python3
"""make_decrypt.py NATIV OUT: which of Nativ's files the decrypter is (they are not in the downloads: the converter gets them
from Nativ's own repository, the version this port is made on), with what this port changes in them -> decrypt.json"""
import difflib, hashlib, json, subprocess, sys
nativ, out = sys.argv[1:3]
base = open(__file__.rsplit("/", 1)[0] + "/../patches/BASE_COMMIT").read().strip()
git = lambda *a: subprocess.run(["git", "-C", nativ, *a], check=True, capture_output=True).stdout
files = []
for f in git("ls-tree", "-r", "--name-only", base, "decrypt/vitadecrypt").decode().split():
    if "/tests/" in f or not f.endswith(".py"): continue
    old = git("show", f"{base}:{f}"); new = open(f"{nativ}/{f}", "rb").read(); edits = []
    if old != new:   # only the lines that change, by their number
        a, b = old.decode().splitlines(True), new.decode().splitlines(True)
        edits = [[i, j, "".join(b[k:l])] for t, i, j, k, l in difflib.SequenceMatcher(None, a, b, False).get_opcodes() if t != "equal"]
    files.append({"path": f, "sha256": hashlib.sha256(old).hexdigest(), "edits": edits})
json.dump({"url": f"https://raw.githubusercontent.com/TheLostPantheon/nativ/{base}/", "files": files}, open(out, "w"), indent=1)
