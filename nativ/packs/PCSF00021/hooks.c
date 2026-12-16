/* LittleBigPlanet PS Vita (PCSF00021): its hooks, built into this game alone. The bottom screen's "Skip the talking" setting
 * (thor_skip): films end as they start and cutscenes are cancelled, through the game's own ways out of them. The addresses
 * are the 1.22 update's (pack.toml's HOOKS and IHOOKS for that version). */
#include "hooks.h"
#include <math.h>
#include <unistd.h>
void settings_set_int(const char *key, int v);
void settings_save(void);   /* (unlink: the teleport test's command file) */
int net_online(void);

#ifdef RECOMP_GAMEPACK   /* (the game's code is a library of its own: by address) */
#define GAME_FN(a) static void fn_##a(Cpu *c) { GuestFn f = recomp_lookup(0x##a##u); if (f) f(c); }
GAME_FN(813f1202) GAME_FN(81075f8a) GAME_FN(811603d2) GAME_FN(8118621a) GAME_FN(81428e6a) GAME_FN(81428f08) GAME_FN(810751e4)
#else
void fn_813f1202(Cpu *c);   /* the cutscene camera's own cancel, what its skip button calls (r0 the camera manager) */
void fn_81075f8a(Cpu *c);   /* a cutscene level's "skip" (it asks first whether one is playing) */
void fn_811603d2(Cpu *c);   /* where the game's player state is kept */
void fn_8118621a(Cpu *c);   /* the script's SetLevelUnlocked: (the game, &slot id) */
void fn_81428e6a(Cpu *c);   /* a Thing's world matrix (r0 the Thing) into d0-d7: the script's GetWorldPosition */
void fn_81428f08(Cpu *c);   /* a Thing moved to the world matrix in d0-d7 (r0 the Thing): the script's SetWorldPosition */
void fn_810751e4(Cpu *c);   /* a player number's Sackboy Thing (the script's GetYellowheadFromPlayerNumber), 0 for none */
#endif

const char *host_path_str(const char *p, char *buf, size_t n);   /* (io.c) */

static int skip_on(void) { return settings_int("thor_skip", 0); }
/* a guest function from inside a hook: the caller's registers come back as they were */
static void call_guest(Cpu *c, void (*f)(Cpu *), uint32_t r0) {
	Cpu k = *c; c->r[0] = r0; f(c);
	uint32_t stop = c->stop; *c = k; c->stop = stop;
}
/* "Unlock every level" (thor_unlock_all), for testing, and undone when it is turned off: each of the game's own levels the
 * player has not unlocked yet is unlocked the way its scripts do it (SetLevelUnlocked, fn_8118621a: the game, &level id).
 * What the player has of each level is a sorted array in the player state (fn_811603d2's): +0x230, count +0x234, 0xa8 bytes
 * each, the level's id (kind, number) at +0 and its flags at +0x52, 2 "unlocked"; the game's own levels are of kind 0. A
 * level the player has played has its record: +8 (a time) or +0x48 (counts) not 0.
 *
 * The levels it unlocked are kept in a list next to the save (savedata0:.thor_unlocked, a number a line). A level leaves the
 * list when the game unlocks it itself (fn_811a5ff0, each player's unlock, seen by the hook lbp_unlock: finishing the level
 * before it; a game converted before 1.5 lacks that hook, hence recompiler/gamepack.h's ABI 2) or once the player has played it. Off, each level still on the list is locked again (its flag cleared, the
 * player's state marked changed, +0x3f bit 0, as fn_811a5ff0 marks it, so the game saves it): the player's own progress,
 * the levels they unlocked and the ones they played, stays as it is. The list stays until the game unlocks those levels,
 * so a save not yet written when the game was closed is locked again at the next start. */
