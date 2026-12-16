/*
 * LittleBigPlanet PS Vita (PCSF00021): the Community's levels by file, on a computer -- what android/thor/Community.java
 * does on the Thor, for the menu (overlay.cpp's LBP menu), in the same .zip, so a level goes between a Thor, a PC and a Mac
 * either way. The levels are server.c's store in the save's folder: savedata0:.community/slots/<id>.xml (a level as the game
 * published it) and savedata0:.community/r/<sha1> (its pieces, each named by its own SHA-1).
 *
 * A level's .zip: slot.xml and r/<sha1> for every piece the level uses -- its root, icon and resources and what those use in
 * turn (a binary resource from revision 0x109 keeps a table of them: Community.java's closure). Written stored (no
 * compression: the pieces are compressed already), read stored or deflated (Java's ZipOutputStream deflates, with data
 * descriptors after each entry: the sizes are read from the central directory).
 */
#include <ctype.h>
#include <dirent.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
#include <zlib.h>
#include "sha1.h"

const char *host_path_str(const char *guest, char *buf, size_t n);

typedef struct { int id; char name[128], author[32]; long long time; } LbpLevel;

static const char *where(const char *rel, char *buf, size_t n) { char g[256]; snprintf(g, sizeof g, "savedata0:.community/%s", rel); return host_path_str(g, buf, n); }
static char *slurp(const char *path, size_t *n) {
	FILE *f = fopen(path, "rb"); if (!f) return 0;
	fseek(f, 0, SEEK_END); long l = ftell(f); fseek(f, 0, SEEK_SET);
	char *b = l >= 0 ? malloc((size_t)l + 1) : 0; if (!b) { fclose(f); return 0; }
	size_t got = fread(b, 1, (size_t)l, f); fclose(f); b[got] = 0; if (n) *n = got; return b;
}
/* the text of <t>...</t> (or <t attr...>), "" when there's none */
static void tag(const char *x, const char *t, char *out, size_t n) {
	out[0] = 0; char o[40]; snprintf(o, sizeof o, "<%s", t); const size_t tl = strlen(o);
	for (const char *p = strstr(x, o); p; p = strstr(p + 1, o)) {
		if (p[tl] != '>' && !isspace((unsigned char)p[tl])) continue;
		const char *s = strchr(p, '>'); if (!s) return; s++;
		char c[40]; snprintf(c, sizeof c, "</%s>", t); const char *e = strstr(s, c); if (!e) return;
		size_t k = (size_t)(e - s); if (k >= n) k = n - 1; memcpy(out, s, k); out[k] = 0; return;
	}
}
static void unescape(char *s) {
	static const struct { const char *e; char c; } E[] = {{"&lt;", '<'}, {"&gt;", '>'}, {"&quot;", '"'}, {"&apos;", '\''}, {"&amp;", '&'}};
	char *w = s;
	for (const char *r = s; *r; ) {
		int hit = 0;
		for (unsigned i = 0; i < sizeof E / sizeof *E; i++) { size_t l = strlen(E[i].e); if (!strncmp(r, E[i].e, l)) { *w++ = E[i].c; r += l; hit = 1; break; } }
		if (!hit) *w++ = *r++;
	}
	*w = 0;
}
static int by_time(const void *a, const void *b) { const LbpLevel *x = a, *y = b; return x->time < y->time ? 1 : x->time > y->time ? -1 : 0; }
/* the levels here, the newest first */
int lbp_levels(LbpLevel *out, int max) {
	char d[1024]; DIR *dir = opendir(where("slots", d, sizeof d)); if (!dir) return 0;
	int n = 0;
	for (struct dirent *e; (e = readdir(dir)) && n < max; ) {
		const size_t l = strlen(e->d_name); if (l < 5 || strcmp(e->d_name + l - 4, ".xml") || !isdigit((unsigned char)e->d_name[0])) continue;
		char p[1200]; snprintf(p, sizeof p, "%s/%s", d, e->d_name);
		char *x = slurp(p, 0); if (!x) continue;
		LbpLevel *v = &out[n]; memset(v, 0, sizeof *v); v->id = atoi(e->d_name);
		tag(x, "name", v->name, sizeof v->name); unescape(v->name); tag(x, "npHandle", v->author, sizeof v->author); unescape(v->author);
		char t[32]; tag(x, "firstPublished", t, sizeof t); v->time = atoll(t);
		if (!v->time) { struct stat st; if (!stat(p, &st)) v->time = (long long)st.st_mtime * 1000; }
		char root[64]; tag(x, "rootLevel", root, sizeof root);
		free(x); if (root[0]) n++;
	}
	closedir(dir);
	qsort(out, (size_t)n, sizeof *out, by_time);
	return n;
}

