#!/usr/bin/env python3
"""LittleBigPlanet Converter: makes the game from the player's own copy, on their own computer or on the Thor: for the
AYN Thor, and on Windows for the PC itself.

    converter/convert.py <folder with your files> [--out <folder>] [--for thor|pc|both] [--check]

The folder holds the game (.pkg), its 1.22 update (.pkg), their licence (work.bin or .rif) and Sony's firmware update
(PSVUPDAT.PUP). Out comes one folder, "LittleBigPlanet Ready", for the app to open (LittleBigPlanet.apk, the same for everyone: it has
nothing of the game). Nothing is sent anywhere, and the result is for this player only.
"""
import argparse, builtins, glob, os, shutil, subprocess, sys, threading, time
from concurrent.futures import ThreadPoolExecutor, as_completed

HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(HERE)
TITLE = "PCSF00021"; VERSION = "1.22"
PC = "LittleBigPlanet"   # (the PC's game: the program, from tools/pc, with the game's folder fs/app0 beside it)
READY = "LittleBigPlanet Ready"   # (the folder to copy to the Thor; the app takes it by what is in it, under any name)
WIN = os.name == "nt"; ANDROID = os.environ.get("LBP_ANDROID") == "1"   # (ANDROID: run by the app, on the Thor)
TOOLS = os.environ.get("LBP_TOOLS") or os.path.join(ROOT, "tools")      # Nativ's stages, this port's changes over them (make_kit.py)
PACKAGES = ("capstone==5.0.9", "pycryptodome==3.24.0", "ziglang==0.17.1")
MODULES = "libc libgxm_es4 libgpu_es4 libfios2 libscemp4".split()       # (packs/PCSF00021/pack.toml)
QUIET = {"creationflags": 0x08000000} if WIN else {}


LIVE = not ANDROID and sys.stdout is not None and sys.stdout.isatty(); SAY = threading.Lock()
def print(*a, **k):
    """(over the line that moves, below)"""
    with SAY:
        if LIVE: builtins.print("\r" + " " * 60 + "\r", end="")
        builtins.print(*a, **k)


SPIN = "|/-" + chr(92)
def alive():
    """a line that moves while it works, so nobody takes a long step for a frozen one"""
    t0 = time.time(); n = 0
    while LIVE:
        time.sleep(.25); n += 1; s = int(time.time() - t0)
        with SAY:
            if LIVE: builtins.print(f"\r  {SPIN[n % 4]} working... {s // 60}:{s % 60:02d}  (don't close this) ", end="", flush=True)


class Problem(Exception):
    """what went wrong: a code the app has words for in each language, and the words here"""
    def __init__(self, text, code="failed", detail=""): super().__init__(text); self.code, self.detail = code, detail


STEP = ["open"]
WHY = {   # a stop's kind -> what to tell the person (the app on the Thor has these in each language: Lang.F_*)
    "files": "The game's files could not be opened. One may be incomplete or damaged, or the licence is from another copy: get them again and run this again.",
    "version": "The game's code could not be read. It must be the European version (PCSF00021) with update 1.22.",
    "memory": "This machine ran out of memory. Close other programs and run this again: it goes on from where it stopped.",
    "space": "The disk is full: free some 7 GB and run this again (it goes on from where it stopped).",
    "app": "This is a fault in the converter, not in your files. Get the newest version; if it still happens, send us the line below:\n  https://github.com/aynthor-recomps/littlebigplanet-vita/issues"}


def why(code, text):
    """(the kind of stop, its most telling line) from a failed step's exit code and output"""
    low = text.lower(); lines = [l.strip() for l in text.strip().splitlines() if l.strip()] or ["?"]
    tell = next((l for l in lines if "error" in l.lower() and not l.startswith(">>>")), next((l for l in reversed(lines) if not l.startswith(">>>")), lines[-1]))
    tell = " ".join(os.path.basename(w) if ("/" in w or "\\" in w) and not w.startswith("http") else w for w in tell.split())[:140]
    if "no space left" in low or "enospc" in low or "disk full" in low: return "space", tell
    if code in (-9, 137, -1073741801) or "memoryerror" in low or "out of memory" in low or "outofmemory" in low or "bad_alloc" in low or "cannot allocate" in low: return "memory", tell
    return {"open": "files", "read": "version"}.get(STEP[0], "app"), tell


