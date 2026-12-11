/* LittleBigPlanet PS Vita (PCSF00021): its hooks, built into this game alone. The bottom screen's "Skip the talking" setting
 * (thor_skip): films end as they start and cutscenes are cancelled, through the game's own ways out of them. The addresses
 * are the 1.22 update's (pack.toml's HOOKS and IHOOKS for that version). */
#include "hooks.h"

#ifdef RECOMP_GAMEPACK   /* (the game's code is a library of its own: by address) */
#define GAME_FN(a) static void fn_##a(Cpu *c) { GuestFn f = recomp_lookup(0x##a##u); if (f) f(c); }
GAME_FN(813f1202) GAME_FN(81075f8a)
#else
void fn_813f1202(Cpu *c);   /* the cutscene camera's own cancel, what its skip button calls (r0 the camera manager) */
void fn_81075f8a(Cpu *c);   /* a cutscene level's "skip" (it asks first whether one is playing) */
#endif

static int skip_on(void) { return settings_int("thor_skip", 0); }
/* a guest function from inside a hook: the caller's registers come back as they were */
static void call_guest(Cpu *c, void (*f)(Cpu *), uint32_t r0) {
	Cpu k = *c; c->r[0] = r0; f(c);
	uint32_t stop = c->stop; *c = k; c->stop = stop;
}
/* films: fn_8101f266 draws a film's frame and asks the film's "has a button been pressed?" function. At 0x8101f38a, r0 is
 * that answer; yes fades the film out. Its caller's return address (pushed under eight VFP words and two of locals) tells a
 * film that fills the screen (fn_8101f6b8, fn_8101f8a0) from a screen standing in a level (fn_8137e716), which plays on. */
void recomp_ihook_lbp_film(Cpu *c, int reg) {
	{ extern void gfx_gpu_film_seen(void); gfx_gpu_film_seen(); }   /* (not a load screen) */
	(void)reg; uint32_t from = RD32(c->r[13] + 52) & ~1u;
	if ((from == 0x8101f76au || from == 0x8101f970u) && skip_on()) c->r[0] = 1;
}
/* cutscenes: fn_813f193e updates the cutscene camera and, every frame one is up, asks fn_81083b3a whether it may be skipped
 * (here, from 0x813f1d2c; r6 the manager, +4 its camera). Each is cancelled once, a third of a second in, so a level has set
 * itself up (cancelled over and over it only starts again). One that stays up has a speech bubble waiting for "Close": circle,
 * which does nothing else in a cutscene, pressed until it goes. */
void recomp_hook_lbp_cutscene(Cpu *c) {
	if ((c->r[14] & ~1u) != 0x813f1d30u || !skip_on()) return;
	static uint64_t last, seen; static uint32_t cam; static int done; uint64_t now = display_frames();
	uint32_t m = c->r[6], k = RD32(m + 4);
	if (k != cam || now > last + 5) { cam = k; seen = now; done = 0; }
	last = now;
	if (done && now > seen + 40 && now % 10 == 0) ctrl_hold(0x2000, now + 3);
	if (done || now < seen + 10) return;
	done = 1;
	fprintf(stderr, "    lbp: cutscene camera %#x skipped (frame %llu, +14 %u +10 %u)\n", k, (unsigned long long)now, RD32(m + 0x14), RD8(m + 0x10));
	call_guest(c, fn_813f1202, m);
	call_guest(c, fn_81075f8a, 0);
}
/* speech bubbles: fn_81066ee6 updates a list of what is drawn over the game (r0: 0xc0 bytes each, +0x608 how many; in each,
 * +0xc its kind, of a table at 0x818eccfc, +0x9c the frames it has been up). Kinds 1 and 2 are speech bubbles, the first in
 * the list the one whose "Close" is taken, after 15 frames: circle pressed for them. */
void recomp_hook_lbp_bubble(Cpu *c) {
	uint32_t m = c->r[0], n = RD32(m + 0x608), kind = n ? RD32(m + 0xc) : 0;
	if (n - 1 > 7 || kind < 0x818eccfcu) return;
	kind = (kind - 0x818eccfcu) / 96;
	{ static uint32_t was; if (kind != was) { was = kind; fprintf(stderr, "    lbp: overlay kind %u (of %u)\n", kind, n); } }
	if ((kind == 1 || kind == 2) && rdf(m + 0x9c) > 15 && skip_on()) { uint64_t now = display_frames(); if (now % 10 == 0) ctrl_hold(0x2000, now + 3); }
}
