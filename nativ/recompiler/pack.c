/* The game's code as a library of its own: what the app looks up in it (runtime/core/gamepack.c) */
#include "rt.h"
#include "gamepack.h"
#ifdef _WIN32
#define SHOWN __declspec(dllexport)
#else
#define SHOWN __attribute__((visibility("default")))
#endif
SHOWN const int recomp_pack_abi = RECOMP_PACK_ABI;
SHOWN GuestFn recomp_pack_lookup(uint32_t a) { return recomp_lookup(a); }
SHOWN const char *recomp_pack_import_name(uint32_t a) { return recomp_import_name(a); }