#define UNLOCK_MAX 1024
#define LBP_MOON_FLAGS 0x1ff8cu
static uint32_t ul_ids[UNLOCK_MAX]; static int ul_n = -1, ul_ours;
static const char *ul_path(char *buf, size_t n) { return host_path_str("savedata0:.thor_unlocked", buf, n); }
static void ul_load(void) {
	if (ul_n >= 0) return;
	ul_n = 0; char p[1024]; FILE *f = fopen(ul_path(p, sizeof p), "r"); unsigned v;
	if (f) { while (ul_n < UNLOCK_MAX && fscanf(f, "%u", &v) == 1) ul_ids[ul_n++] = v; fclose(f); }
}
static void ul_save(void) {   /* whole, or not at all */
	char p[1024], t[1040]; ul_path(p, sizeof p);
	if (!ul_n) { remove(p); return; }
	snprintf(t, sizeof t, "%s.tmp", p); FILE *f = fopen(t, "w"); if (!f) return;
	for (int i = 0; i < ul_n; i++) fprintf(f, "%u\n", ul_ids[i]);
	if (fclose(f) == 0) rename(t, p); else remove(t);
}
static int ul_find(uint32_t id) { for (int i = 0; i < ul_n; i++) if (ul_ids[i] == id) return i; return -1; }
static void ul_drop(int i) { ul_ids[i] = ul_ids[--ul_n]; }
/* fn_811a5ff0 (the player state, &level id): a level unlocked by the game itself is the player's */
void recomp_hook_lbp_unlock(Cpu *c) {
	if (ul_ours || !c->r[1] || RD32(c->r[1]) != 0) return;
	ul_load(); const int i = ul_find(RD32(c->r[1] + 4));
	if (i >= 0) { fprintf(stderr, "    lbp: level %u unlocked by the game: the player's\n", ul_ids[i]); ul_drop(i); ul_save(); }
}
static void unlock_levels(Cpu *c) {
	static uint64_t next; uint64_t now = display_frames();
	if (now < next) return;
	next = now + 60;
	ul_load();
	const int on = settings_int("thor_unlock_all", 0), moon = settings_int("thor_moon", 0), net = net_online();
	if (!on && !ul_n && !moon && !net && !getenv("RECOMP_LBP_DUMP")) return;
	Cpu k = *c; fn_811603d2(c); const uint32_t g = c->r[0]; { uint32_t stop = c->stop; *c = k; c->stop = stop; }
	const uint32_t me = g ? RD32(g) : 0, a = me ? RD32(me + 0x230) : 0, n = me ? RD32(me + 0x234) : 0, game = RD32(0x818ff2ecu);
	/* whether My Levels (the moon) is open -- ME 0x4 and COMMUNITY 0x8 -- for the bottom screen's Community tab, which says
	 * what to do first when there's nothing to export (settings thor_moon_open: 1 open, 0 shut; written when it changes) */
	{ static int said = -1; if (me) { const int open = (RD32(me + 0x344) & 0xc) == 0xc;
		if (open != said) { said = open; if (settings_int("thor_moon_open", -1) != open) { settings_set_int("thor_moon_open", open); settings_save(); } } } }
	/* The Community on this Thor (server.c) with the Community planet already open (COMMUNITY 0x8): NETWORK_PLAY 0x40 too,
	 * which a Vita got the first time it played online -- without it the moon's Publish stays greyed (IsPublishingDisabled,
	 * fn_81246a36 -> fn_812fe9cc) and a save that only ever played offline never gets it. Added, never taken away. */
	if (net && me && (RD32(me + 0x344) & 0x8) && !(RD32(me + 0x344) & 0x40)) {
		WR32(me + 0x344, RD32(me + 0x344) | 0x40); WR8(me + 0x3f, RD8(me + 0x3f) | 1);
		fprintf(stderr, "    lbp: network play opened (progression flags 0x%x)\n", RD32(me + 0x344));
	}
	/* "Unlock the Moon" (thor_moon), asked once and for good: the player's progression flags (Profile's
	 * ELBP2GameProgressionFlags, a mask at +0x344 of the player state, set the way fn_811902c2 sets them: the state marked
	 * changed, +0x3f bit 0, so the game saves it) get the ones the story would give: ME 0x4 and COMMUNITY 0x8 -- the Pod
	 * shows My Levels (the moon) only with both -- and the Popit's, 0x80 to 0x10000 (the create tools among them). Only
	 * added, never taken away; the network ones (stream, store, network play) stay as they are. */
	if (moon && me && (RD32(me + 0x344) & LBP_MOON_FLAGS) != LBP_MOON_FLAGS) {
		WR32(me + 0x344, RD32(me + 0x344) | LBP_MOON_FLAGS); WR8(me + 0x3f, RD8(me + 0x3f) | 1);
		fprintf(stderr, "    lbp: the moon unlocked (progression flags 0x%x)\n", RD32(me + 0x344));
	}
	if (!on && !ul_n && !getenv("RECOMP_LBP_DUMP")) return;
	if (!a || !n || n > 4096 || !game) return;
	{ static int dumped; if (!dumped && getenv("RECOMP_LBP_DUMP")) { dumped = 1;   /* test: each level record of the player */
		for (uint32_t i = 0; i < n; i++) { const uint32_t e = a + i * 0xa8; char hx[0xa8 * 2 + 1];
			for (int b = 0; b < 0xa8; b++) snprintf(hx + b * 2, 3, "%02x", RD8(e + b));
			fprintf(stderr, "    lbpdump %u: %s\n", i, hx); }
		fprintf(stderr, "    lbpdump me+0x00..0x60:"); for (int b = 0; b < 0x60; b += 4) fprintf(stderr, " %08x", RD32(me + b)); fprintf(stderr, "\n"); } }
	{ static int done; if (!done && getenv("RECOMP_LBP_COMPLETE")) { done = 1;   /* test: every story level finished once */
		uint32_t ts = 0, k = 0;
		for (uint32_t i = 0; i < n; i++) { const uint32_t e = a + i * 0xa8; if (RD32(e) == 0 && RD32(e + 8) > ts) ts = RD32(e + 8); }
		for (uint32_t i = 0; i < n; i++) { const uint32_t e = a + i * 0xa8; if (RD32(e) != 0 || !RD32(e + 4)) continue;
			if (!RD32(e + 8)) { WR32(e + 8, ts); WR32(e + 12, 0); }
			if (!RD16(e + 0x48)) WR16(e + 0x48, 1);
			if (!RD16(e + 0x4a)) WR16(e + 0x4a, 1);
			if (!RD16(e + 0x4e)) { WR16(e + 0x4e, 1); k++; } }
		WR8(me + 0x3f, RD8(me + 0x3f) | 1);
		fprintf(stderr, "    lbp: %u story levels marked finished\n", k); } }
	{ static int shown; if (!shown && getenv("RECOMP_LBP_DUMP")) { shown = 1;
		fprintf(stderr, "    lbp: player 0x%x +0x3d %u +0x58c %u +0x334 %u +0x220 0x%x\n", me, RD8(me + 0x3d), RD8(me + 0x58c), RD32(me + 0x334), RD32(me + 0x220));
		fprintf(stderr, "    lbp: progression flags +0x344 = 0x%x\n", RD32(me + 0x344));
		const char *fl = getenv("RECOMP_LBP_FLAGS"); if (fl) { WR32(me + 0x344, *fl == '=' ? (uint32_t)strtoul(fl + 1, 0, 16) : RD32(me + 0x344) | (uint32_t)strtoul(fl, 0, 16)); WR8(me + 0x3f, RD8(me + 0x3f) | 1);
			fprintf(stderr, "    lbp: progression flags now 0x%x\n", RD32(me + 0x344)); }
		const char *st = getenv("RECOMP_LBP_STAGE"); if (st) { WR32(me + 0x334, (uint32_t)atoi(st)); WR8(me + 0x3f, RD8(me + 0x3f) | 1);
			fprintf(stderr, "    lbp: +0x334 set to %u\n", RD32(me + 0x334)); } } }
	int changed = 0; uint32_t unlocked = 0, locked = 0;
	for (uint32_t i = 0; i < n; i++) {
		const uint32_t e = a + i * 0xa8, id = RD32(e + 4);
		if (RD32(e) != 0 || !id) continue;
		const int at = ul_find(id), played = RD32(e + 8) || RD32(e + 0x48);
		if (at >= 0 && played) { fprintf(stderr, "    lbp: level %u played: the player's\n", id); ul_drop(at); changed = 1; continue; }
		if (on && !(RD16(e + 0x52) & 2)) {
			if (at < 0) { if (ul_n == UNLOCK_MAX) continue; ul_ids[ul_n++] = id; ul_save(); }   /* (listed before it is unlocked) */
			Cpu k2 = *c; const uint32_t sp = (c->r[13] - 64) & ~7u;
			WR32(sp, 0); WR32(sp + 4, id); c->r[13] = sp - 64; c->r[0] = game; c->r[1] = sp;
			ul_ours = 1; fn_8118621a(c); ul_ours = 0;
			const uint32_t stop = c->stop; *c = k2; c->stop = stop;
			unlocked++;
		} else if (!on && at >= 0 && (RD16(e + 0x52) & 2)) {
			WR16(e + 0x52, RD16(e + 0x52) & ~2u); WR8(me + 0x3f, RD8(me + 0x3f) | 1);
			locked++;
		}
	}
	if (changed) ul_save();
	if (unlocked || locked) fprintf(stderr, "    lbp: %u levels unlocked, %u locked again (%d on the list)\n", unlocked, locked, ul_n);
}
/* films: fn_8101f266 draws a film's frame and asks the film's "has a button been pressed?" function. At 0x8101f38a, r0 is
 * that answer; yes fades the film out. Its caller's return address (pushed under eight VFP words and two of locals) tells a
 * film that fills the screen (fn_8101f6b8, fn_8101f8a0) from a screen standing in a level (fn_8137e716), which plays on. */
