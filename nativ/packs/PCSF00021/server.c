/*
 * LittleBigPlanet PS Vita (PCSF00021): its Community, offline. The game's server (lbpvita.online.scee.com, shut down by
 * Sony) answered inside the game's own process (runtime/net/http.c http_local_server), from the levels kept on this Thor:
 * the ones the player publishes from the moon and the ones imported from a file (android/thor/Community.java). Nothing
 * leaves the local network: no other host is asked, and the online modes' internet peer finding stays off
 * (RECOMP_ONLINE_OVERLAY=0, no DHT). Playing together: other Thors on the same Wi-Fi, their rooms heard here (below, /match).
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
#ifdef _WIN32
#include <winsock2.h>
#include <ws2tcpip.h>
#include <iphlpapi.h>   /* (each network's broadcast address: GetAdaptersAddresses, for getifaddrs) */
#include <unistd.h>
typedef int socklen_t;
#define close(s) closesocket(s)
#else
#include <arpa/inet.h>
#include <ifaddrs.h>
#include <net/if.h>
#include <netinet/in.h>
#include <sys/socket.h>
#include <unistd.h>
#endif
#include "net.h"
#include "sha1.h"
#include "online/overlay.h"
const char *settings_str(const char *key, const char *def, char *buf, int bufsize);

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
static int avatar_server(const char *method, const char *path, const char *headers, const void *body, size_t blen, HttpLocalReply *r);
__attribute__((constructor)) static void lbp_server_register(void) {
	http_local_server("lbpvita.online.scee.com", lbp_server); http_local_server("lbpvita-beta.online.scee.com", lbp_server);
	http_local_server("static-resource.np.community.playstation.net", avatar_server);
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
	Out o = {0}; outf(&o, "<%s total=\"%d\" hint_start=\"%d\">", root, total, more ? start + shown : start + size);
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
	     icon, name, bio, *loc ? loc : "<x>0</x><y>0</y>", planets, hearts, queue, mine, 9999 - mine);
	free(planets); free(icon); free(loc); free(bio); return 1;
}

static int lan_known(const char *who, char handle[64]);   /* a player heard of on the network this session: their name as they write it */
/* another player: the author of a level brought here from another Thor (the settings' Community tab, a .zip). Only a
 * name and their levels here; unknown, the game asked again for 30 s each time its earth or one of their levels opened */