/* ---- the pieces a level uses */
typedef struct { char (*h)[41]; int n, cap; } Set;
static int set_add(Set *s, const char *h) {
	for (int i = 0; i < s->n; i++) if (!strcmp(s->h[i], h)) return 0;
	if (s->n == s->cap) { s->cap = s->cap ? s->cap * 2 : 64; s->h = realloc(s->h, (size_t)s->cap * sizeof *s->h); }
	snprintf(s->h[s->n++], 41, "%s", h); return 1;
}
static void pieces(const char *x, Set *s) {
	static const char *const tags[] = {"rootLevel", "icon", "resource"};
	for (int t = 0; t < 3; t++) {
		char o[24]; snprintf(o, sizeof o, "<%s", tags[t]); const size_t tl = strlen(o);
		for (const char *p = strstr(x, o); p; p = strstr(p + 1, o)) {
			if (p[tl] != '>' && !isspace((unsigned char)p[tl])) continue;
			const char *v = strchr(p, '>'); if (!v) break; v++; while (isspace((unsigned char)*v)) v++;
			char h[41]; int k = 0; while (k < 40 && isxdigit((unsigned char)v[k])) { h[k] = (char)tolower((unsigned char)v[k]); k++; }
			h[k] = 0; if (k == 40 && !isxdigit((unsigned char)v[40])) set_add(s, h);
		}
	}
}
static uint32_t be32(const uint8_t *p) { return (uint32_t)p[0] << 24 | (uint32_t)p[1] << 16 | (uint32_t)p[2] << 8 | p[3]; }
static void closure(Set *s) {
	for (int i = 0; i < s->n; i++) {
		char rel[64], p[1024]; snprintf(rel, sizeof rel, "r/%s", s->h[i]); size_t n = 0; uint8_t *b = (uint8_t *)slurp(where(rel, p, sizeof p), &n);
		if (!b) continue;
		if (n >= 12 && (b[3] == 'b' || b[3] == 'e') && be32(b + 4) >= 0x109) {
			uint32_t at = be32(b + 8);
			if (at > 0 && (size_t)at + 4 <= n) {
				const uint32_t cnt = be32(b + at); at += 4;
				for (uint32_t k = 0; k < cnt && at < n; k++) {
					const int flags = b[at++];
					if (flags & 2) at += 4;
					if (flags & 1) {
						if ((size_t)at + 20 > n) break;
						char h[41]; for (int j = 0; j < 20; j++) snprintf(h + 2 * j, 3, "%02x", b[at + j]); at += 20;
						set_add(s, h);
					}
					at += 4;
				}
			}
		}
		free(b);
	}
}

