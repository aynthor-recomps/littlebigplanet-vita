#!/usr/bin/env python3
"""Makes the downloads: the converter for Windows and for the Mac, and what the app needs to convert on the Thor itself.
None of the game's is in any of them.

  make_kit.py tools   NATIV OUT                the stages (Nativ's, with this port's patch: work/nativ) and what links the code
  make_kit.py mac     TOOLS OUT.zip
  make_kit.py windows TOOLS WHEELS PC OUT.zip  WHEELS: python-*-embed-amd64.zip, and the win_amd64 wheels of capstone,
                                               pycryptodome and ziglang (docs/BUILD.md). PC: the PC's program, no game in it
                                               (LittleBigPlanet.exe, its .lib, SDL3.dll, dzn/: tools/winhost.sh)
  make_kit.py android TOOLS PYTHON ZIG LIBCAPSTONE.so OUT   the app's EXTRA folder (android/make-apk.py). PYTHON: prefix/ of
                                               python.org's Python for Android; ZIG: zig for aarch64 Linux (the wheel's ziglang)
ANDROID_NDK_HOME for tools and android."""
import re, glob, os, shutil, subprocess, sys, tempfile, zipfile
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(HERE)
SKIP = shutil.ignore_patterns("__pycache__", "tests", ".DS_Store", "._*")
HEADERS = ("aarch64-linux-musl", "generic-musl", "aarch64-linux-any", "any-linux-any")


def clang(): return glob.glob(os.path.join(os.environ["ANDROID_NDK_HOME"], "toolchains", "llvm", "prebuilt", "*"))[0]


def tools(nativ, out):
    shutil.rmtree(out, ignore_errors=True)
    for d in ("decrypt", "pipeline", "recompiler", os.path.join("packs", "PCSF00021")):
        shutil.copytree(os.path.join(nativ, d), os.path.join(out, d), ignore=SKIP if d != "decrypt" else lambda p, names: SKIP(p, names) | {n for n in names if n == "vitadecrypt"})
    # (the decrypter itself has the console's keys in it: the converter gets it from Nativ's own repository)
    subprocess.run([sys.executable, os.path.join(HERE, "make_decrypt.py"), nativ, os.path.join(out, "decrypt.json")], check=True)
    for f in ("LICENSE", "LICENSE.txt", "COPYING"):
        if os.path.isfile(os.path.join(nativ, f)): shutil.copy(os.path.join(nativ, f), out)
    open(os.path.join(out, "version.txt"), "w").write("littlebigplanet-vita\n")
    # every hook the pack names has to be in the stand-in, or the game's code doesn't link (1.5: lbp_unlock was not)
    toml, host = open(os.path.join(nativ, "packs", "PCSF00021", "pack.toml")).read(), open(os.path.join(HERE, "host.c")).read()
    for kind, pre in (("HOOKS", "recomp_hook_"), ("IHOOKS", "recomp_ihook_")):
        for m in re.findall(r'^%s\s*=\s*"([^"]*)"' % kind, toml, re.M):
            for h in m.split():
                if "F(%s%s)" % (pre, h.split(":")[1]) not in host: sys.exit("host.c lacks %s%s" % (pre, h.split(":")[1]))
    lib = os.path.join(out, "lib"); os.makedirs(lib)
    for f in ("libc.so", "libm.so"): shutil.copy(os.path.join(clang(), "sysroot", "usr", "lib", "aarch64-linux-android", "28", f), lib)
    subprocess.run([os.path.join(clang(), "bin", "aarch64-linux-android28-clang"), "-shared", "-nostdlib", "-Wl,-soname,libmain.so", "-Wl,--build-id=none", "-s",
                    os.path.join(HERE, "host.c"), "-o", os.path.join(lib, "libmain.so")], check=True)


def base(tools_, d, *more):
    shutil.copytree(tools_, os.path.join(d, "tools"))
    os.makedirs(os.path.join(d, "converter"))
    for f in ("convert.py", *more): shutil.copy(os.path.join(HERE, f), os.path.join(d, "converter"))
    for f in ("LICENSE", "THIRD_PARTY.md"): shutil.copy(os.path.join(ROOT, f), d)


def pack(d, out):
    """the folder d as a zip, the Mac's way of marking programs kept"""
    if os.path.exists(out): os.remove(out)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for r, _, names in os.walk(d):
            for f in sorted(names):
                p = os.path.join(r, f); z.write(p, os.path.relpath(p, os.path.dirname(d)))
    print(out, os.path.getsize(out) >> 20, "MB")


def mac(tools_, out):
    with tempfile.TemporaryDirectory() as t:
        d = os.path.join(t, "LittleBigPlanet Converter"); base(tools_, d, "LittleBigPlanet Converter.command"); pack(d, out)


def zig_headers(zig, out):
    shutil.copytree(os.path.join(zig, "lib", "include"), os.path.join(out, "lib", "include"))
    for h in HEADERS:
        p = os.path.join(zig, "lib", "libc", "include", h)
        if os.path.isdir(p): shutil.copytree(p, os.path.join(out, "lib", "libc", "include", h))


