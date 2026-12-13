/*
 * LittleBigPlanet PS Vita (PCSF00021): its Community, offline. The game's server (lbpvita.online.scee.com, shut down by
 * Sony) answered inside the game's own process (runtime/net/http.c http_local_server), from the levels kept on this Thor:
 * the ones the player publishes from the moon and the ones imported from a file (android/thor/Community.java). Nothing
 * leaves the Thor: no other host is asked, and the online modes' peer finding stays off (RECOMP_ONLINE_OVERLAY=0).
 *
 * The store, in the save's folder (savedata0:.community/):
 *   r/<sha1>          every piece of every level (the level itself, its icon, its sounds, stickers, objects...), named
 *                     by its SHA-1, as the game uploads and downloads them
 *   slots/<id>.xml    a level as published: the game's own <slot> XML, with the id, author and dates this server gave it
 * RECOMP_LBP_SERVER_LOG=1: every request (and its body, savedata0:.community/dump/<n>.req) -- how the game's protocol is
 * checked.
 */
#include <ctype.h>
#include <pthread.h>
#include <dirent.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
#include "net.h"
#include "sha1.h"

void np_online_id(char out[17]);
const char *host_path_str(const char *guest, char *buf, size_t n);

/* ---- the store */
static const char *store(const char *rel, char *buf, size_t n) {
	char g[256]; snprintf(g, sizeof g, "savedata0:.community/%s", rel); return host_path_str(g, buf, n);
}
static void mkdirs(void) {
	static int made; if (made) return; made = 1;
	char p[1024]; mkdir(store("", p, sizeof p), 0755); mkdir(store("r", p, sizeof p), 0755); mkdir(store("slots", p, sizeof p), 0755);
	if (getenv("RECOMP_LBP_SERVER_LOG")) mkdir(store("dump", p, sizeof p), 0755);
}
static int is_hash(const char *h) { for (int i = 0; i < 40; i++) if (!isxdigit((unsigned char)h[i])) return 0; return 1; }
static char *slurp(const char *path, size_t *n) {
	FILE *f = fopen(path, "rb"); if (!f) return 0;
	fseek(f, 0, SEEK_END); long l = ftell(f); fseek(f, 0, SEEK_SET);
	char *b = l >= 0 ? malloc((size_t)l + 1) : 0; if (!b) { fclose(f); return 0; }
	size_t got = fread(b, 1, (size_t)l, f); fclose(f); b[got] = 0; if (n) *n = got; return b;
}
static int spit(const char *path, const void *d, size_t n) {   /* written whole, then renamed into place */
	char t[1100]; snprintf(t, sizeof t, "%s.part", path);
	FILE *f = fopen(t, "wb"); if (!f) return 0;
	const int ok = fwrite(d, 1, n, f) == n; fclose(f);
	if (!ok || rename(t, path)) { remove(t); return 0; }
	return 1;
}
static int have_resource(const char *h) { char rel[64], p[1024]; struct stat st; snprintf(rel, sizeof rel, "r/%.40s", h); return !stat(store(rel, p, sizeof p), &st); }

/* ---- replies */
typedef struct { char *p; size_t n, cap; } Out;
static void out_add(Out *o, const char *s, size_t n) {
	if (o->n + n + 1 > o->cap) { o->cap = (o->n + n + 1) * 2; o->p = realloc(o->p, o->cap); }
	memcpy(o->p + o->n, s, n); o->n += n; o->p[o->n] = 0;
}
static void outf(Out *o, const char *fmt, ...) {
	char b[4096]; va_list a; va_start(a, fmt); int n = vsnprintf(b, sizeof b, fmt, a); va_end(a);
	if (n > 0) out_add(o, b, (size_t)n < sizeof b ? (size_t)n : sizeof b - 1);
}
static int give(HttpLocalReply *r, int status, const char *ctype, Out *o) {
	r->status = status; r->ctype = ctype; r->body = o->p ? o->p : malloc(1); r->n = o->n; return r->body != 0;
}
static int give_text(HttpLocalReply *r, int status, const char *ctype, const char *s) { Out o = {0}; out_add(&o, s, strlen(s)); return give(r, status, ctype, &o); }