static int author_xml(Out *o, const char *who) {
	char name[17]; me(name); if (!*who || !strcasecmp(who, name)) return user_xml(o);
	Slot *s; const int n = load_slots(&s); int theirs = 0; char handle[64] = "";
	for (int i = 0; i < n; i++) if (keep_by(&s[i], who)) { if (!theirs++) { char *h = field(s[i].x, "npHandle"); snprintf(handle, sizeof handle, "%s", h); free(h); } }
	free_slots(s, n);
	if (!theirs && !lan_known(who, handle)) return 0;   /* (someone met on the network: asked for when the two join; a 404 was asked again and again) */
	outf(o, "<user type=\"user\"><npHandle icon=\"\">%s</npHandle><game>3</game><biography></biography><location><x>0</x><y>0</y></location><planets></planets>"
	        "<commentCount>0</commentCount><commentsEnabled>false</commentsEnabled><reviewCount>0</reviewCount><favouriteSlotCount>0</favouriteSlotCount>"
	        "<favouriteUserCount>0</favouriteUserCount><lolcatftwCount>0</lolcatftwCount><heartCount>0</heartCount><photosByMeCount>0</photosByMeCount><photosWithMeCount>0</photosWithMeCount>"
	        "<entitledSlots>%d</entitledSlots><freeSlots>0</freeSlots><lbp1UsedSlots>0</lbp1UsedSlots>"
	        "<lbp2EntitledSlots>%d</lbp2EntitledSlots><lbp2UsedSlots>%d</lbp2UsedSlots><lbp2FreeSlots>0</lbp2FreeSlots><pins></pins></user>", handle, theirs, theirs, theirs);
	return 1;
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

/* ---- the player's picture: np.c gives every player PSN's default avatar's address; the game downloads it before it lets a
 * level be published (a request that never ends holds its whole request queue: the publishing earth loaded for ever,
 * 2026-12-15). Answered here with a picture of our own (a felt face, 128x128), never Sony's */
static const unsigned char avatar_png[] = {137,80,78,71,13,10,26,10,0,0,0,13,73,72,68,82,0,0,0,128,0,0,0,128,8,2,0,0,0,76,92,246,156,0,0,3,137,73,68,65,84,120,218,237,157,75,110,20,65,16,68,235,26,108,88,179,225,6,172,1,99,224,0,62,131,249,24,188,224,28,248,239,35,112,11,254,43,206,96,27,240,61,92,82,73,163,86,27,166,229,234,170,201,136,232,144,114,21,37,213,200,145,217,169,121,227,170,236,244,113,247,241,217,251,23,39,123,219,71,111,182,14,94,61,57,223,127,121,250,238,249,241,219,103,135,175,159,122,105,3,75,201,214,196,46,37,91,19,187,148,108,77,236,82,178,53,177,75,201,214,196,46,37,91,19,187,148,108,77,236,82,178,53,177,75,201,214,24,196,12,98,182,198,32,102,16,179,53,6,49,131,152,173,49,136,25,196,108,141,65,204,32,102,107,12,98,6,49,91,99,16,51,136,33,45,93,126,57,188,254,121,246,231,251,201,213,215,163,139,207,7,127,127,156,254,254,118,188,94,52,136,205,93,186,171,227,107,68,131,216,221,150,230,59,206,146,6,56,16,107,235,56,126,26,128,64,172,159,227,200,105,128,0,177,205,56,142,153,134,120,16,219,176,227,183,197,229,130,88,96,225,227,164,33,12,196,194,29,7,225,134,24,16,195,41,252,145,184,8,16,67,43,252,145,40,14,98,152,133,63,18,101,65,12,185,240,71,162,32,136,225,23,254,72,148,2,49,150,194,31,137,58,32,70,84,248,67,81,4,196,232,10,127,40,210,131,24,99,225,143,68,110,16,35,45,252,161,72,12,98,212,133,63,20,89,65,76,160,255,20,145,18,196,4,10,127,40,242,129,152,76,255,41,34,25,136,201,20,254,80,100,2,49,177,254,83,68,26,16,19,43,252,161,200,1,98,146,253,167,136,28,32,38,217,127,138,200,1,98,213,127,222,131,251,247,110,199,76,203,218,238,73,0,98,213,85,246,79,167,74,64,237,137,14,98,117,15,251,26,167,74,128,236,153,69,116,16,171,235,21,147,102,129,236,153,69,116,16,107,222,43,74,128,236,153,69,116,16,171,123,174,39,205,2,217,51,139,232,32,214,240,187,202,48,64,246,204,34,58,136,213,61,215,147,102,129,236,153,69,116,16,171,123,174,39,205,2,217,51,139,232,32,86,205,156,205,123,69,167,61,209,65,108,14,250,55,252,174,210,111,79,116,16,83,253,25,110,37,162,131,152,234,207,112,43,17,29,196,84,11,127,37,162,131,152,118,255,201,34,58,136,105,247,159,44,162,131,152,118,255,201,34,58,136,105,247,159,230,87,139,187,252,71,76,184,255,112,28,77,20,238,63,28,71,19,133,251,15,199,209,196,174,70,236,60,122,184,62,186,126,58,205,209,196,182,165,55,105,250,255,2,255,166,70,175,163,137,13,75,175,218,253,18,224,55,53,58,222,17,107,85,122,51,19,0,126,69,32,225,79,124,155,153,128,86,207,34,229,29,49,153,239,63,172,119,196,124,40,58,126,88,135,0,13,112,15,235,16,232,63,244,195,58,168,251,143,200,176,14,210,254,163,51,172,131,180,255,72,77,77,164,235,63,130,83,19,137,250,143,236,212,68,138,254,35,62,53,17,188,255,44,98,124,61,108,255,89,208,248,122,249,19,87,4,227,235,161,250,207,114,199,215,135,167,193,239,17,219,90,218,192,110,208,247,136,169,206,198,37,123,143,152,198,52,80,250,247,136,49,206,63,228,123,143,216,175,79,31,112,98,89,239,17,131,178,62,54,13,1,32,6,235,126,9,113,16,3,119,191,132,44,136,81,184,95,66,16,196,136,220,47,33,5,98,116,238,151,16,1,49,82,247,75,40,128,24,117,2,232,65,140,218,253,13,192,65,95,16,19,112,191,55,28,244,5,49,153,4,176,130,152,76,2,88,65,76,38,1,172,32,38,147,0,86,16,147,73,0,43,136,201,36,128,21,196,100,18,192,10,98,50,9,48,136,25,196,12,98,6,49,131,152,65,204,32,102,16,51,136,25,196,12,98,6,49,131,152,65,204,32,102,16,51,136,25,196,12,98,244,32,118,3,94,159,244,150,82,92,178,6,0,0,0,0,73,69,78,68,174,66,96,130};
static int avatar_server(const char *method, const char *path, const char *headers, const void *body, size_t blen, HttpLocalReply *r) {
	(void)method; (void)path; (void)headers; (void)body; (void)blen;
	Out o = {0}; out_add(&o, (const char *)avatar_png, sizeof avatar_png); return give(r, 200, "image/png", &o);
}

static pthread_mutex_t lbp_lock = PTHREAD_MUTEX_INITIALIZER;
static int serve(const char *method, const char *path, const void *body, size_t blen, HttpLocalReply *r);
/* ---- playing together, on one Wi-Fi or over the internet: /match. The game keeps the server told of its room (CreateRoom, UpdatePlayersInRoom,
 * UpdateMyPlayerData) and asks it for one to join (FindBestRoom, "Dive In"). Each copy says every 2 s, by UDP broadcast
 * on port 36583, who its player is and the room it hosts; FindBestRoom answers with a room heard of in the last 8 s (as
 * the community servers do: its players, the host first, then the one asking, and its level) and the game then reaches
 * the host's copy itself (NpSignaling, runtime/net/np.c, to the address heard here). Our own format, nothing of Sony's:
 *   "LBPR 1\n<player>\n<room state>\n<slot type> <slot id>\n<player>,<player>...\n<room code>\n" (no room: an empty
 * players line; the code: the player's own, settings lbp_room, "" for everyone -- Dive In only finds rooms of its code).
 * With the overlay on (runtime/net/online: every copy linked to the others, on the LAN by multicast, on the internet
 * through the DHT, sealed), the same message goes to each linked copy over its link instead, and the addresses heard are
 * the copies' virtual ones: NpSignaling and the game's own packets then travel the overlay too (np.c, net.c). */
enum { LAN_PORT = 36583, LAN_ROOMS = 32 };
typedef struct { char host[17]; char players[4][17]; char code[17]; int np, state, st, sid; uint32_t ip; time_t seen; } LanRoom;
static LanRoom mine, heard[LAN_ROOMS];
static pthread_mutex_t lan_lock = PTHREAD_MUTEX_INITIALIZER;
static int lan_sock = -1;
void np_sig_known_peer(const char *who, uint32_t ip);   /* (runtime/net/np.c) */
/* a JSON-ish field of the game's command: "Key":<value>, its value's start (or 0) */
static const char *mfield(const char *x, const char *key) { char k[40]; snprintf(k, sizeof k, "\"%s\":", key); const char *p = strstr(x, k); return p ? p + strlen(k) : 0; }
static int mstrings(const char *v, char out[][17], int max) {   /* ["a","b"] */
	int n = 0; if (!v || *v != '[') return 0;
	for (const char *p = v + 1; *p && *p != ']' && n < max; ) {
		const char *a = strchr(p, '"'); if (!a) break; const char *b = strchr(a + 1, '"'); if (!b) break;
		snprintf(out[n++], 17, "%.*s", (int)(b - a - 1), a + 1); p = b + 1; while (*p == ',' || *p == ' ') p++;
	}
	return n;
}
static int lan_overlay;   /* the overlay carries it (ov_on() when it started) */
static void room_code(char out[17]) {   /* the player's room code: letters and digits, upper case, at most 16 ("": everyone) */
	char b[64]; settings_str("lbp_room", "", b, sizeof b); int k = 0;
	for (const char *p = b; *p && k < 16; p++) if (isalnum((unsigned char)*p)) out[k++] = (char)toupper((unsigned char)*p);
	out[k] = 0;
}
static void lan_say(void) {   /* (lan_lock held) */
	if (lan_sock < 0 && !lan_overlay) return;
	char who[17]; me(who); char b[300]; int n = snprintf(b, sizeof b, "LBPR 1\n%s\n%d\n%d %d\n", who, mine.state, mine.st, mine.sid);
	for (int i = 0; i < mine.np && n < (int)sizeof b - 40; i++) n += snprintf(b + n, sizeof b - n, "%s%s", i ? "," : "", mine.players[i]);
	char code[17]; room_code(code); n += snprintf(b + n, sizeof b - n, "\n%s\n", code);
	if (lan_overlay) {   /* to every copy linked now */
		uint32_t v[64]; const int k = ov_linked_vips(v, 64);
		for (int i = 0; i < k; i++) ov_send_dgram(v[i], LAN_PORT, LAN_PORT, (const uint8_t *)b, (size_t)n);
		return;
	}
	struct sockaddr_in a; memset(&a, 0, sizeof a); a.sin_family = AF_INET; a.sin_port = htons(LAN_PORT);
	a.sin_addr.s_addr = htonl(INADDR_BROADCAST); sendto(lan_sock, (const char *)b, (int)n, 0, (struct sockaddr *)&a, sizeof a);
#ifdef _WIN32
	{   /* (and each network's own broadcast address: some Wi-Fi drops 255.255.255.255) -- address | ~mask of each one up */
		ULONG sz = 16384; IP_ADAPTER_ADDRESSES *ad = malloc(sz);
		if (ad && GetAdaptersAddresses(AF_INET, GAA_FLAG_SKIP_ANYCAST | GAA_FLAG_SKIP_MULTICAST | GAA_FLAG_SKIP_DNS_SERVER, 0, ad, &sz) == ERROR_BUFFER_OVERFLOW) { free(ad); ad = malloc(sz); }
		if (ad && GetAdaptersAddresses(AF_INET, GAA_FLAG_SKIP_ANYCAST | GAA_FLAG_SKIP_MULTICAST | GAA_FLAG_SKIP_DNS_SERVER, 0, ad, &sz) == NO_ERROR)
			for (IP_ADAPTER_ADDRESSES *f = ad; f; f = f->Next) if (f->OperStatus == IfOperStatusUp && f->IfType != IF_TYPE_SOFTWARE_LOOPBACK)
				for (IP_ADAPTER_UNICAST_ADDRESS *u = f->FirstUnicastAddress; u; u = u->Next) if (u->Address.lpSockaddr->sa_family == AF_INET && u->OnLinkPrefixLength < 32) {
					const uint32_t ip = ntohl(((struct sockaddr_in *)u->Address.lpSockaddr)->sin_addr.s_addr), mask = u->OnLinkPrefixLength ? 0xffffffffu << (32 - u->OnLinkPrefixLength) : 0;
					a.sin_addr.s_addr = htonl(ip | ~mask); sendto(lan_sock, (const char *)b, (int)n, 0, (struct sockaddr *)&a, sizeof a);
				}
		free(ad);
	}
#else
	struct ifaddrs *ifs = 0;   /* (and each network's own broadcast address: some Wi-Fi drops 255.255.255.255) */
	if (!getifaddrs(&ifs)) {
		for (struct ifaddrs *f = ifs; f; f = f->ifa_next) if (f->ifa_addr && f->ifa_addr->sa_family == AF_INET && (f->ifa_flags & IFF_BROADCAST) && !(f->ifa_flags & IFF_LOOPBACK) && f->ifa_broadaddr) {
			a.sin_addr = ((struct sockaddr_in *)f->ifa_broadaddr)->sin_addr; sendto(lan_sock, (const char *)b, (int)n, 0, (struct sockaddr *)&a, sizeof a);
		}
		freeifaddrs(ifs);
	}
#endif
	/* and straight to each copy heard of lately: Wi-Fi often loses broadcasts one way (a Mac heard nothing from a Thor
	 * that heard it, 2026-12-15), and one side hearing the other is then enough */
	const time_t now = time(0);
	for (int i = 0; i < LAN_ROOMS; i++) if (heard[i].seen && now - heard[i].seen < 30 && heard[i].ip) {
		a.sin_addr.s_addr = heard[i].ip; sendto(lan_sock, (const char *)b, (int)n, 0, (struct sockaddr *)&a, sizeof a);
	}
}
/* a room message from the copy at ip (a real address, or a virtual one on the overlay) */
static void lan_input(const uint8_t *data, size_t len, uint32_t ip) {
	char b[320]; const int n = len < sizeof b - 1 ? (int)len : (int)sizeof b - 1; memcpy(b, data, (size_t)n);
	struct sockaddr_in from; memset(&from, 0, sizeof from); from.sin_addr.s_addr = ip;
			char who[17]; me(who);
			if (n > 7 && !memcmp(b, "LBPR 1\n", 7)) {
				b[n] = 0; char *line[6] = {0}; int k = 0; for (char *p = b + 7; k < 6 && p; ) { line[k++] = p; p = strchr(p, '\n'); if (p) *p++ = 0; if (p && !*p) break; }
				if (k >= 4 && *line[0] && strncmp(line[0], who, 16)) {
					np_sig_known_peer(line[0], from.sin_addr.s_addr);
					pthread_mutex_lock(&lan_lock);
					int i; for (i = 0; i < LAN_ROOMS; i++) if (heard[i].seen && !strncmp(heard[i].host, line[0], 16)) break;
					if (i == LAN_ROOMS) { i = 0; for (int j = 1; j < LAN_ROOMS; j++) if (heard[j].seen < heard[i].seen) i = j; }
					LanRoom *h = &heard[i]; const int fresh = !h->seen || strncmp(h->host, line[0], 16); memset(h, 0, sizeof *h);
					snprintf(h->host, sizeof h->host, "%.16s", line[0]); h->state = atoi(line[1]); sscanf(line[2], "%d %d", &h->st, &h->sid); h->ip = from.sin_addr.s_addr; h->seen = time(0);
					for (char *p = line[3]; p && *p && h->np < 4; ) { char *e = strchr(p, ','); if (e) *e = 0; snprintf(h->players[h->np++], 17, "%.16s", p); p = e ? e + 1 : 0; }
					if (k >= 5 && line[4]) snprintf(h->code, sizeof h->code, "%.16s", line[4]);
					pthread_mutex_unlock(&lan_lock);
					if (fresh) { fprintf(stderr, "    lbp server: %s heard of %s (%s)%s%s%s\n", line[0], lan_overlay ? "over the overlay" : "on this network", inet_ntoa(from.sin_addr), h->np ? ", in a room" : "", *h->code ? ", room code " : "", h->code); pthread_mutex_lock(&lan_lock); lan_say(); pthread_mutex_unlock(&lan_lock); }   /* (it hears of this one at once) */
				}
			}
}
static void lan_ov_input(uint32_t src_vip, uint16_t src_port, uint16_t dst_port, const uint8_t *data, size_t n) { (void)src_port; (void)dst_port; lan_input(data, n, src_vip); }
static void *lan_main(void *arg) {
	(void)arg; uint8_t b[300]; time_t said = 0;
	for (;;) {
		if (lan_overlay) usleep(250000);
		else {
			struct timeval tv = {0, 250000}; fd_set fs; FD_ZERO(&fs); FD_SET(lan_sock, &fs);
			if (select(lan_sock + 1, &fs, 0, 0, &tv) > 0) {
				struct sockaddr_in from; socklen_t l = sizeof from;
				const int n = (int)recvfrom(lan_sock, (char *)b, sizeof b, 0, (struct sockaddr *)&from, &l);
				if (n > 0) lan_input(b, (size_t)n, from.sin_addr.s_addr);
			}
		}
		if (time(0) != said && time(0) % 2 == 0) { said = time(0); pthread_mutex_lock(&lan_lock); lan_say(); pthread_mutex_unlock(&lan_lock); }
	}
	return 0;
}
static void lan_start(void) {
	if (lan_sock >= 0 || lan_overlay || !net_online()) return;
	if (ov_on()) {   /* the overlay: rooms said to the linked copies, heard from them */
		lan_overlay = 1; ov_listen(LAN_PORT, lan_ov_input);
		pthread_t t; pthread_create(&t, 0, lan_main, 0); pthread_detach(t); return;
	}
	const int s = (int)socket(AF_INET, SOCK_DGRAM, 0); if (s < 0) return;
	int on = 1; setsockopt(s, SOL_SOCKET, SO_BROADCAST, (const char *)&on, sizeof on); setsockopt(s, SOL_SOCKET, SO_REUSEADDR, (const char *)&on, sizeof on);
	struct sockaddr_in a; memset(&a, 0, sizeof a); a.sin_family = AF_INET; a.sin_port = htons(LAN_PORT); a.sin_addr.s_addr = htonl(INADDR_ANY);
	if (bind(s, (struct sockaddr *)&a, sizeof a)) { fprintf(stderr, "    lbp server: port %d taken: no play on this network\n", LAN_PORT); close(s); return; }
	lan_sock = s; pthread_t t; pthread_create(&t, 0, lan_main, 0); pthread_detach(t);
}
static int match(const void *body, size_t blen, HttpLocalReply *r) {
	static const char ok[] = "[{\"StatusCode\":200}]";
	char *x = strndup(body ? body : "", blen); char who[17]; me(who);
	pthread_mutex_lock(&lan_lock); lan_start();
	if (getenv("RECOMP_LBP_SERVER_LOG")) fprintf(stderr, "    lbp server: match %s\n", x);
	const char *slot = mfield(x, "Slots"); if (!slot) slot = mfield(x, "Slot");
	int st = -1, sid = 0; if (slot) { const char *p = slot; while (*p == '[') p++; sscanf(p, "%d,%d", &st, &sid); }
	const char *rs = mfield(x, "RoomState");
	if (!strncmp(x, "[CreateRoom,", 12) || !strncmp(x, "[UpdatePlayersInRoom,", 21)) {
		char pl[4][17]; const int n = mstrings(mfield(x, "Players"), pl, 4);
		if (n) { mine.np = n; memcpy(mine.players, pl, sizeof pl); }
		if (x[1] == 'C') { if (st >= 0) { mine.st = st; mine.sid = sid; } if (rs) mine.state = atoi(rs); }
		lan_say();
	} else if (!strncmp(x, "[UpdateMyPlayerData,", 20)) {
		if (rs) mine.state = atoi(rs); if (st >= 0) { mine.st = st; mine.sid = sid; }
		if (!mine.np) { mine.np = 1; snprintf(mine.players[0], 17, "%s", who); }
	} else if (!strncmp(x, "[FindBestRoom,", 14)) {
		const time_t now = time(0); int best = -1, score = -1; char code[17]; room_code(code);
		for (int i = 0; i < LAN_ROOMS; i++) {
			const LanRoom *h = &heard[i];
			if (!h->seen || now - h->seen > 8 || !h->np || h->np >= 4 || strncmp(h->players[0], h->host, 16)) continue;   /* (its copy's own room) */
			int in = 0; for (int k = 0; k < h->np; k++) in |= !strncmp(h->players[k], who, 16);
			if (in || strncmp(h->code, code, 16)) continue;   /* (only rooms of the player's own code: "" everyone's) */
			if (rs && atoi(rs) == 1 && (!sid || h->sid != sid)) continue;   /* (state 1: a level about to be played, "others playing this level?": that level's rooms only. Dive In asks with 3, any room) */
			const int sc = (h->state == 1 || h->state == 4) * 2 + 1;
			if (sc > score) { score = sc; best = i; }
		}
		if (best >= 0) {
			const LanRoom *h = &heard[best]; Out o = {0};
			outf(&o, "[{\"StatusCode\":200},{\"Players\":[");
			for (int k = 0; k < h->np; k++) outf(&o, "{\"PlayerId\":\"%s\",\"matching_res\":0},", h->players[k]);
			outf(&o, "{\"PlayerId\":\"%s\",\"matching_res\":1}],\"Slots\":[[%d,%d]]}]", who, h->st ? h->st : 5, h->sid);   /* (5: the pod) */
			np_sig_known_peer(h->host, h->ip);
			fprintf(stderr, "    lbp server: Dive In: %s's room\n", h->host);
			pthread_mutex_unlock(&lan_lock); free(x); return give(r, 200, "text/plain", &o);
		}
		pthread_mutex_unlock(&lan_lock); free(x); return give_text(r, 404, "text/plain", "");
	}
	pthread_mutex_unlock(&lan_lock); free(x);
	return give_text(r, 200, "text/plain", ok);
}

static int lan_known(const char *who, char handle[64]) {
	int hit = 0; pthread_mutex_lock(&lan_lock);
	for (int i = 0; i < LAN_ROOMS && !hit; i++) if (heard[i].seen && !strcasecmp(heard[i].host, who)) { hit = 1; snprintf(handle, 64, "%s", heard[i].host); }
	pthread_mutex_unlock(&lan_lock); return hit;
}
static int lan_players(void) {   /* "N players online": this one and those heard of on the network in the last 8 s */
	int n = 1; const time_t now = time(0); pthread_mutex_lock(&lan_lock);
	for (int i = 0; i < LAN_ROOMS; i++) if (heard[i].seen && now - heard[i].seen <= 8) n++;
	pthread_mutex_unlock(&lan_lock); return n;
}

/* Dive In asks for a page of levels first (/slots/lbp2cool?...&players=<n>&move=<b>) and gives up on an empty one ("Could not
 * play any of these levels because they are all locked!") before it ever asks for a room: a player with no level in their
 * Community could not join a friend. With a friend's room to join and no level here, that one list gets a stand-in, so that
 * the game goes on to FindBestRoom. It is in no other list, and is never kept. */
enum { DIVE_ID = 2000000001 };
static int dive_room(void) {   /* a room FindBestRoom could answer with now */
	int hit = 0; const time_t now = time(0); char code[17]; room_code(code); pthread_mutex_lock(&lan_lock);
	for (int i = 0; i < LAN_ROOMS && !hit; i++) { const LanRoom *h = &heard[i]; hit = h->seen && now - h->seen <= 8 && h->np && h->np < 4 && !strncmp(h->players[0], h->host, 16) && !strncmp(h->code, code, 16); }
	pthread_mutex_unlock(&lan_lock); return hit;
}
static int dive_list(HttpLocalReply *r) {   /* 0: the usual answer */
	Slot *s; const int n = load_slots(&s); free_slots(s, n);
	if (n || !dive_room()) return 0;
	char name[17]; me(name); Out o = {0}, x = {0};
	outf(&x, "<slot type=\"user\"><name>Dive In</name><icon></icon><rootLevel>0000000000000000000000000000000000000000</rootLevel><description></description>"
		"<location><x>0</x><y>0</y></location><npHandle>%s</npHandle><leveltype></leveltype><minPlayers>1</minPlayers><maxPlayers>4</maxPlayers>"
		"<initiallyLocked>false</initiallyLocked><isSubLevel>false</isSubLevel><shareable>0</shareable><moveRequired>false</moveRequired></slot>", name);
	const Slot one = { DIVE_ID, x.p, 0 };
	outf(&o, "<slots total=\"1\" hint_start=\"2\">"); slot_xml(&o, &one, 0); outf(&o, "</slots>"); free(x.p);
	fprintf(stderr, "    lbp server: Dive In with no level in this Community: a stand-in, a friend's room is there\n");
	return give(r, 200, "text/xml", &o);
}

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
	if (IS("/playersInPodCount")) return give_text(r, 200, "text/plain", "1");
	if (IS("/totalPlayerCount")) { char b[16]; snprintf(b, sizeof b, "%d", lan_players()); return give_text(r, 200, "text/plain", b); }
	if (IS("/planetStats")) {
		Slot *s; const int n = load_slots(&s); int top = 0; for (int i = 0; i < n; i++) if (s[i].id > top) top = s[i].id; free_slots(s, n);
		char b[160]; if (IS("/planetStats/highestSlotId")) snprintf(b, sizeof b, "%d", top); else if (IS("/planetStats/totalLevelCount")) snprintf(b, sizeof b, "%d", n);
		else snprintf(b, sizeof b, "<planetStats><totalSlotCount>%d</totalSlotCount><mmPicksCount>0</mmPicksCount></planetStats>", n);
		return give_text(r, 200, IS("/planetStats/") ? "text/plain" : "text/xml", b);
	}
	if (IS("/match")) return match(body, blen, r);
	/* the player */
	if (IS("/user/")) { char who[64]; snprintf(who, sizeof who, "%.*s", (int)strcspn(path + 6, "?"), path + 6); Out o = {0}; if (!author_xml(&o, who)) { free(o.p); return 0; } return give(r, 200, "text/xml", &o); }
	if (IS("/users")) {   /* (?u=a&u=b...: each one) */
		Out o = {0}; out_add(&o, "<users>", 7);
		for (const char *q = strchr(path, '?'); q; q = strchr(q + 1, '&')) if (!strncmp(q + 1, "u=", 2)) { char u[64]; snprintf(u, sizeof u, "%.*s", (int)strcspn(q + 3, "&"), q + 3); author_xml(&o, u); }
		out_add(&o, "</users>", 8); return give(r, 200, "text/xml", &o);
	}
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
	if (IS("/slots/lbp2cool") && strstr(path, "&players=") && strstr(path, "&move=") && qint(path, "pageStart", 1) == 1 && dive_list(r)) return 1;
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
