#!/usr/bin/env python3
"""LittleBigPlanet Converter: makes the AYN Thor's game from the player's own copy, on their own computer.

    converter/convert.py <folder with your files> [--out <folder>] [--check]

The folder holds the game (.pkg), its 1.22 update (.pkg), their licence (work.bin or .rif) and Sony's firmware update
(PSVUPDAT.PUP). Out come the app (LittleBigPlanet.apk) and the game's files (PCSF00021), both for this player only.
Nothing is sent anywhere; the tools (Nativ, two Python packages) are the only downloads.
"""
import argparse, glob, os, shutil, subprocess, sys

HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(HERE)
TITLE = "PCSF00021"; VERSION = "1.22"
NATIV = "https://github.com/TheLostPantheon/nativ.git"
KIT = "https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest"


def die(msg): sys.exit("\n" + msg)


def step(n, msg): print(f"\n[{n}/7] {msg}", flush=True)


def run(argv, env=None, cwd=None):
    if subprocess.run([str(a) for a in argv], env=env, cwd=cwd).returncode:
        die("It stopped at the step above: the lines before this one say why.")


def newest(pattern):
    """the newest version that matches (27.2.1 after 9.0)"""
    key = lambda d: [int(x) for x in os.path.basename(d).replace("-", ".").split(".") if x.isdigit()]
    found = [d for d in glob.glob(pattern) if os.path.isdir(d)]
    return max(found, key=key) if found else None


def tools():
    """the Android tools and Java this needs, or what to do about the missing ones"""
    missing = []
    env = os.environ
    sdks = [env.get("ANDROID_HOME"), env.get("ANDROID_SDK_ROOT"), "~/Library/Android/sdk", "~/Android/Sdk",
            "/opt/homebrew/share/android-commandlinetools", "/usr/local/share/android-commandlinetools"]
    sdk = ndk = None
    for s in sdks:
        s = os.path.expanduser(s or "")
        if not s or not os.path.isdir(s): continue
        n = newest(os.path.join(s, "ndk", "27.*"))
        ok = n and newest(os.path.join(s, "build-tools", "*")) and newest(os.path.join(s, "platforms", "android-*"))
        if ok: sdk, ndk = s, n; break
    if not sdk:
        missing.append('the Android tools:\n      brew install --cask android-commandlinetools\n'
                       '      sdkmanager "ndk;27.2.12479018" "build-tools;35.0.0" "platforms;android-35"')
    java = None
    for j in (env.get("JAVA_HOME"), "/opt/homebrew/opt/openjdk@21", "/usr/local/opt/openjdk@21", *sorted(glob.glob("/usr/lib/jvm/*21*"))):
        if j and os.path.isfile(os.path.join(j, "bin", "javac")): java = j; break
    if not java: missing.append("Java 21:\n      brew install openjdk@21")
    if not shutil.which("git"): missing.append("git:\n      xcode-select --install")
    kit = os.path.join(ROOT, "kit")
    if not os.path.isfile(os.path.join(kit, "sdl3-android", "lib", "libSDL3.so")):
        missing.append(f"the kit folder: use LittleBigPlanet-Converter.zip from\n      {KIT}\n      (it has this converter and the kit)")
    if missing: die("Still needed on this computer:\n\n  - " + "\n  - ".join(missing) + "\n\nThen run this again.")
    return sdk, ndk, java, kit


def nativ(work):
    """Nativ as this port needs it: its own source at the version the port was made on, our changes over it"""
    d = os.path.join(work, "nativ"); base = open(os.path.join(ROOT, "patches", "BASE_COMMIT")).read().strip()
    if not os.path.isdir(os.path.join(d, ".git")):
        shutil.rmtree(d, ignore_errors=True)
        run(["git", "clone", "--quiet", NATIV, d])
    run(["git", "-C", d, "checkout", "--quiet", "--force", base])
    run(["git", "-C", d, "apply", "--whitespace=nowarn", os.path.join(ROOT, "patches", "nativ-thor.patch")])
    shutil.copytree(os.path.join(ROOT, "nativ"), d, dirs_exist_ok=True)
    py = os.path.join(d, ".venv", "bin", "python")
    if not os.path.isfile(py): run([sys.executable, "-m", "venv", os.path.join(d, ".venv")])
    run([py, "-m", "pip", "install", "--quiet", "--disable-pip-version-check", "-r", os.path.join(d, "requirements.txt")])
    return d, py