/* the text between <tag ...> and </tag> in x, from `from` on: its start (0 if none) and length */
static const char *between(const char *x, const char *tag, size_t *len) {
	char open[64], close[64]; snprintf(open, sizeof open, "<%s", tag); snprintf(close, sizeof close, "</%s>", tag);
	for (const char *p = x; (p = strstr(p, open)); p++) {
		const char after = p[strlen(open)]; if (after != '>' && after != ' ' && after != '/') continue;
		const char *gt = strchr(p, '>'); if (!gt) return 0;
		if (gt[-1] == '/') { *len = 0; return gt + 1; }
		const char *e = strstr(gt + 1, close); if (!e) return 0;
		*len = (size_t)(e - gt - 1); return gt + 1;
	}
	return 0;
}

static int lbp_server(const char *method, const char *path, const char *headers, const void *body, size_t blen, HttpLocalReply *r);
__attribute__((constructor)) static void lbp_server_register(void) {
	http_local_server("lbpvita.online.scee.com", lbp_server); http_local_server("lbpvita-beta.online.scee.com", lbp_server);
}

/* resources: GET /r/<sha1>, POST /upload/<sha1> (kept only if its bytes are what its name says) */
static int resource_get(const char *h, HttpLocalReply *r) {
	if (!is_hash(h)) return 0;
	char rel[64], p[1024]; snprintf(rel, sizeof rel, "r/%.40s", h);
	size_t n; char *b = slurp(store(rel, p, sizeof p), &n); if (!b) return 0;
	r->status = 200; r->ctype = "application/octet-stream"; r->body = b; r->n = n; return 1;
}
static int resource_put(const char *h, const void *body, size_t blen, HttpLocalReply *r) {
	if (!is_hash(h) || !body) return give_text(r, 400, "text/plain", "");
	uint8_t d[20]; char hex[41]; sha1(body, blen, d); for (int i = 0; i < 20; i++) snprintf(hex + 2 * i, 3, "%02x", d[i]);
	if (strncasecmp(hex, h, 40)) { fprintf(stderr, "    lbp server: upload %.40s: its bytes are %s, refused\n", h, hex); return give_text(r, 400, "text/plain", ""); }
	char rel[64], p[1024]; snprintf(rel, sizeof rel, "r/%s", hex);
	if (!have_resource(hex) && !spit(store(rel, p, sizeof p), body, blen)) return give_text(r, 500, "text/plain", "");
	return give_text(r, 200, "text/plain", "");
}

/* ---- the player: one, this Thor's (np.c's online id), with what the game keeps on the server about them (their
 * planets, icon, place on the earth, biography: profile.xml, as /updateUser last sent each) */
static void me(char out[17]) { np_online_id(out); }
static char *profile_get(const char *tag) {
	char p[1024]; char *x = slurp(store("profile.xml", p, sizeof p), 0); if (!x) return strdup("");
	size_t n; const char *v = between(x, tag, &n); char *r = v ? strndup(v, n) : strdup(""); free(x); return r;
}
static void profile_update(const char *body, size_t blen) {
	static const char *const tags[] = {"planets", "icon", "location", "biography", "yay2", "boo2", "meh2"};
	char *b = strndup(body ? body : "", blen); Out o = {0}; out_add(&o, "<profile>", 9);
	for (size_t i = 0; i < sizeof tags / sizeof *tags; i++) {
		size_t n; const char *v = between(b, tags[i], &n); char *keep = 0;
		if (!v) { keep = profile_get(tags[i]); v = keep; n = strlen(keep); }
		outf(&o, "<%s>", tags[i]); out_add(&o, v, n); outf(&o, "</%s>", tags[i]); free(keep);
	}
	out_add(&o, "</profile>", 10);
	char p[1024]; spit(store("profile.xml", p, sizeof p), o.p, o.n); free(o.p); free(b);
}

/* ---- the levels: slots/<id>.xml is the <slot> the game published, with this server's <id>, <npHandle> (its author),
 * <firstPublished> and <lastUpdated> put in; plays and hearts are lists beside it */
