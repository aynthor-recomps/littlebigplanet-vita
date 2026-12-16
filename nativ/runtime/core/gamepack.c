/* The game's code as a library of its own (-DRECOMP_GAMEPACK: the published app, which has none of the game's in it). The
 * converter makes it from the player's copy (docs/BUILD.md); RECOMP_GAME_PACK names the file. It finds what it needs of the
 * runtime here by name (libmain.so is in its list of libraries), and here the runtime finds the game's three tables. */
#ifdef RECOMP_GAMEPACK
#include <stdio.h>
#ifdef _WIN32
#include <windows.h>   /* (Windows: game.dll, linked against the .exe's import library: its exports are the runtime's names) */
static void *dlopen_(const char *p) { return (void *)LoadLibraryA(p); }
static void *dlsym_(void *h, const char *n) { return (void *)GetProcAddress((HMODULE)h, n); }
static const char *dlerror_(void) { static char b[64]; snprintf(b, sizeof b, "LoadLibrary error %lu", GetLastError()); return b; }
#define dlopen(p, f) dlopen_(p)
#define dlsym dlsym_
#define dlerror dlerror_
#else
#include <dlfcn.h>
#endif
#include <stdio.h>
#include <stdlib.h>
#include "rt.h"
#include "gamepack.h"

static GuestFn (*p_lookup)(uint32_t);
static const char *(*p_import_name)(uint32_t);

GuestFn recomp_lookup(uint32_t a) { return p_lookup(a); }
const char *recomp_import_name(uint32_t a) { return p_import_name(a); }

/* the exclusive monitor and the guest thread's TLS pointer, for the pack's code (rt.h RECOMP_PACK): a thread-local variable
 * isn't reached the same way by two compilers' libraries, a function is */
uint32_t *recomp_tls_excl_addr(void) { return &recomp_excl_addr; }
uint32_t *recomp_tls_excl_val(void) { return &recomp_excl_val; }
int *recomp_tls_excl_valid(void) { return &recomp_excl_valid; }
uint64_t *recomp_tls_excl_val64(void) { return &recomp_excl_val64; }
uint32_t *recomp_tls_tpidruro(void) { return &recomp_tpidruro; }

#ifndef __ANDROID__
#include <SDL3/SDL_messagebox.h>
/* a desktop program started with no converted game beside it: the player is told what to do, in the game's language
 * (overlay.cpp's LittleBigPlanet words: the setting, else the computer's own) */
const char *lbp_missing_text(void);
static void gamepack_missing(void) {
	fprintf(stderr, "game pack: told the player: %s\n", lbp_missing_text());
	SDL_ShowSimpleMessageBox(SDL_MESSAGEBOX_INFORMATION, "LittleBigPlanet", lbp_missing_text(), 0);
}
#endif
int gamepack_load(void) {   /* before anything asks for a guest function; 0 when there is none to play */
	const char *path = getenv("RECOMP_GAME_PACK");
	void *h = path ? dlopen(path, RTLD_NOW | RTLD_LOCAL) : 0;   /* (its constructors register the loaded modules: main.c) */
	if (!h) {
		fprintf(stderr, "game pack: %s\n", path ? dlerror() : "no RECOMP_GAME_PACK");
#ifndef __ANDROID__
		gamepack_missing();
#endif
		return 0;
	}
	const int *abi = dlsym(h, "recomp_pack_abi");
	p_lookup = (GuestFn (*)(uint32_t))dlsym(h, "recomp_pack_lookup"); p_import_name = (const char *(*)(uint32_t))dlsym(h, "recomp_pack_import_name");
	if (!abi || *abi != RECOMP_PACK_ABI || !p_lookup || !p_import_name) {
		fprintf(stderr, "game pack: made for another version of the app (%d, wanted %d)\n", abi ? *abi : -1, RECOMP_PACK_ABI);
#ifndef __ANDROID__
		gamepack_missing();   /* (an older conversion beside a newer program: the same answer, convert again) */
#endif
		return 0;
	}
	fprintf(stderr, "game pack: %s\n", path);
	return 1;
}
#endif