def find(folder, d, py):
    """the player's files: (game, update, licence, firmware)"""
    names = sorted(os.path.join(folder, f) for f in os.listdir(folder) if not f.startswith("."))
    got = {}
    env = {**os.environ, "PYTHONPATH": os.path.join(d, "decrypt")}
    for p in names:
        low = p.lower()
        if low.endswith(".pup"): got["firmware"] = p
        elif low.endswith(".rif") or os.path.basename(low) == "work.bin": got["licence"] = p
        elif low.endswith(".pkg"):
            r = subprocess.run([py, os.path.join(d, "pipeline", "packs.py"), "info", p], env=env, capture_output=True, text=True)
            w = r.stdout.split()
            if r.returncode or len(w) < 4: print(f"  skipped (not a Vita package): {os.path.basename(p)}"); continue
            if w[1] != TITLE: print(f"  skipped (another game, {w[1]}): {os.path.basename(p)}"); continue
            if w[0] == "update" and w[2].lstrip("0") != VERSION:
                print(f"  skipped (update {w[2]}, the port plays {VERSION}): {os.path.basename(p)}"); continue
            if w[0] in ("game", "update"): got[w[0]] = p
    need = {"game": "the game, European version (.pkg, PCSF00021)", "update": "its 1.22 update (.pkg)",
            "licence": "its licence (work.bin or .rif, from your own Vita)", "firmware": "Sony's firmware update (PSVUPDAT.PUP, 3.74)"}
    for k in need: print(f"  {'found' if k in got else 'MISSING'}: {need[k]}" + (f" - {os.path.basename(got[k])}" if k in got else ""))
    if len(got) < len(need): die(f"Put the missing files in {folder} and run this again.")
    return got


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("folder"); a.add_argument("--out"); a.add_argument("--check", action="store_true", help="only look whether everything is there")
    a = a.parse_args()
    folder = os.path.abspath(os.path.expanduser(a.folder))
    if not os.path.isdir(folder): die(f"No such folder: {folder}")
    if sys.version_info < (3, 11): die("Python 3.11 or newer is needed:\n  brew install python@3.12\nThen: python3.12 converter/convert.py ...")
    if sys.platform not in ("darwin", "linux"): die("The converter runs on a Mac (or Linux).")
    out = os.path.abspath(os.path.expanduser(a.out)) if a.out else os.path.join(folder, "LittleBigPlanet for the Thor")
    work = os.path.join(ROOT, "work"); os.makedirs(work, exist_ok=True)

    step(1, "Checking what is here")
    sdk, ndk, java, kit = tools()
    if shutil.disk_usage(work).free < 20e9: die("About 20 GB free is needed on this disk while it works.")
    d, py = nativ(work)
    files = find(folder, d, py)
    if a.check: print("\nEverything is here."); return

    lib = os.path.join(work, "library"); os.makedirs(lib, exist_ok=True)
    env = {**os.environ, "ATIV_DUMP": lib, "NATIV_LIBRARY": lib, "ANDROID_HOME": sdk, "ANDROID_SDK_ROOT": sdk,
           "ANDROID_NDK_HOME": ndk, "JAVA_HOME": java, "ATIV_ANDROID_TOOLCHAIN": os.path.join(kit, "sdl3-android"),
           "ATIV_ANDROID_FFMPEG": os.path.join(kit, "ffmpeg-android", "arm64"), "ATIV_ANDROID_SPIRV_OPT": os.path.join(kit, "spirv-opt-android"),
           "TARGET": "android"}
    vr = lambda *args: run([py, os.path.join(d, "pipeline", "vitarecomp.py"), *args], env=env, cwd=d)
    W = os.path.join(lib, "decrypted", TITLE)

    step(2, "Opening Sony's firmware (about a minute)")
    if not glob.glob(os.path.join(glob.escape(lib), "firmware", "*", "os0", "us", "libgxm_es4.suprx.elf")): vr("firmware", files["firmware"])
    step(3, "Opening the game and its update (a few minutes)")
    if not os.path.isdir(os.path.join(W, "app0")): vr("add", files["game"], "--license", files["licence"], "--no-build")
    if not os.path.isdir(os.path.join(W, "patch0")): vr("add", files["update"], "--license", files["licence"], "--no-build")
    vr("import", TITLE)
    try: v = open(os.path.join(W, "version")).read().strip()
    except OSError: v = "unknown"
    if v != VERSION: die(f"This copy is version {v}, and the port plays {VERSION}: is the update the right one?")
    step(4, "Reading the game's code (a minute)")
    vr("analyze", TITLE)
    step(5, "Translating it (a few minutes)")
    vr("recompile", TITLE)
    step(6, "Building it for the Thor (10 to 30 minutes)")
    vr("build", TITLE)
    step(7, "Making the app")
    # the app's signature, the same for every version made on this computer: else a new one can't go over the old
    here = os.path.join(d, "android", "debug.keystore"); kept = os.path.expanduser("~/.littlebigplanet-thor/app.keystore")
    if os.path.isfile(kept): shutil.copyfile(kept, here)
    run([py, os.path.join(d, "android", "make-apk.py"), TITLE], env=env, cwd=d)
    if not os.path.isfile(kept): os.makedirs(os.path.dirname(kept), exist_ok=True); shutil.copyfile(here, kept)
    os.makedirs(out, exist_ok=True)
    shutil.copyfile(os.path.join(d, "android", "build", TITLE + ".apk"), os.path.join(out, "LittleBigPlanet.apk"))
    shutil.rmtree(os.path.join(out, TITLE), ignore_errors=True)
    run([py, os.path.join(d, "android", "export-game.py"), TITLE, out], env=env, cwd=d)
    print(f"""
Done: {out}

  LittleBigPlanet.apk   install it on the Thor
  {TITLE}             copy this folder into the Thor's Download folder

Open the game on the Thor and pick that folder. Both hold your game: keep them to yourself.
To change or update it later, keep the folder {work}; else it can go.""")


if __name__ == "__main__":
    try: main()
    except KeyboardInterrupt: sys.exit("\nStopped.")