typedef struct { int id; char *x; long long first; } Slot;
static int slot_cmp_new(const void *a, const void *b) { const Slot *p = a, *q = b; return p->first < q->first ? 1 : p->first > q->first ? -1 : q->id - p->id; }
static char *field(const char *x, const char *tag) { size_t n; const char *v = between(x, tag, &n); return v ? strndup(v, n) : strdup(""); }
static int load_slots(Slot **out) {
	char p[1024]; DIR *d = opendir(store("slots", p, sizeof p)); int n = 0, cap = 0; *out = 0;
	if (!d) return 0;
	for (struct dirent *e; (e = readdir(d)); ) {
		const size_t l = strlen(e->d_name); if (l < 5 || strcmp(e->d_name + l - 4, ".xml")) continue;
		const int id = atoi(e->d_name); if (id <= 0) continue;
		char rel[64], q[1024]; snprintf(rel, sizeof rel, "slots/%d.xml", id);
		char *x = slurp(store(rel, q, sizeof q), 0); if (!x) continue;
		if (n == cap) { cap = cap ? cap * 2 : 16; *out = realloc(*out, (size_t)cap * sizeof **out); }
		char *f = field(x, "firstPublished"); (*out)[n++] = (Slot){ id, x, atoll(f) }; free(f);
	}
	closedir(d);
	qsort(*out, (size_t)n, sizeof **out, slot_cmp_new);
	return n;
}
static void free_slots(Slot *s, int n) { for (int i = 0; i < n; i++) free(s[i].x); free(s); }
/* a list of ids kept as a file (hearts, the queue), a number a line */
static int in_list(const char *name, int id) {
	char p[1024]; char *x = slurp(store(name, p, sizeof p), 0); if (!x) return 0;
	int hit = 0; for (char *t = strtok(x, "\n"); t && !hit; t = strtok(0, "\n")) hit = atoi(t) == id; free(x); return hit;
}
static void list_set(const char *name, int id, int on) {
	char p[1024]; char *x = slurp(store(name, p, sizeof p), 0); Out o = {0};
	if (x) for (char *t = strtok(x, "\n"); t; t = strtok(0, "\n")) if (atoi(t) > 0 && atoi(t) != id) outf(&o, "%d\n", atoi(t));
	if (on && id > 0) outf(&o, "%d\n", id);
	spit(store(name, p, sizeof p), o.p ? o.p : "", o.n); free(o.p); free(x);
}
static int count_of(int id, const char *what) {   /* slots/<id>.<what>: a number */
	char rel[64], p[1024]; snprintf(rel, sizeof rel, "slots/%d.%s", id, what);
	char *x = slurp(store(rel, p, sizeof p), 0); const int n = x ? atoi(x) : 0; free(x); return n;
}
static void count_add(int id, const char *what) {
	char rel[64], p[1024], b[32]; snprintf(rel, sizeof rel, "slots/%d.%s", id, what);
	const int n = snprintf(b, sizeof b, "%d", count_of(id, what) + 1); spit(store(rel, p, sizeof p), b, (size_t)n);
}
static long long resources_size(const char *x) {
	long long sum = 0; const char *p = x; size_t n;
	while ((p = between(p, "resource", &n))) {
		if (n >= 40 && is_hash(p)) { char rel[64], q[1024]; struct stat st; snprintf(rel, sizeof rel, "r/%.40s", p); if (!stat(store(rel, q, sizeof q), &st)) sum += st.st_size; }
		p += n;
	}
	return sum;
}
/* a level as the game reads it (its id first: LBP PSP crashes otherwise, and the Vita is its sibling) */
static void slot_xml(Out *o, const Slot *s, int full) {
	static const char *const copy[] = {"name", "icon", "rootLevel", "description", "location", "npHandle", "leveltype", "minPlayers", "maxPlayers",
		"initiallyLocked", "isSubLevel", "shareable", "moveRequired", "authorLabels"};
	outf(o, "<slot type=\"user\"><id>%d</id><isAdventurePlanet>false</isAdventurePlanet><game>1</game>", s->id);
	for (size_t i = 0; i < sizeof copy / sizeof *copy; i++) {
		size_t n; const char *v = between(s->x, copy[i], &n);
		if (!strcmp(copy[i], "npHandle")) { if (v) { out_add(o, "<npHandle>", 10); out_add(o, v, n); out_add(o, "</npHandle>", 11); } continue; }
		if (v) { outf(o, "<%s>", copy[i]); out_add(o, v, n); outf(o, "</%s>", copy[i]); }
		if (!strcmp(copy[i], "authorLabels") && v) { out_add(o, "<labels>", 8); out_add(o, v, n); out_add(o, "</labels>", 9); }
	}
	const int plays = count_of(s->id, "plays"), hearted = in_list("hearted.txt", s->id);
	outf(o, "<mmpick>false</mmpick><heartCount>%d</heartCount><playCount>%d</playCount><uniquePlayCount>%d</uniquePlayCount><lbp2PlayCount>%d</lbp2PlayCount>"
	        "<thumbsup>0</thumbsup><thumbsdown>0</thumbsdown><yourRating>0</yourRating><yourDPadRating>0</yourDPadRating><playerCount>0</playerCount>"
	        "<reviewsEnabled>true</reviewsEnabled><reviewCount>0</reviewCount><commentsEnabled>true</commentsEnabled><commentCount>0</commentCount>",
	     hearted, plays, plays ? 1 : 0, plays);
	if (!full) { out_add(o, "</slot>", 7); return; }
	char *f = field(s->x, "firstPublished"), *l = field(s->x, "lastUpdated");
	outf(o, "<firstPublished>%s</firstPublished><lastUpdated>%s</lastUpdated><completionCount>0</completionCount><photoCount>0</photoCount><authorPhotoCount>0</authorPhotoCount>", f, l);
	free(f); free(l);
	static const char *const extra[] = {"enforceMinMaxPlayers", "sameScreenGame", "customRewards", "backgroundGUID", "background", "vitaCrossControlRequired"};
	for (size_t i = 0; i < sizeof extra / sizeof *extra; i++) { size_t n; const char *v = between(s->x, extra[i], &n); if (v) { outf(o, "<%s>", extra[i]); out_add(o, v, n); outf(o, "</%s>", extra[i]); } }
	outf(o, "<sizeOfResources>%lld</sizeOfResources></slot>", resources_size(s->x));
}