def zig_windows(zig, out):
    """what zig cc needs to build for Windows: its headers, mingw-w64's C runtime sources and its own (compiler_rt, std)"""
    for d in ("include", "std", "c", "compiler_rt", "compiler", "libunwind", os.path.join("libc", "mingw"), os.path.join("libc", "include", "any-windows-any")):
        if os.path.isdir(os.path.join(zig, "lib", d)): shutil.copytree(os.path.join(zig, "lib", d), os.path.join(out, "lib", d), dirs_exist_ok=True)
    for f in glob.glob(os.path.join(zig, "lib", "*.zig")) + glob.glob(os.path.join(zig, "lib", "*.h")): shutil.copy(f, os.path.join(out, "lib"))


def windows(tools_, wheels, pc, out):
    for f in ("LittleBigPlanet.exe", "LittleBigPlanet.lib", "SDL3.dll"):
        if not os.path.isfile(os.path.join(pc, f)): sys.exit(f"the PC's program lacks {f}: {pc}")
    with tempfile.TemporaryDirectory() as t:
        d = os.path.join(t, "LittleBigPlanet Converter"); base(tools_, d, "LittleBigPlanet Converter.bat")
        shutil.copytree(pc, os.path.join(d, "tools", "pc"), ignore=SKIP)
        py = os.path.join(d, "python"); site = os.path.join(py, "Lib", "site-packages"); os.makedirs(site)
        one = lambda p: glob.glob(os.path.join(wheels, p))[0]
        zipfile.ZipFile(one("python-*-embed-amd64.zip")).extractall(py)
        for f in glob.glob(os.path.join(py, "*._pth")): os.remove(f)   # (with it, no script's own folder and no PYTHONPATH)
        for w in ("capstone-*.whl", "pycryptodome-*.whl"): zipfile.ZipFile(one(w)).extractall(site)
        for x in ("SelfTest",): shutil.rmtree(os.path.join(site, "Crypto", x), ignore_errors=True)
        z = os.path.join(t, "z"); zipfile.ZipFile(one("ziglang-*.whl")).extractall(z); z = os.path.join(z, "ziglang")
        zig_headers(z, os.path.join(d, "zig")); zig_windows(z, os.path.join(d, "zig"))
        for f in ("zig.exe", "LICENSE"): shutil.copy(os.path.join(z, f), os.path.join(d, "zig"))
        pack(d, out)


def android(tools_, py, zig, capstone, out):
    shutil.rmtree(out, ignore_errors=True); lib = os.path.join(out, "lib"); os.makedirs(lib); os.makedirs(os.path.join(out, "assets"))
    shutil.copytree(os.path.join(ROOT, "kit", "licenses"), os.path.join(out, "assets", "licenses"))
    for f in ("LICENSE", "THIRD_PARTY.md"): shutil.copy(os.path.join(ROOT, f), os.path.join(out, "assets", "licenses"))
    ver = os.path.basename(glob.glob(os.path.join(py, "include", "python3.*"))[0])
    for s in (os.path.join(py, "lib", f"lib{ver}.so"), os.path.join(py, "lib", "libcrypto_python.so"), capstone): shutil.copy(s, lib)
    shutil.copy(os.path.join(zig, "zig"), os.path.join(lib, "libzig.so"))
    subprocess.run([os.path.join(clang(), "bin", "aarch64-linux-android28-clang"), "-O2", "-s", "-I", os.path.join(py, "include", ver), os.path.join(HERE, "android", "py.c"),
                    "-o", os.path.join(lib, "libpy.so"), "-L", os.path.join(py, "lib"), "-l" + ver], check=True)
    with tempfile.TemporaryDirectory() as t:
        d = os.path.join(t, "kit"); base(tools_, d); zig_headers(zig, os.path.join(d, "zig"))
        std = os.path.join(d, "python", "lib", ver)
        shutil.copytree(os.path.join(py, "lib", ver), std, ignore=shutil.ignore_patterns("__pycache__", "test", "idlelib", "tkinter", "ensurepip", "turtledemo", "pydoc_data",
                        "unittest", "asyncio", "sqlite3", "curses", "dbm", "xmlrpc", "config-*", "_ssl*", "_hashlib*", "_sqlite3*", "_test*", "_ctypes_test*", "xx*"))
        site = os.path.join(std, "site-packages"); os.makedirs(site, exist_ok=True)
        shutil.copytree(os.path.join(HERE, "android", "Crypto"), os.path.join(site, "Crypto"), ignore=SKIP)
        w = os.path.join(t, "w")   # (capstone's Python side is the same everywhere: pip's, without its library)
        subprocess.run([sys.executable, "-m", "pip", "download", "-q", "--no-deps", "--only-binary", ":all:", "--platform", "win_amd64", "capstone==5.0.9", "-d", w], check=True)
        zipfile.ZipFile(glob.glob(os.path.join(w, "*.whl"))[0]).extractall(site)
        shutil.rmtree(os.path.join(site, "capstone", "lib"), ignore_errors=True); shutil.rmtree(os.path.join(site, "capstone", "include"), ignore_errors=True)
        with zipfile.ZipFile(os.path.join(out, "assets", "kit.zip"), "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
            for r, _, names in os.walk(d):
                for f in names: p = os.path.join(r, f); z.write(p, os.path.relpath(p, d))
    print(out)


if __name__ == "__main__": {"tools": tools, "mac": mac, "windows": windows, "android": android}[sys.argv[1]](*sys.argv[2:])