/* ---- a zip, stored */
typedef struct { char name[48]; uint32_t crc, size, off; } Entry;
static void le16(FILE *f, unsigned v) { fputc(v & 255, f); fputc(v >> 8 & 255, f); }
static void le32(FILE *f, uint32_t v) { le16(f, v & 0xffff); le16(f, v >> 16); }
static int zip_put(FILE *f, Entry *e, const char *name, const void *d, uint32_t n) {
	snprintf(e->name, sizeof e->name, "%s", name); e->crc = (uint32_t)crc32(0, d, n); e->size = n; e->off = (uint32_t)ftell(f);
	le32(f, 0x04034b50); le16(f, 10); le16(f, 0x800); le16(f, 0); le16(f, 0); le16(f, 0x21);   /* (version, UTF-8 names, stored, a 1980 date) */
	le32(f, e->crc); le32(f, n); le32(f, n); le16(f, (unsigned)strlen(e->name)); le16(f, 0); fputs(e->name, f);
	return fwrite(d, 1, n, f) == n;
}
static void zip_end(FILE *f, const Entry *e, int n) {
	const uint32_t cd = (uint32_t)ftell(f);
	for (int i = 0; i < n; i++) {
		le32(f, 0x02014b50); le16(f, 20); le16(f, 10); le16(f, 0x800); le16(f, 0); le16(f, 0); le16(f, 0x21);
		le32(f, e[i].crc); le32(f, e[i].size); le32(f, e[i].size); le16(f, (unsigned)strlen(e[i].name)); le16(f, 0); le16(f, 0); le16(f, 0); le16(f, 0); le32(f, 0); le32(f, e[i].off);
		fputs(e[i].name, f);
	}
	const uint32_t end = (uint32_t)ftell(f);
	le32(f, 0x06054b50); le16(f, 0); le16(f, 0); le16(f, (unsigned)n); le16(f, (unsigned)n); le32(f, end - cd); le32(f, cd); le16(f, 0);
}
/* level id into the file at path: 1 done, 0 not */
int lbp_export(int id, const char *path) {
	char rel[64], p[1024]; snprintf(rel, sizeof rel, "slots/%d.xml", id); size_t xn = 0; char *x = slurp(where(rel, p, sizeof p), &xn);
	if (!x) return 0;
	Set s = {0}; pieces(x, &s); closure(&s);
	char tmp[1100]; snprintf(tmp, sizeof tmp, "%s.part", path);
	FILE *f = fopen(tmp, "wb"); if (!f) { free(x); free(s.h); return 0; }
	Entry *e = calloc((size_t)s.n + 1, sizeof *e); int n = 0, ok = zip_put(f, &e[n++], "slot.xml", x, (uint32_t)xn);
	for (int i = 0; i < s.n && ok; i++) {
		char r2[64], q[1024]; snprintf(r2, sizeof r2, "r/%s", s.h[i]); size_t bn = 0; char *b = slurp(where(r2, q, sizeof q), &bn);
		if (!b) continue;   /* (a piece of the game's own: every copy has it) */
		ok = zip_put(f, &e[n++], r2, b, (uint32_t)bn); free(b);
	}
	if (ok) zip_end(f, e, n);
	ok = fclose(f) == 0 && ok;
	free(e); free(x); free(s.h);
	if (ok) { remove(path); ok = rename(tmp, path) == 0; }
	if (!ok) remove(tmp);
	return ok;
}