/* ---- the query string */
static int qint(const char *path, const char *key, int def) {
	char k[40]; snprintf(k, sizeof k, "%s=", key);
	for (const char *p = path; (p = strstr(p, k)); p++) if (p[-1] == '?' || p[-1] == '&') return atoi(p + strlen(k));
	return def;
}
static void qstr(const char *path, const char *key, char *out, size_t n) {
	char k[40]; snprintf(k, sizeof k, "%s=", key); *out = 0;
	for (const char *p = path; (p = strstr(p, k)); p++) if (p[-1] == '?' || p[-1] == '&') {
		p += strlen(k); size_t i = 0;
		for (; *p && *p != '&' && i + 1 < n; p++) {
			if (*p == '+') out[i++] = ' ';
			else if (*p == '%' && isxdigit((unsigned char)p[1]) && isxdigit((unsigned char)p[2])) { char h[3] = {p[1], p[2], 0}; out[i++] = (char)strtol(h, 0, 16); p += 2; }
			else out[i++] = *p;
		}
		out[i] = 0; return;
	}
}

/* a page of levels: the ones `keep` says yes to (all when 0), wrapped in <root total hint_start> */
typedef int (*Keep)(const Slot *, const void *arg);
static int list_reply(HttpLocalReply *r, const char *path, const char *root, Keep keep, const void *arg, int full) {
	Slot *s; const int n = load_slots(&s);
	const int start = qint(path, "pageStart", 1) < 1 ? 1 : qint(path, "pageStart", 1), size = qint(path, "pageSize", 20) < 1 ? 20 : qint(path, "pageSize", 20);
	int total = 0; for (int i = 0; i < n; i++) if (!keep || keep(&s[i], arg)) total++;
	Out body = {0}; int shown = 0, seen = 0;
	for (int i = 0; i < n; i++) {
		if (keep && !keep(&s[i], arg)) continue;
		if (++seen < start || shown >= size) continue;
		slot_xml(&body, &s[i], full); shown++;
	}
	const int more = start - 1 + shown < total;
	Out o = {0}; outf(&o, "<%s total=\"%d\" hint_start=\"%d\">", root, total, more ? start + shown : 0);
	if (body.p) out_add(&o, body.p, body.n);
	outf(&o, "</%s>", root); free(body.p); free_slots(s, n);
	return give(r, 200, "text/xml", &o);
}
static int keep_by(const Slot *s, const void *who) { char *h = field(s->x, "npHandle"); const int k = !strcasecmp(h, who); free(h); return k; }
static int keep_listed(const Slot *s, const void *file) { return in_list(file, s->id); }
static int keep_search(const Slot *s, const void *q) {
	char *a = field(s->x, "name"), *b = field(s->x, "description"), *c = field(s->x, "npHandle"); int k = !*(const char *)q;
	for (char *t = a; !k && *t; t++) k = !strncasecmp(t, q, strlen(q));
	for (char *t = b; !k && *t; t++) k = !strncasecmp(t, q, strlen(q));
	for (char *t = c; !k && *t; t++) k = !strncasecmp(t, q, strlen(q));
	free(a); free(b); free(c); return k;
}
static int keep_none(const Slot *s, const void *a) { (void)s; (void)a; return 0; }