/*
 * The game's intro ("Skip the game's intro", thor_skip_intro, off by default: the player turns it on): the film fn_8100667a plays once at boot
 * (fn_8101f6b8 called from 0x8100691e, film 0x136b84) and the same film fn_810058aa replays after 900 idle frames
 * (0x81005c98 / 0x81005cb6), told apart by fn_8101f6b8's own return address (its frame: 0x24 of locals over 7 pushed
 * registers, above fn_8101f266's 56 bytes). A boot film skipped is not counted as a film shown (gfx_gpu_film_seen), so the
 * boot's load picture runs on, unbroken, into the first level's load: one loading, not two with black between. */
static int intro_on(void) { return settings_int("thor_skip_intro", 0); }
static void attract_sync(void) {   /* fn_810058aa's idle frames before the replay ([0x8187a2f8], 900; an unsigned compare) */
	static int ours; const int on = intro_on();
	if (on && RD32(0x8187a2f8u) != 0xffffffffu) { WR32(0x8187a2f8u, 0xffffffffu); ours = 1; }
	else if (!on && ours) { WR32(0x8187a2f8u, 0x384u); ours = 0; }
}
void recomp_ihook_lbp_film(Cpu *c, int reg) {
	(void)reg; const uint32_t sp = c->r[13], from = RD32(sp + 52) & ~1u;
	if (from == 0x8101f76au) {   /* fn_8101f6b8: a film over the whole screen, played to its end */
		const uint32_t by = RD32(sp + 116) & ~1u;
		const int intro = by == 0x81006922u || by == 0x81005c9cu || by == 0x81005cbau;
		if (intro) attract_sync();
		if (intro ? intro_on() : skip_on()) {
			static uint32_t said; if (said != by) { said = by; fprintf(stderr, "    lbp: film %#x skipped (from %#x)\n", RD32(sp + 76), by); }
			c->r[0] = 1;
			if (by == 0x81006922u) return;   /* (the boot's: inside the load picture around it) */
		}
	} else if (from == 0x8101f970u && skip_on()) c->r[0] = 1;
	{ extern void gfx_gpu_film_seen(void); gfx_gpu_film_seen(); }   /* (not a load screen) */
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
/*
 * R2 + the left stick on the Thor (window_thor_gravity): the world's gravity turned toward where the stick points, so what
 * rolls -- the eye in the "Rolar" mazes -- goes that way while the screen and the maze hold still (the Vita's pose is held
 * as it was at R2: window.c). The world (fn_81078c8c's walk) keeps its gravity at +0x1c (x) and +0x20 (y), read by the
 * physics where it is used; the game writes only y (a level's gravity setting: fn_810c89ac, fn_810cd77c). On R2 let go, or
 * a new world, it is put back: x as it was, y unless the game has set its own meanwhile. Once a frame (this hook runs once
 * for each of five lists a frame), eased over about a tenth of a second.
 */
static uint32_t lbp_world(void) {
	const uint32_t g = RD32(0x818ff2ecu); if (!g) return 0;
	const uint32_t p = RD32(g + 0x84); if (!p) return 0;
	const uint8_t k = RD8(p + 0x3d); if (k < 4 || k > 5) return 0;
	const uint32_t t = RD32(p + 0x58); if (!t) return 0;
	uint32_t w = 0;
	if (RD32(t + 0x14) >> 8 & 1) w = RD32(t + 0x38 + 4 * (RD32(t + 0x18) >> 2 & 3));
	else if (RD32(t + 0x10) >> 2 & 1) { const uint32_t q = RD32(t + 0x34); w = q ? RD32(q + 8) : 0; }
	if (!w) return 0;
	const uint32_t th = RD32(w + 8); if (!th || !(RD32(th + 0x10) >> 19 & 1)) return 0;
	const uint32_t q = RD32(th + 0x34); return q ? RD32(q + 0x4c) : 0;
}
static void lbp_gravity(void) {
	static uint64_t last; const uint64_t now = display_frames();
	if (now == last) return;
	const float dt = last && now - last < 10 ? (float)(now - last) / 30.0f : 1.0f / 30.0f; last = now;
	extern int window_thor_gravity(float d[2]);
	static uint32_t pw; static float g0x, g0y, m, gx, gy; static int on;
	float d[2]; const int want = window_thor_gravity(d);
	const uint32_t w = want || on ? lbp_world() : 0;
	if (on && (!want || w != pw)) {   /* put back */
		if (pw && w == pw) { wrf(pw + 0x1c, g0x); if (rdf(pw + 0x20) == gy) wrf(pw + 0x20, g0y); }
		fprintf(stderr, "    lbp: gravity back (%.2f %.2f)\n", g0x, g0y);
		on = 0;
	}
	if (!want || !w) return;
	if (!on) {
		pw = w; g0x = rdf(w + 0x1c); g0y = rdf(w + 0x20); m = sqrtf(g0x * g0x + g0y * g0y); gx = g0x; gy = g0y;
		if (!(m > 0.01f && m < 100)) return;
		on = 1; fprintf(stderr, "    lbp: gravity steered (world %#x, %.2f %.2f)\n", w, g0x, g0y);
	}
	{ static uint64_t said; if (now >= said + 15) { said = now;   /* (what the world holds now, before this frame's write: a writer of its own shows here) */
		fprintf(stderr, "    lbp: gravity held %.2f %.2f %.2f %.2f, was written %.2f %.2f, stick %.2f %.2f\n", rdf(w + 0x1c), rdf(w + 0x20), rdf(w + 0x24), rdf(w + 0x28), gx, gy, d[0], d[1]); } }
	/* the pull follows the stick: its direction and, by how far it is pushed, its strength (eased straight across, so a flip
	 * to the other side passes through no pull at all rather than swinging round); stick let go: as the level has it */
	static int rest = -1; if (rest < 0) { const char *r = getenv("RECOMP_R2_REST"); rest = r ? atoi(r) : 0; }
	const float n = sqrtf(d[0] * d[0] + d[1] * d[1]), k = n > 1 ? 1 / n : 1;
	const float tx = n > 0.05f ? m * d[0] * k : rest ? 0 : g0x, ty = n > 0.05f ? m * d[1] * k : rest ? 0 : g0y, e = 1.0f - expf(-dt / 0.06f);
	gx += (tx - gx) * e; gy += (ty - gy) * e;
	wrf(w + 0x1c, gx); wrf(w + 0x20, gy);
}

/*
 * Test only (RECOMP_LBP_TP=<command file>, nothing without it): Sackboy put anywhere, to cross a whole level without playing
 * it -- fps, sound and pictures checked everywhere. The file, read once a frame and then deleted, holds one command:
 *   where          the player's position to the log ("lbp: tp at x y z")
 *   go X Y         to that point (z, the layer, kept)        step DX DY   that far from where he is
 *   hold           kept where he is now, every frame (no falling: "step" then moves him like a flying camera)
 *   free           let go
 * The game's players: the game object (0x818ff2ec) +0x1d8, +0x1dc of them, 0x870 bytes each, the player number at +0xd4
 * (fn_8117dfdc); that number's Sackboy is the game's own GetYellowheadFromPlayerNumber (fn_810751e4). Its position: the game's own GetWorldPosition / SetWorldPosition (fn_81428e6a /
 * fn_81428f08: a 4x4 matrix in d0-d7, the translation in s12-s14).
 */
static uint32_t tp_thing(Cpu *c) {
	const uint32_t g = RD32(0x818ff2ecu); if (!g) return 0;
	const uint32_t rec = RD32(g + 0x1d8); if (!rec || !RD32(g + 0x1dc)) return 0;
	Cpu k = *c; c->r[0] = RD32(rec + 0xd4); fn_810751e4(c); const uint32_t t = c->r[0], stop = c->stop; *c = k; c->stop = stop;
	return t && RD32(t + 0x28) ? t : 0;   /* (a Thing with a position) */
}
static int tp_get(Cpu *c, uint32_t t, uint64_t m[8]) {
	Cpu k = *c; c->r[0] = t; fn_81428e6a(c); memcpy(m, c->vfp.d, 64); const uint32_t stop = c->stop; *c = k; c->stop = stop;
	return 1;
}
static void tp_set(Cpu *c, uint32_t t, const uint64_t m[8]) {
	Cpu k = *c; c->r[0] = t; memcpy(c->vfp.d, m, 64); fn_81428f08(c); const uint32_t stop = c->stop; *c = k; c->stop = stop;
}

static void lbp_teleport(Cpu *c) {
	static const char *file; static int init; if (!init) { init = 1; file = getenv("RECOMP_LBP_TP"); }
	if (!file) return;
	static uint64_t last; const uint64_t now = display_frames(); if (now == last) return; last = now;
	static int hold; static float hx, hy;
	char cmd[96] = {0}; FILE *f = fopen(file, "r");
	if (f) { if (!fgets(cmd, sizeof cmd, f)) cmd[0] = 0; fclose(f); unlink(file); }
	if (!cmd[0] && !hold) return;
	const uint32_t t = tp_thing(c);
	if (!t) { if (cmd[0]) fprintf(stderr, "    lbp: tp: no player in a level now (%s)\n", cmd); return; }
	uint64_t m[8]; tp_get(c, t, m); float *v = (float *)m;   /* v[12..14]: x y z */
	float a = 0, b = 0;
	if (!strncmp(cmd, "where", 5)) fprintf(stderr, "    lbp: tp at %.1f %.1f %.1f\n", v[12], v[13], v[14]);
	else if (sscanf(cmd, "go %f %f", &a, &b) == 2) { v[12] = a; v[13] = b; hx = a; hy = b; tp_set(c, t, m); fprintf(stderr, "    lbp: tp went to %.1f %.1f\n", a, b); }
	else if (sscanf(cmd, "step %f %f", &a, &b) == 2) { const float x = (hold ? hx : v[12]) + a, y = (hold ? hy : v[13]) + b; v[12] = hx = x; v[13] = hy = y; tp_set(c, t, m); fprintf(stderr, "    lbp: tp stepped to %.1f %.1f\n", x, y); }
	else if (!strncmp(cmd, "hold", 4)) { hold = 1; hx = v[12]; hy = v[13]; fprintf(stderr, "    lbp: tp holding at %.1f %.1f\n", hx, hy); }
	else if (!strncmp(cmd, "free", 4)) { hold = 0; fprintf(stderr, "    lbp: tp free\n"); }
	else if (cmd[0]) fprintf(stderr, "    lbp: tp: what is \"%s\"?\n", cmd);
	if (hold && !cmd[0]) { v[12] = hx; v[13] = hy; tp_set(c, t, m); }
}
/* where the player is, for the Thor's bottom screen: the game's own answers to its scripts' CurrentLevelIsOurPod
 * (fn_81075c9c) and GetPodComputerInUse (fn_813b7096) -- two bytes of the game object at 0x818ff2ec */
void window_thor_place_set(int p);
static void place_sync(void) {
	const uint32_t g = RD32(0x818ff2ecu);
	window_thor_place_set(!g ? 0 : RD8(g + 0x410) ? 2 : RD8(g + 0x3a9) ? 1 : 0);
}
/* Publishing (the moon -> "Publish"): before it shows the player's earth, the game's local slot search (request type 20)
 * waits until the PS Store has said which DLC level packs are owned. There is no store here (NpCommerce2 has no session),
 * so it waited out its own time limit, 3600 frames: two minutes of "LOADING" on the earth (2026-12-15). Its count is
 * moved to the end, the way the game gives up by itself, so the earth comes up at once. Nothing else changes */
static void lbp_publish_wait(void) {
	const uint32_t jm = RD32(0x8187ba60u); if (!jm) return;
	const uint32_t mgr = RD32(jm + 0x10); if (!mgr) return;
	if (RD32(mgr + 0x108) == 20 && RD32(mgr + 0x104) + 1 < 0xe10) WR32(mgr + 0x104, 0xe10 - 1);
}

/* Player names above the Sackboys (settings thor_names, on unless 0), while others play here: small and straight, as
 * the runtime's HUD draws labels (overlay_labels_set), the size by how far the Sackboy is from the camera. Each player
 * as the game knows it: its records (0x818ff2ec +0x1d8, +0x1dc of them, 0x870 bytes, the number at +0xd4), its Sackboy
 * (fn_810751e4), the point its own name goes at (fn_8142a106, the script's GetPlayerNamePos: a world vec4 in q0), its
 * name (fn_81075a76, GetPlayerDisplayname) and colour (fn_81075b24, GetMainPlayerColour: rgba in q0); the camera's
 * view-projection (0x81a7bab8: columns at +0x20 to +0x50) to the 960x544 screen, as the game's WorldToScreenSpace
 * (fn_8141797a) does. The game's own names (an arc, ~3 s after a quick tap of L) stay as they are. */
#ifdef RECOMP_GAMEPACK
GAME_FN(8142a106) GAME_FN(81075a76) GAME_FN(81075b24)
#else
void fn_8142a106(Cpu *c); void fn_81075a76(Cpu *c); void fn_81075b24(Cpu *c);
#endif
typedef struct { float x, y, size; uint32_t rgba; char text[24]; } OverlayLabel;
void overlay_labels_set(const OverlayLabel *l, int n);
void np_online_id(char out[17]);
static float rdflt(uint32_t a) { float v; memcpy(&v, G(a), 4); return v; }
static void lbp_names(Cpu *c) {
	static int shown; static uint64_t said;
	const uint32_t g = RD32(0x818ff2ecu); const uint32_t np = g ? RD32(g + 0x1dc) : 0, recs = g ? RD32(g + 0x1d8) : 0;
	const int want = settings_int("thor_names", 1) && recs && ((np > 1 && np <= 4) || (np == 1 && getenv("RECOMP_LBP_NAMES_SOLO")));
	if (!want) { if (shown) { overlay_labels_set(0, 0); shown = 0; } return; }
	const uint32_t cam = RD32(0x81a7bab8u); if (!cam) return;
	float m[16]; for (int i = 0; i < 16; i++) m[i] = rdflt(cam + 0x20 + i * 4);   /* (columns) */
	static char me[17]; if (!me[0]) np_online_id(me);   /* (our own Sackboy: no name over him) */
	OverlayLabel out[4]; int n = 0; const uint64_t now = display_frames(); const int log = getenv("RECOMP_LBP_TAGS_LOG") && now - said >= 60;
	for (uint32_t i = 0; i < np && n < 4; i++) {
		const uint32_t pn = RD32(recs + i * 0x870 + 0xd4);
		Cpu k = *c; uint32_t stop = c->stop;
		c->r[0] = pn; fn_810751e4(c); const uint32_t t = c->r[0];
		float pos[4] = {0}, col[4] = {1, 1, 1, 1}; uint32_t name = 0;
		if (t && RD32(t + 0x28)) {
			*c = k; c->stop = stop; c->r[0] = t; fn_8142a106(c); memcpy(pos, c->vfp.f, 16);
			*c = k; c->stop = stop; c->r[0] = pn; fn_81075a76(c); name = c->r[0];
			*c = k; c->stop = stop; c->r[0] = pn; fn_81075b24(c); memcpy(col, c->vfp.f, 16);
		}
		*c = k; c->stop = stop;
		if (!t || !name) continue;
		const float x = pos[0], y = pos[1], z = pos[2];
		const float cx = m[0] * x + m[4] * y + m[8] * z + m[12], cy = m[1] * x + m[5] * y + m[9] * z + m[13], cw = m[3] * x + m[7] * y + m[11] * z + m[15];
		if (log) fprintf(stderr, "    lbp names: player %u at %.0f %.0f %.0f, w %.1f\n", pn, x, y, z, cw);
		if (!(cw > 1e-3f)) continue;
		const float sx = (1 + cx / cw) * 0.5f * 960, sy = (1 - cy / cw) * 0.5f * 544;
		if (sx < -50 || sx > 1010 || sy < 0 || sy > 560) continue;
		float size = 12.f * 1100.f / cw; if (size < 8) size = 8; if (size > 15) size = 15;   /* (by the distance: ~10 points at the pod's, smaller far off, never big) */
		OverlayLabel *l = &out[n++]; memset(l, 0, sizeof *l);
		char nm[24]; int q = 0;   /* (the game's names are UTF-16: kept to ASCII, as the online names are) */
		for (int ch; q < 20 && (ch = RD16(name + q * 2)); q++) nm[q] = ch < 0x80 ? (char)ch : '?';
		nm[q] = 0; if (!strcmp(nm, me) && !getenv("RECOMP_LBP_NAMES_SOLO")) { n--; continue; }
		snprintf(l->text, sizeof l->text, "%s", strncmp(nm, "ntv_", 4) ? nm : nm + 4);
		l->x = sx; l->y = sy - size * 1.3f; l->size = size;   /* (clear of the head) */
		uint32_t rgba = 0xe6; for (int ch = 0; ch < 3; ch++) { float v = col[ch]; v = v < 0 ? 0 : v > 1 ? 1 : v; v = v + (1 - v) * 0.35f; rgba |= (uint32_t)(v * 255) << (24 - ch * 8); }
		l->rgba = rgba;
	}
	if (log) said = now;
	for (int a = 1; a < n; a++) for (int b = 0; b < a; b++)   /* side by side: the later one stacked above, not on top */
		if (fabsf(out[a].x - out[b].x) < (strlen(out[a].text) + strlen(out[b].text)) * out[a].size * 0.3f && fabsf(out[a].y - out[b].y) < out[a].size * 1.2f)
			out[a].y = out[b].y - out[a].size * 1.25f;
	overlay_labels_set(out, n); shown = 1;
}
void recomp_hook_lbp_bubble(Cpu *c) {
	lbp_publish_wait(); lbp_gravity(); attract_sync(); place_sync(); lbp_teleport(c); lbp_names(c);
	unlock_levels(c);
	uint32_t m = c->r[0], n = RD32(m + 0x608), kind = n ? RD32(m + 0xc) : 0;
	if (n - 1 > 7 || kind < 0x818eccfcu) return;
	kind = (kind - 0x818eccfcu) / 96;
	{ static uint32_t was; if (kind != was) { was = kind; fprintf(stderr, "    lbp: overlay kind %u (of %u)\n", kind, n); } }
	if ((kind == 1 || kind == 2) && rdf(m + 0x9c) > 15 && skip_on()) { uint64_t now = display_frames(); if (now % 10 == 0) ctrl_hold(0x2000, now + 3); }
}