/* ---- reading one: every entry through the central directory */
static uint16_t rd16(const uint8_t *p) { return (uint16_t)(p[0] | p[1] << 8); }
static uint32_t rd32(const uint8_t *p) { return (uint32_t)rd16(p) | (uint32_t)rd16(p + 2) << 16; }
static uint8_t *entry_data(const uint8_t *z, size_t zn, const uint8_t *c, uint32_t *out_n) {
	const uint16_t method = rd16(c + 10); const uint32_t csize = rd32(c + 20), usize = rd32(c + 24), off = rd32(c + 42);
	if ((size_t)off + 30 > zn || rd32(z + off) != 0x04034b50) return 0;
	const size_t data = (size_t)off + 30 + rd16(z + off + 26) + rd16(z + off + 28);
	if (data + csize > zn || usize > (256u << 20)) return 0;
	uint8_t *o = malloc(usize ? usize : 1); if (!o) return 0;
	if (method == 0 && csize == usize) memcpy(o, z + data, usize);
	else if (method == 8) {
		z_stream s; memset(&s, 0, sizeof s); if (inflateInit2(&s, -15) != Z_OK) { free(o); return 0; }
		s.next_in = (Bytef *)(z + data); s.avail_in = csize; s.next_out = o; s.avail_out = usize;
		const int r = inflate(&s, Z_FINISH); inflateEnd(&s);
		if (r != Z_STREAM_END || s.total_out != usize) { free(o); return 0; }
	} else { free(o); return 0; }
	*out_n = usize; return o;
}
static void replace_id(char **x, int id) {   /* <id>n</id> -> the new number */
	char *a = strstr(*x, "<id>"), *b = a ? strstr(a, "</id>") : 0; if (!a || !b) return;
	const size_t head = (size_t)(a - *x) + 4, tail = strlen(b); char num[16]; snprintf(num, sizeof num, "%d", id);
	char *y = malloc(head + strlen(num) + tail + 1); memcpy(y, *x, head); strcpy(y + head, num); strcpy(y + head + strlen(num), b);
	free(*x); *x = y;
}
/* the level in the file at path, here: 1 and its name, 0 the file isn't one, -1 it couldn't be read or written */
int lbp_import(const char *path, char *name, size_t name_n) {
	if (name_n) name[0] = 0;
	size_t zn = 0; uint8_t *z = (uint8_t *)slurp(path, &zn); if (!z) return -1;
	size_t eocd = 0; for (size_t i = zn >= 22 ? zn - 22 : 0; i + 22 <= zn; i--) { if (rd32(z + i) == 0x06054b50) { eocd = i + 1; break; } if (!i || zn - i > 70000) break; }
	if (!eocd) { free(z); return 0; }
	eocd--; const uint16_t cnt = rd16(z + eocd + 10); uint32_t cd = rd32(z + eocd + 16);
	char d[1024]; mkdir(where("", d, sizeof d), 0755); mkdir(where("r", d, sizeof d), 0755); mkdir(where("slots", d, sizeof d), 0755);
	char *x = 0;
	for (uint16_t k = 0; k < cnt && (size_t)cd + 46 <= zn && rd32(z + cd) == 0x02014b50; k++) {
		const uint8_t *c = z + cd; const uint16_t nl = rd16(c + 28); char en[96] = "";
		if ((size_t)cd + 46 + nl <= zn && nl < sizeof en) { memcpy(en, c + 46, nl); en[nl] = 0; }
		cd += 46 + nl + rd16(c + 30) + rd16(c + 32);
		uint32_t n = 0;
		if (!strcmp(en, "slot.xml")) { uint8_t *b = entry_data(z, zn, c, &n); if (b) { x = realloc(b, n + 1); x[n] = 0; } continue; }
		if (strncmp(en, "r/", 2) || strlen(en) != 42) continue;
		char h[41]; int good = 1; for (int j = 0; j < 40; j++) { if (!isxdigit((unsigned char)en[2 + j])) good = 0; h[j] = (char)tolower((unsigned char)en[2 + j]); } h[40] = 0;
		if (!good) continue;
		char rel[64], p[1024]; snprintf(rel, sizeof rel, "r/%s", h); where(rel, p, sizeof p);
		struct stat st; if (!stat(p, &st)) continue;   /* (here already) */
		uint8_t *b = entry_data(z, zn, c, &n); if (!b) continue;
		uint8_t dg[20]; char got[41]; sha1(b, n, dg);
		for (int j = 0; j < 20; j++) snprintf(got + 2 * j, 3, "%02x", dg[j]);
		if (!strcmp(got, h)) {   /* (a damaged piece is left out: the level then says what's missing) */
			char t[1100]; snprintf(t, sizeof t, "%s.part", p); FILE *f = fopen(t, "wb");
			if (f) { const int ok = fwrite(b, 1, n, f) == n; if (fclose(f) || !ok || rename(t, p)) remove(t); }
		}
		free(b);
	}
	free(z);
	char root[64] = ""; if (x) tag(x, "rootLevel", root, sizeof root);
	if (!root[0]) { free(x); return 0; }
	LbpLevel *all = calloc(512, sizeof *all); int id = 1; const int have = lbp_levels(all, 512);
	for (int i = 0; i < have; i++) if (all[i].id >= id) id = all[i].id + 1;
	free(all);
	replace_id(&x, id);
	char rel[64], p[1024], t[1100]; snprintf(rel, sizeof rel, "slots/%d.xml", id); where(rel, p, sizeof p); snprintf(t, sizeof t, "%s.part", p);
	FILE *f = fopen(t, "wb"); int ok = f && fwrite(x, 1, strlen(x), f) == strlen(x); if (f && fclose(f)) ok = 0;
	if (ok && rename(t, p)) ok = 0;
	if (!ok) { remove(t); free(x); return -1; }
	if (name_n) { tag(x, "name", name, name_n); unescape(name); }
	free(x); return 1;
}

/* handed to the menu (overlay.cpp's LittleBigPlanet menu) as the program starts */
void overlay_lbp_community(int (*levels)(LbpLevel *, int), int (*exp)(int, const char *), int (*imp)(const char *, char *, size_t));
__attribute__((constructor)) static void community_register(void) { overlay_lbp_community(lbp_levels, lbp_export, lbp_import); }