static int user_xml(Out *o) {
	char name[17]; me(name);
	char *planets = profile_get("planets"), *icon = profile_get("icon"), *loc = profile_get("location"), *bio = profile_get("biography");
	Slot *s; const int n = load_slots(&s); int mine = 0; for (int i = 0; i < n; i++) mine += keep_by(&s[i], name); free_slots(s, n);
	char hearts[16]; { char p[1024]; char *x = slurp(store("hearted.txt", p, sizeof p), 0); int c = 0; if (x) for (char *t = x; *t; t++) c += *t == '\n'; free(x); snprintf(hearts, sizeof hearts, "%d", c); }
	char queue[16]; { char p[1024]; char *x = slurp(store("queue.txt", p, sizeof p), 0); int c = 0; if (x) for (char *t = x; *t; t++) c += *t == '\n'; free(x); snprintf(queue, sizeof queue, "%d", c); }
	outf(o, "<user type=\"user\"><npHandle icon=\"%s\">%s</npHandle><game>3</game><biography>%s</biography><location>%s</location><planets>%s</planets>"
	        "<commentCount>0</commentCount><commentsEnabled>true</commentsEnabled><reviewCount>0</reviewCount><favouriteSlotCount>%s</favouriteSlotCount>"
	        "<favouriteUserCount>0</favouriteUserCount><lolcatftwCount>%s</lolcatftwCount><heartCount>0</heartCount><photosByMeCount>0</photosByMeCount><photosWithMeCount>0</photosWithMeCount>"
	        "<entitledSlots>9999</entitledSlots><freeSlots>9999</freeSlots><lbp1UsedSlots>0</lbp1UsedSlots>"
	        "<lbp2EntitledSlots>9999</lbp2EntitledSlots><lbp2UsedSlots>%d</lbp2UsedSlots><lbp2FreeSlots>%d</lbp2FreeSlots><pins></pins></user>",
	     icon, name, bio, *loc ? loc : "<x>0</x><y>0</y>", *planets ? planets : "0", hearts, queue, mine, 9999 - mine);
	free(planets); free(icon); free(loc); free(bio); return 1;
}

/* ---- publishing: the hashes a level names (its root, its icon, its resources) that aren't here yet */
static void missing(Out *o, const char *x, const char *open, const char *close) {
	out_add(o, open, strlen(open));
	static const char *const tags[] = {"rootLevel", "icon", "resource"};
	for (size_t t = 0; t < 3; t++) for (const char *p = x; ; ) {
		size_t n; const char *v = between(p, tags[t], &n); if (!v) break;
		if (n == 40 && is_hash(v) && !have_resource(v)) { out_add(o, "<resource>", 10); out_add(o, v, 40); out_add(o, "</resource>", 11); }
		p = v + n;
	}
	out_add(o, close, strlen(close));
}
/* the published <slot>, kept: this server's id (a new one, or the one being published again), the author, the dates */
static int publish(const char *body, size_t blen, HttpLocalReply *r) {
	char *x = strndup(body ? body : "", blen), name[17]; me(name);
	size_t n; const char *root = between(x, "rootLevel", &n);
	if (!root || n != 40 || !is_hash(root) || !have_resource(root)) { fprintf(stderr, "    lbp server: publish without its level here, refused\n"); free(x); return give_text(r, 400, "text/plain", ""); }
	Slot *s; const int k = load_slots(&s); int id = 0, next = 1; long long first = 0;
	char *want = field(x, "id");
	for (int i = 0; i < k; i++) {
		if (s[i].id >= next) next = s[i].id + 1;
		if (atoi(want) == s[i].id && keep_by(&s[i], name)) { id = s[i].id; first = s[i].first; }
	}
	free(want); free_slots(s, k);
	if (!id) id = next;
	const long long now = (long long)time(0) * 1000; if (!first) first = now;
	/* the game's own <slot>, its <id> and our fields taken out and put back first */
	Out o = {0}; outf(&o, "<slot type=\"user\"><id>%d</id><npHandle>%s</npHandle><firstPublished>%lld</firstPublished><lastUpdated>%lld</lastUpdated>", id, name, first, now);
	const char *in = strchr(x, '>'); in = in ? in + 1 : x;
	for (const char *p = in; *p; ) {
		static const char *const drop[] = {"id", "npHandle", "firstPublished", "lastUpdated"};
		int skipped = 0;
		for (size_t d = 0; d < 4 && !skipped; d++) {
			char open[32]; const int ol = snprintf(open, sizeof open, "<%s>", drop[d]);
			if (!strncmp(p, open, (size_t)ol)) { char close[32]; snprintf(close, sizeof close, "</%s>", drop[d]); const char *e = strstr(p, close); if (e) { p = e + strlen(close); skipped = 1; } }
		}
		if (!skipped) { if (!strncmp(p, "</slot>", 7)) break; out_add(&o, p, 1); p++; }
	}
	out_add(&o, "</slot>", 7);
	char rel[64], p[1024]; snprintf(rel, sizeof rel, "slots/%d.xml", id);
	const int ok = spit(store(rel, p, sizeof p), o.p, o.n);
	fprintf(stderr, "    lbp server: level %d published%s\n", id, ok ? "" : " -- but it couldn't be kept");
	Slot one = { id, o.p, first }; Out reply = {0}; slot_xml(&reply, &one, 1); free(o.p); free(x);
	return ok ? give(r, 200, "text/xml", &reply) : (free(reply.p), give_text(r, 500, "text/plain", ""));
}