def at(part, code, text):
    """where it is (0 to 1): a line for the app on the Thor, else for the person at the computer"""
    STEP[0] = code
    if ANDROID: print(f"@ {part:.3f} {code}", flush=True)
    elif text: print(f"\n[{part * 100:3.0f}%] {text}", flush=True)


def run(argv, env=None, cwd=None):
    r = subprocess.run([str(a) for a in argv], env=env, cwd=cwd, input=b"", stdout=subprocess.PIPE, stderr=subprocess.STDOUT, **QUIET)
    text = r.stdout.decode("utf-8", "replace")
    if r.returncode:
        print(text[-4000:], flush=True)
        kind, tell = why(r.returncode, text)
        raise Problem(WHY[kind] + "\n\n  " + tell, kind, "7" if kind == "space" else tell)
    return text


def python(work):
    """the Python that has what the tools import: this one when it does (Windows' download, the Thor), else one made here"""
    try:
        import capstone, Crypto.Cipher.AES   # noqa: F401
        if os.environ.get("LBP_ZIG") or os.path.isdir(os.path.join(ROOT, "zig")): return sys.executable
    except ImportError: pass
    v = os.path.join(work, "venv"); py = os.path.join(v, "Scripts", "python.exe") if WIN else os.path.join(v, "bin", "python")
    if not os.path.isfile(py): run([sys.executable, "-m", "venv", v])
    if subprocess.run([py, "-c", "import capstone, Crypto.Cipher.AES, ziglang"], capture_output=True).returncode:
        print("  getting the compiler (about 100 MB, once)", flush=True)
        run([py, "-m", "pip", "install", "--quiet", "--disable-pip-version-check", *PACKAGES])
    return py


def zig(py):
    """(the compiler, its headers' folder)"""
    z = os.environ.get("LBP_ZIG")
    if z: return z, os.environ["LBP_ZIG_LIB"]
    d = os.path.join(ROOT, "zig")
    if not os.path.isdir(d): d = run([py, "-c", "import ziglang, os; print(os.path.dirname(ziglang.__file__))"]).strip()
    return os.path.join(d, "zig.exe" if WIN else "zig"), os.path.join(d, "lib")


def decrypter():
    """Nativ's decrypter, from its own repository (not in this download), with what this port changes in it"""
    import hashlib, json, urllib.request
    meta = json.load(open(os.path.join(TOOLS, "decrypt.json"), encoding="utf-8")); stamp = os.path.join(TOOLS, "decrypt", "ready")
    if os.path.isfile(stamp): return
    print("  getting the decrypter from Nativ (once)", flush=True)
    for f in meta["files"]:
        p = os.path.join(TOOLS, *f["path"].split("/")); raw = p + ".get"
        if not os.path.isfile(raw):   # (on the Thor the app has got them)
            os.makedirs(os.path.dirname(p), exist_ok=True)
            try:
                with urllib.request.urlopen(meta["url"] + f["path"], timeout=60) as r: got = r.read()
                with open(raw, "wb") as o: o.write(got)
            except OSError as e:   # (python.org's Python has no certificates on a Mac until they're installed: the Mac's own curl does)
                if sys.platform == "darwin" and not subprocess.run(["/usr/bin/curl", "-sfL", "-m", "60", "-o", raw, meta["url"] + f["path"]]).returncode: pass
                else: raise Problem(f"The decrypter could not be downloaded ({e}): this needs the internet, once.", "net")
        data = open(raw, "rb").read()
        if hashlib.sha256(data).hexdigest() != f["sha256"]: os.remove(raw); raise Problem("The decrypter did not download right: run this again.", "net")
        lines = data.decode().splitlines(True)
        for i, j, new in reversed(f["edits"]): lines[i:j] = [new]
        with open(p, "w", encoding="utf-8", newline="") as o: o.write("".join(lines))
    open(stamp, "w").close()


def find(folder, py, env):
    """the player's files: game, update, licence, firmware"""
    got = {}
    for d, sub, names in os.walk(folder):
        sub[:] = [s for s in sub if not s.startswith(".") and s not in (TITLE, READY, READY + ".part")]
        if os.path.relpath(d, folder).count(os.sep) >= 2: sub[:] = []
        for f in sorted(names):
            p = os.path.join(d, f); low = f.lower()
            if f.startswith("."): continue
            if low.endswith(".pup"): got["firmware"] = p
            elif low.endswith(".rif") or low == "work.bin": got["licence"] = p
            elif low.endswith(".pkg"):
                r = subprocess.run([py, os.path.join(TOOLS, "pipeline", "packs.py"), "info", p], env=env, capture_output=True, text=True, **QUIET)
                w = r.stdout.split()
                if r.returncode or len(w) < 4: print(f"  skipped (not a Vita package): {f}"); continue
                if w[1] != TITLE: print(f"  skipped (another game, {w[1]}): {f}"); continue
                if w[0] == "update" and w[2].lstrip("0") != VERSION: print(f"  skipped (update {w[2]}, the port plays {VERSION}): {f}"); continue
                if w[0] in ("game", "update"): got[w[0]] = p
    return got


NEED = {"game": ("the game, European version (.pkg, PCSF00021)", "PCSF00021 .pkg"), "update": ("its 1.22 update (.pkg)", "1.22 .pkg"),
        "licence": ("its licence (work.bin or .rif, from your own Vita)", "work.bin / .rif"), "firmware": ("Sony's firmware update (PSVUPDAT.PUP, 3.74)", "PSVUPDAT.PUP")}


def build(recomp, obj, out, zig_, lib, jobs, tick, pc=False):
    """the translated code, compiled for the Thor (64-bit ARM Android) into one library, libgame.so; pc: for this PC
    (64-bit Windows, this processor's every instruction when it is the one building) into game.dll"""
    os.makedirs(obj, exist_ok=True)
    rec = os.path.join(TOOLS, "recompiler"); inc = os.path.join(lib, "libc", "include")
    if pc:   # (zig cc: mingw-w64's headers and C runtime, built by zig from its own sources the first time)
        cc = [zig_, "cc", "-target", "x86_64-windows-gnu"] + (["-march=native"] if WIN else [])
    else:
        cc = [zig_, "clang", "--target=aarch64-linux-android28", "-fPIC", "-mno-outline-atomics", "-nostdinc"]
        # (the code needs the C headers alone, and zig's are there on every system: musl's, whose layouts it doesn't depend on)
        for d in (os.path.join(lib, "include"), *(os.path.join(inc, n) for n in ("aarch64-linux-musl", "generic-musl", "aarch64-linux-any", "any-linux-any"))):
            if os.path.isdir(d): cc += ["-isystem", d]
    cc += ["-O2", "-ffp-contract=off", "-w", "-DRECOMP_PACK", "-fvisibility=hidden", "-I" + rec, "-I" + recomp]
    env = {**os.environ, "ZIG_GLOBAL_CACHE_DIR": os.path.join(obj, "zig"), "ZIG_LOCAL_CACHE_DIR": os.path.join(obj, "zig")}
    parts = ["game.c"] + [os.path.basename(p) for p in glob.glob(os.path.join(glob.escape(recomp), "game_part*.c"))]
    for m in MODULES: parts += [os.path.basename(p) for p in glob.glob(os.path.join(glob.escape(recomp), f"mod_{m}.c")) + glob.glob(os.path.join(glob.escape(recomp), f"mod_{m}_part*.c"))]
    src = [os.path.join(recomp, p) for p in parts] + [os.path.join(rec, "pack.c")]
    src.sort(key=lambda p: -os.path.getsize(p))
    def one(p):
        o = os.path.join(obj, os.path.basename(p)[:-2] + ".o")
        if not (os.path.isfile(o) and os.path.getmtime(o) >= os.path.getmtime(p)):
            run(cc + ["-c", p, "-o", o + ".new"], env=env, cwd=obj); os.replace(o + ".new", o)
        return o, os.path.getsize(p)
    total = sum(os.path.getsize(p) for p in src); done = 0; objs = []
    with ThreadPoolExecutor(jobs) as pool:
        work = [pool.submit(one, p) for p in src]
        try:
            for w in as_completed(work):
                o, n = w.result(); objs.append(o); done += n; tick(done / total)
        except BaseException:
            for w in work: w.cancel()
            raise
    if pc:   # (linked against the program's names: its import library, made with it)
        rsp = os.path.join(obj, "link.txt")
        with open(rsp, "w", encoding="utf-8") as f: f.write("\n".join('"' + a.replace("\\", "/") + '"' for a in ["-target", "x86_64-windows-gnu", "-shared", "-s", "-o", out, *sorted(objs), os.path.join(TOOLS, "pc", "LittleBigPlanet.lib")]))
        run([zig_, "cc", "@" + rsp], env=env, cwd=obj)
        return
    libs = [os.path.join(TOOLS, "lib", n) for n in ("libmain.so", "libc.so", "libm.so")]
    args = ["-shared", "-soname=libgame.so", "-z", "max-page-size=16384", "-z", "now", "--build-id=none", "--no-undefined", "--gc-sections",
            "--strip-all", "-Bsymbolic", "-m", "aarch64linux", "-o", out, *sorted(objs), *libs]
    rsp = os.path.join(obj, "link.txt")   # (Windows: a command can't be that long)
    with open(rsp, "w", encoding="utf-8") as f: f.write("\n".join('"' + a.replace("\\", "/") + '"' for a in args))
    run([zig_, "ld.lld", "@" + rsp], env=env, cwd=obj)