static int stream_empty(HttpLocalReply *r) {
	const long long now = (long long)time(0) * 1000; Out o = {0};
	outf(&o, "<stream><start_timestamp>%lld</start_timestamp><end_timestamp>%lld</end_timestamp><groups></groups><users></users><slots></slots></stream>", now, now - 604800000ll);
	return give(r, 200, "text/xml", &o);
}

static pthread_mutex_t lbp_lock = PTHREAD_MUTEX_INITIALIZER;
static int serve(const char *method, const char *path, const void *body, size_t blen, HttpLocalReply *r);
static int lbp_server(const char *method, const char *path, const char *headers, const void *body, size_t blen, HttpLocalReply *r) {
	static int seq; mkdirs();
	if (getenv("RECOMP_LBP_SERVER_LOG")) {
		char rel[64], p[1024]; snprintf(rel, sizeof rel, "dump/%04d.req", ++seq);
		FILE *f = fopen(store(rel, p, sizeof p), "wb"); if (f) { fprintf(f, "%s %s\n%s\n", method, path, headers); if (body && blen) fwrite(body, 1, blen, f); fclose(f); }
	}
	const char *p = strstr(path, "_XML/"); p = p ? p + 4 : path;   /* (/LITTLEBIGPLANETPS3_XML/<what>) */
	pthread_mutex_lock(&lbp_lock);
	const int ok = serve(method, p, body, blen, r);
	pthread_mutex_unlock(&lbp_lock);
	if (getenv("RECOMP_LBP_SERVER_LOG")) fprintf(stderr, "    lbp server %d: %s %s (%zu bytes) -> %d, %zu bytes\n", seq, method, p, blen, ok ? r->status : 404, ok ? r->n : 0);
	return ok;
}
#define IS(s) (!strncmp(path, s, strlen(s)))
#define POST (!strcmp(method, "POST"))
static int serve(const char *method, const char *path, const void *body, size_t blen, HttpLocalReply *r) {
	char name[17]; me(name);
	/* signing in, and what the game asks for right after */
	if (IS("/login")) {
		char x[512]; const int k = snprintf(x, sizeof x, "<loginResult><authTicket>MM_AUTH=thor%s</authTicket><lbpEnvVer>Thor</lbpEnvVer>"
			"<titleStorageURL>http://lbpvita.online.scee.com:10060/LITTLEBIGPLANETPS3_XML</titleStorageURL></loginResult>", name);
		fprintf(stderr, "    lbp server: %s signed in to the Community on this Thor\n", name);
		Out o = {0}; out_add(&o, x, (size_t)k); return give(r, 200, "text/xml", &o);
	}
	if (IS("/eula") || IS("/announce") || IS("/notification") || IS("/farc_hashes") || IS("/promotions") || IS("/developer_videos")) return give_text(r, 200, "text/plain", "");
	if (IS("/network_settings.nws")) return give_text(r, 200, "text/plain",
		"AllowOnlineCreate true\nShowErrorNumbers true\nAllowModeratedLevels false\nAllowModeratedPoppetItems false\nShowLevelBoos true\n"
		"OverheatingThresholdDisallowMidgameJoin 2.0\nEnableCommunityDecorations true\nEnablePlayedFilter true\nEnableDiveIn false\nEnableHackChecks false\n"
		"DisableDLCPublishCheck true\nAlexDB false\n");
	if (IS("/t_conf") || IS("/telemetry.cfg")) return give_text(r, 200, "text/xml", "<t_enable>false</t_enable>");
	if (IS("/privacySettings")) return give_text(r, 200, "text/xml", "<privacySettings><levelVisibility>all</levelVisibility><profileVisibility>all</profileVisibility></privacySettings>");
	if (IS("/gameState")) return give_text(r, 200, "text/plain", "VALID");
	if (IS("/tags")) return give_text(r, 200, "text/plain", "TAG_Brilliant,TAG_Beautiful,TAG_Funky,TAG_Fun,TAG_Scary,TAG_Easy,TAG_Hard,TAG_Short,TAG_Long,TAG_Weird,TAG_Puzzler,TAG_Platformer");
	if (IS("/filter/batch")) return give_text(r, 200, "text/xml", "<textList allOk=\"true\"></textList>");
	if (IS("/filter")) { Out o = {0}; if (body && blen) out_add(&o, body, blen); return give(r, 200, "text/plain", &o); }
	if (IS("/showModeratedSlots")) return give_text(r, 200, "text/xml", "<SlotIds></SlotIds>");
	if (IS("/showModerated")) return give_text(r, 200, "text/xml", "<resources></resources>");
	if (IS("/playersInPodCount") || IS("/totalPlayerCount")) return give_text(r, 200, "text/plain", "1");
	if (IS("/planetStats")) {
		Slot *s; const int n = load_slots(&s); int top = 0; for (int i = 0; i < n; i++) if (s[i].id > top) top = s[i].id; free_slots(s, n);
		char b[160]; if (IS("/planetStats/highestSlotId")) snprintf(b, sizeof b, "%d", top); else if (IS("/planetStats/totalLevelCount")) snprintf(b, sizeof b, "%d", n);
		else snprintf(b, sizeof b, "<planetStats><totalSlotCount>%d</totalSlotCount><mmPicksCount>0</mmPicksCount></planetStats>", n);
		return give_text(r, 200, IS("/planetStats/") ? "text/plain" : "text/xml", b);
	}
	if (IS("/match")) return give_text(r, 200, "text/plain", "[{\"StatusCode\":200}]");
	/* the player */
	if (IS("/user/")) { char who[64]; snprintf(who, sizeof who, "%.*s", (int)strcspn(path + 6, "?"), path + 6); if (strcasecmp(who, name)) return 0; Out o = {0}; user_xml(&o); return give(r, 200, "text/xml", &o); }
	if (IS("/users")) { Out o = {0}; out_add(&o, "<users>", 7); char u[64]; qstr(path, "u", u, sizeof u); if (!strcasecmp(u, name) || strstr(path, name)) user_xml(&o); out_add(&o, "</users>", 8); return give(r, 200, "text/xml", &o); }
	if (IS("/updateUser")) { profile_update(body, blen); return give_text(r, 200, "text/plain", ""); }
	if (IS("/myFriends")) return give_text(r, 200, "text/xml", "<myFriends total=\"0\" hint_start=\"0\"></myFriends>");
	if (IS("/favouriteUsers/")) return give_text(r, 200, "text/xml", "<favouriteUsers total=\"0\" hint_start=\"0\"></favouriteUsers>");
	if (IS("/userComments/") || IS("/comments/")) return give_text(r, 200, "text/xml", "<comments></comments>");
	/* the levels */
	if (IS("/r/")) return resource_get(path + 3, r);
	if (IS("/upload/")) return resource_put(path + 8, body, blen, r);
	if (IS("/filterResources") || IS("/showNotUploaded")) { char *x = strndup(body ? body : "", blen); Out o = {0}; missing(&o, x, "<resources>", "</resources>"); free(x); return give(r, 200, "text/xml", &o); }
	if (IS("/startPublish")) { char *x = strndup(body ? body : "", blen); Out o = {0}; missing(&o, x, "<slot type=\"user\">", "</slot>"); free(x); return give(r, 200, "text/xml", &o); }
	if (IS("/publish")) return publish(body, blen, r);
	if (IS("/unpublish/")) {
		const int id = atoi(path + 11); Slot *s; const int n = load_slots(&s); int ok = 0;
		for (int i = 0; i < n; i++) if (s[i].id == id && keep_by(&s[i], name)) { char rel[64], p[1024]; snprintf(rel, sizeof rel, "slots/%d.xml", id); ok = !remove(store(rel, p, sizeof p)); }
		free_slots(s, n); return ok ? give_text(r, 200, "text/plain", "") : 0;
	}
	if (IS("/s/user/") || IS("/slotList")) {
		Slot *s; const int n = load_slots(&s); Out o = {0}; int hit = 0;
		if (IS("/s/user/")) { const int id = atoi(path + 8); for (int i = 0; i < n; i++) if (s[i].id == id) { slot_xml(&o, &s[i], 1); hit = 1; } }
		else { out_add(&o, "<slots total=\"0\" hint_start=\"0\">", 32); for (int i = 0; i < n; i++) { char k[24]; snprintf(k, sizeof k, "s=%d", s[i].id); const char *f = strstr(path, k); if (f && (f[-1] == '?' || f[-1] == '&') && !isdigit((unsigned char)f[strlen(k)])) slot_xml(&o, &s[i], 1); } out_add(&o, "</slots>", 8); hit = 1; }
		free_slots(s, n); if (!hit) { free(o.p); return 0; } return give(r, 200, "text/xml", &o);
	}
	if (IS("/slots/by")) { char u[64]; qstr(path, "u", u, sizeof u); if (!*u) snprintf(u, sizeof u, "%s", name); return list_reply(r, path, "slots", keep_by, u, 0); }
	if (IS("/slots/search")) { char q[128]; qstr(path, "query", q, sizeof q); if (!*q) qstr(path, "textFilter", q, sizeof q); return list_reply(r, path, "slots", keep_search, q, 0); }
	if (IS("/slots/lolcatftw/")) return list_reply(r, path, "slots", keep_listed, "queue.txt", 0);
	if (IS("/favouriteSlots/")) return list_reply(r, path, "favouriteSlots", keep_listed, "hearted.txt", 0);
	if (IS("/slots/developer") || IS("/slots/busiest") || IS("/slots/mmpicks") || IS("/slots/like/")) return list_reply(r, path, "slots", keep_none, 0, 0);
	if (IS("/slots")) return list_reply(r, path, "slots", 0, 0, 0);   /* (newest, cool, lucky dip, thumbs, hearted, plays, tag: every level here) */
	if (IS("/s/developer/")) {   /* a story level: nobody else's plays or hearts here */
		Out o = {0}; outf(&o, "<slot type=\"developer\"><id>%d</id><playerCount>0</playerCount><heartCount>0</heartCount><playCount>0</playCount>"
			"<thumbsup>0</thumbsup><thumbsdown>0</thumbsdown><commentCount>0</commentCount><photoCount>0</photoCount></slot>", atoi(path + 13));
		return give(r, 200, "text/xml", &o);
	}
	/* what's done to a level */
	if (IS("/favourite/slot/user/")) { list_set("hearted.txt", atoi(path + 21), 1); return give_text(r, 200, "text/plain", ""); }
	if (IS("/unfavourite/slot/user/")) { list_set("hearted.txt", atoi(path + 23), 0); return give_text(r, 200, "text/plain", ""); }
	if (IS("/lolcatftw/add/user/")) { list_set("queue.txt", atoi(path + 20), 1); return give_text(r, 200, "text/plain", ""); }
	if (IS("/lolcatftw/remove/user/")) { list_set("queue.txt", atoi(path + 23), 0); return give_text(r, 200, "text/plain", ""); }
	if (IS("/lolcatftw/clear")) { char p[1024]; remove(store("queue.txt", p, sizeof p)); return give_text(r, 200, "text/plain", ""); }
	if (IS("/play/user/")) { count_add(atoi(path + 11), "plays"); return give_text(r, 200, "text/plain", ""); }
	/* what this Thor has none of: activity, news, reviews, scores, photos */
	if (IS("/stream")) return stream_empty(r);
	if (IS("/news")) return give_text(r, 200, "text/xml", "<news></news>");
	if (IS("/reviewsFor/") || IS("/reviewsBy/")) return give_text(r, 200, "text/xml", "<reviews></reviews>");
	if (IS("/scoreboard/friends/")) return give_text(r, 200, "text/xml", "<scoreboardSegment></scoreboardSegment>");
	if (IS("/scoreboard/")) return give_text(r, 200, "text/xml", POST ? "<scoreboardSegment></scoreboardSegment>" : "<scoreboards></scoreboards>");
	if (IS("/topscores/") || IS("/friendscores/")) return give_text(r, 200, "text/xml", "<scores totalNumScores=\"0\" yourScore=\"-1\" yourRank=\"-1\"></scores>");
	if (IS("/photos/")) return give_text(r, 200, "text/xml", "<photos></photos>");
	if (POST) return give_text(r, 200, "text/plain", "");   /* (any other doing: npdata, goodbye, enterLevel, rate, grief...) */
	fprintf(stderr, "    lbp server: GET %s isn't served here: the game hears 404\n", path);
	return 0;
}