def memory():
    """this machine's, in MB"""
    try: return os.sysconf("SC_PHYS_PAGES") * os.sysconf("SC_PAGE_SIZE") >> 20
    except (AttributeError, ValueError, OSError): pass
    try:
        import ctypes
        b = (ctypes.c_uint64 * 8)(); ctypes.cast(b, ctypes.POINTER(ctypes.c_uint32))[0] = 64   # (MEMORYSTATUSEX: its size, then the total)
        return b[1] >> 20 if ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(b)) else 8000
    except Exception: return 8000


def list_files(d):
    """code/files.txt, what the app checks the folder against: "size path" a line, after the version of the code's format"""
    abi = [l.split()[2] for l in open(os.path.join(TOOLS, "recompiler", "gamepack.h")) if l.startswith("#define RECOMP_PACK_ABI")][0]
    rows = []
    for r, _, names in os.walk(d):
        for f in names:
            p = os.path.join(r, f); rel = os.path.relpath(p, d).replace(os.sep, "/")
            if f.startswith("._") or f == ".DS_Store" or rel == "code/files.txt": continue
            rows.append(f"{os.path.getsize(p)} {rel}")
    with open(os.path.join(d, "code", "files.txt"), "w", encoding="utf-8", newline="\n") as f: f.write(f"abi {abi}\n" + "\n".join(sorted(rows, key=lambda s: s.split(" ", 1)[1])) + "\n")


def place_pc(src, recomp, dll, out):
    """the PC's game in out/LittleBigPlanet: the program (tools/pc), the game's folder in fs/app0 with its code; a game
    there already keeps its saves and settings (only the program and fs/app0 are replaced)"""
    dst = os.path.join(out, PC); os.makedirs(dst, exist_ok=True)
    for f in os.listdir(os.path.join(TOOLS, "pc")):
        if f.endswith(".lib"): continue   # (for linking only)
        p = os.path.join(TOOLS, "pc", f)
        if os.path.isdir(p): shutil.rmtree(os.path.join(dst, f), ignore_errors=True); shutil.copytree(p, os.path.join(dst, f))
        else: shutil.copyfile(p, os.path.join(dst, f))
    app0 = os.path.join(dst, "fs", "app0"); part = app0 + ".part"
    shutil.rmtree(part, ignore_errors=True); os.makedirs(os.path.dirname(app0), exist_ok=True)
    shutil.copytree(src, part, ignore=shutil.ignore_patterns("._*", ".DS_Store"))
    code = os.path.join(part, "code"); os.makedirs(code, exist_ok=True)
    shutil.copyfile(dll, os.path.join(code, "game.dll"))
    shutil.copyfile(os.path.join(recomp, "game.img"), os.path.join(code, "game.img"))
    for m in MODULES: shutil.copyfile(os.path.join(recomp, m + ".img"), os.path.join(code, "mod_" + m + ".img"))
    list_files(part)
    shutil.rmtree(app0, ignore_errors=True); os.rename(part, app0)
    if WIN:   # (a shortcut on the desktop and in the Start menu)
        exe = os.path.join(dst, "LittleBigPlanet.exe")
        ps = ("$s=New-Object -ComObject WScript.Shell; foreach($d in @([Environment]::GetFolderPath('Desktop'),[Environment]::GetFolderPath('Programs'))){"
              "$l=$s.CreateShortcut((Join-Path $d 'LittleBigPlanet.lnk')); $l.TargetPath=$env:LBP_EXE; $l.WorkingDirectory=$env:LBP_DIR; $l.Save()}")
        try: subprocess.run(["powershell", "-NoProfile", "-Command", ps], env={**os.environ, "LBP_EXE": exe, "LBP_DIR": dst}, capture_output=True, **QUIET)
        except OSError: pass   # (no PowerShell: the game is there all the same, only without the shortcuts)
    return dst


def convert(folder, out, work, check=False, target="thor"):
    os.makedirs(work, exist_ok=True)
    at(0, "open", "Checking what is here")
    if not os.path.isfile(os.path.join(TOOLS, "pipeline", "vitarecomp.py")): raise Problem("The tools folder is missing: use the converter from the releases page, or make it (docs/BUILD.md).")
    py = python(work)
    if not os.path.isfile(os.path.join(work, "done.open")): decrypter()
    library = os.path.join(work, "library"); W = os.path.join(library, "decrypted", TITLE); recomp = os.path.join(W, "recomp")
    env = {**os.environ, "ATIV_DUMP": library, "NATIV_LIBRARY": library, "PYTHONUTF8": "1", "PYTHONDONTWRITEBYTECODE": "1", "TARGET": "android",
           "PYTHONPATH": os.path.join(TOOLS, "decrypt")}
    tmp = os.path.join(work, "tmp"); os.makedirs(tmp, exist_ok=True)   # (the opened package goes through here: on this disk)
    env.update(TMPDIR=tmp, TMP=tmp, TEMP=tmp)
    vr = lambda *args: run([py, os.path.join(TOOLS, "pipeline", "vitarecomp.py"), *args], env=env, cwd=TOOLS)
    done = lambda n: os.path.join(work, "done." + n)
    def once(n, go):
        """a step that stays done if this is run again (it stopped, the Thor was turned off)"""
        if os.path.isfile(done(n)): return
        go(); open(done(n), "w").close()

    opened = os.path.isfile(done("open"))
    if not opened:
        got = find(folder, py, env)
        if not ANDROID:
            for k, (words, _) in NEED.items(): print(f"  {'found' if k in got else 'MISSING'}: {words}" + (f" - {os.path.basename(got[k])}" if k in got else ""))
        if len(got) < len(NEED): raise Problem(f"Put the missing files in {folder} and run this again.", "need", ", ".join(NEED[k][1] for k in NEED if k not in got))
        if shutil.disk_usage(work).free < 7e9: raise Problem("About 7 GB free is needed on this disk while it works.", "space", "7")
    if check: print("\nEverything is here."); return

    def firmware(): shutil.rmtree(os.path.join(library, "firmware"), ignore_errors=True); vr("firmware", got["firmware"])
    def game(): vr("add", got["game"], "--license", got["licence"], "--no-build")
    def update(): vr("add", got["update"], "--license", got["licence"], "--no-build")
    def layer():
        vr("import", TITLE)
        try: v = open(os.path.join(W, "version")).read().strip()
        except OSError: v = "unknown"
        if v != VERSION: raise Problem(f"This copy is version {v}, and the port plays {VERSION}: is the update the right one?", "need", "1.22 .pkg")
    if not opened:
        at(.01, "open", "Opening Sony's firmware"); once("firmware", firmware)
        at(.04, "open", "Opening the game"); once("game", game)
        at(.10, "open", "Opening its update"); once("update", update)
        at(.13, "open", "Putting the two together"); once("open", layer)
        if ANDROID and folder == os.path.join(os.path.dirname(work), "in"):   # (room: the app's own copy of the packages, opened by now)
            for k in ("game", "update", "firmware"): os.remove(got[k])
    at(.16, "read", "Reading the game's code"); once("read", lambda: vr("analyze", TITLE))
    at(.22, "read", "Translating it"); once("translate", lambda: vr("recompile", TITLE))

    z, lib = zig(py)
    cpus = os.cpu_count() or 4   # (a file takes some 600 MB to compile)
    jobs = int(os.environ.get("LBP_JOBS") or 0) or min(max(1, memory() // 1800), 6, max(2, cpus - 2) if ANDROID else cpus)
    last = [0]
    def tick(p):
        at(.34 + .6 * p, "build", "")
        if not ANDROID and (p - last[0] >= .05 or p >= 1): last[0] = p; print(f"       {p * 100:3.0f}% built", flush=True)
    made = []
    if target in ("pc", "both"):
        at(.34, "build", "Building it for this PC: this is the long part")
        dll = os.path.join(work, "game.dll"); build(recomp, os.path.join(work, "obj_pc"), dll, z, lib, jobs, tick, pc=True)
        if target == "both": at(.34, "build", "")
    if target in ("thor", "both"):
        at(.34, "build", "Building it for the Thor: this is the long part")
        so = os.path.join(work, "libgame.so"); build(recomp, os.path.join(work, "obj"), so, z, lib, jobs, tick)
    if target in ("pc", "both"):
        at(.95, "finish", "Putting the PC's game together")
        made.append(place_pc(os.path.join(W, "app0_patched"), recomp, dll, out))
        if target == "pc": at(1, "finish", ""); return made

    at(.95, "finish", "Putting the game's folder together")
    src = os.path.join(W, "app0_patched"); dst = os.path.join(out, TITLE if ANDROID else READY); part = dst + ".part"
    shutil.rmtree(part, ignore_errors=True); os.makedirs(out, exist_ok=True)
    if ANDROID: os.rename(src, part)   # (it goes to the app's own files: no second copy)
    else: shutil.copytree(src, part, ignore=shutil.ignore_patterns("._*", ".DS_Store"))
    code = os.path.join(part, "code"); os.makedirs(code, exist_ok=True)
    shutil.copyfile(so, os.path.join(code, "libgame.so"))
    shutil.copyfile(os.path.join(recomp, "game.img"), os.path.join(code, "game.img"))
    for m in MODULES: shutil.copyfile(os.path.join(recomp, m + ".img"), os.path.join(code, "mod_" + m + ".img"))
    list_files(part)
    shutil.rmtree(dst, ignore_errors=True); os.rename(part, dst)
    at(1, "finish", "")
    return made + [dst]


def main():
    global LIVE
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("folder"); a.add_argument("--out"); a.add_argument("--work"); a.add_argument("--check", action="store_true", help="only look whether everything is there")
    a.add_argument("--for", dest="target", choices=("thor", "pc", "both"), default="thor", help="the Thor's game (default), this PC's (Windows), or both")
    a = a.parse_args()
    folder = os.path.abspath(os.path.expanduser(a.folder.strip('"')))
    if not os.path.isdir(folder): raise Problem(f"No such folder: {folder}")
    if sys.version_info < (3, 11): raise Problem("Python 3.11 or newer is needed: get it from https://www.python.org/downloads/")
    out = os.path.abspath(os.path.expanduser(a.out)) if a.out else folder
    if LIVE and not a.check: threading.Thread(target=alive, daemon=True).start()
    if a.target != "thor" and not WIN and not os.environ.get("LBP_PC_ANYWHERE"): raise Problem("The PC's game is made on the Windows PC itself: run this converter there.")
    t = time.time(); made = convert(folder, out, os.path.abspath(a.work or os.path.join(ROOT, "work")), a.check, a.target)
    live, LIVE = LIVE, False
    if live: time.sleep(.3); builtins.print("\r" + " " * 60 + "\r", end="")
    if made and not ANDROID:
        pc = [d for d in made if os.path.basename(d) == PC]; thor = [d for d in made if d not in pc]
        print(f"\nDone in {(time.time() - t) / 60:.0f} minutes.")
        if pc: print(f"""
  On this PC: open LittleBigPlanet (on the desktop, or {os.path.join(pc[0], "LittleBigPlanet.exe")}).""")
        if thor: print(f"""
  On the Thor: {thor[0]}
    1. Copy this "{READY}" folder into the Thor's Download folder.
    2. Install LittleBigPlanet.apk on the Thor (from the releases page).
    3. Open the game there and choose that folder.""")
        print("""
These folders hold your game: keep them to yourself. The converter's own "work" folder can be deleted.""")
    if made and not ANDROID and sys.stdout.isatty():   # (shown to the player)
        try: subprocess.run(["explorer", "/select,", made[-1]] if WIN else ["open", "-R", made[-1]])
        except OSError: pass

if __name__ == "__main__":
    try: main()
    except Problem as e:
        if ANDROID: print(f"problem {e.code} {e.detail}", flush=True); sys.exit(1)
        LIVE = False; time.sleep(.3)
        sys.exit("\n" + str(e))
    except KeyboardInterrupt: sys.exit("\nStopped.")
    except Exception as e:
        if not ANDROID: raise
        import traceback; traceback.print_exc(); print(f"problem {'memory' if isinstance(e, MemoryError) else 'space' if getattr(e, 'errno', 0) == 28 else 'app'} {type(e).__name__}: {str(e)[:120]}", flush=True); sys.exit(1)
