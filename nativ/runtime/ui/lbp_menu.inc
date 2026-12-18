/* LittleBigPlanet's menu on a computer (Windows, the Mac): what the Thor's bottom screen holds (android/thor/FeltPadView.java),
 * as the full menu, in the game's language (lbp_words.h, the Thor's own words and a computer's), over the same settings keys
 * the Thor's screen writes -- so a level, a room code or a name means the same on either. Included by overlay.cpp; on with
 * window_lbp_pc() (RECOMP_LBP_MENU=1, not on the Thor). Nativ's own menu stays behind "Advanced settings" (keys, buttons). */
#include "lbp_words.h"
#include "lbp_look.inc"
#include "online/m2.h"
#include <mutex>
#include <string>
#include <vector>
#ifdef _WIN32
#include <windows.h>
#elif !defined(__ANDROID__)
#include <spawn.h>
#include <unistd.h>
#ifdef __APPLE__
#include <mach-o/dyld.h>
#endif
extern char **environ;
#endif

extern "C" int window_lbp_pc(void);
extern "C" int window_pad_info(int i, char name[64], char key[72], int *kind, int *active, int *ago_ms); extern "C" int window_pads_connected(void); extern "C" void window_pad_repick(void);
extern "C" int gfx_gpu_render_scale_max(void);

static int lbp_on(void) { return window_lbp_pc(); }
/* the words' column: the language the game runs in (SCE_SYSTEM_PARAM_LANG_*) */
static int lbp_lang_of_id(int id) {
	static const int map[][2] = {{1, 0}, {18, 0}, {2, 1}, {4, 2}, {5, 3}, {3, 4}, {7, 5}, {17, 5}, {6, 6}, {8, 7}, {16, 8}, {13, 9}, {14, 10}, {15, 11}, {12, 12}};
	for (auto &m : map) if (m[0] == id) return m[1];
	return 0;
}
static int lbp_lang(void) { static int at = -1; if (at < 0) at = lbp_lang_of_id((int)game_system_language()); return at; }
static const char *L(int id) { return lbpw::T[id][lbp_lang()]; }
/* before the game's language is known (the missing-game box): the setting, else the computer's own */
extern "C" const char *lbp_missing_text(void) {
	char b[32]; settings_str("game_language", "auto", b, sizeof b); int at = -1;
	for (int i = 0; i < lbpw::NLANG; i++) if (!strcmp(b, lbpw::KEYS[i])) at = i;
	if (at < 0) {
		static const char *const codes[lbpw::NLANG] = {"en", "fr", "de", "it", "es", "pt", "nl", "ru", "pl", "sv", "da", "nb", "fi"};
		int n = 0; SDL_Locale **loc = SDL_GetPreferredLocales(&n);
		for (int k = 0; loc && k < n && at < 0; k++) for (int i = 0; i < lbpw::NLANG; i++) if (loc[k]->language && (!strcmp(loc[k]->language, codes[i]) || (i == 11 && !strcmp(loc[k]->language, "no")))) { at = i; break; }
		SDL_free(loc);
	}
	return lbpw::T[lbpw::PC_MISSING][at < 0 ? 0 : at];
}

/* ---- the Community's levels by file (packs/PCSF00021/community.c, which hands these over as the program starts) */
typedef struct { int id; char name[128], author[32]; long long time; } LbpLevel;
static int (*lbp_levels_fn)(LbpLevel *, int); static int (*lbp_export_fn)(int, const char *); static int (*lbp_import_fn)(const char *, char *, size_t);
extern "C" void overlay_lbp_community(int (*levels)(LbpLevel *, int), int (*exp)(int, const char *), int (*imp)(const char *, char *, size_t)) {
	lbp_levels_fn = levels; lbp_export_fn = exp; lbp_import_fn = imp;
}
static std::mutex g_lbp_mx;
static std::string g_lbp_pick; static int g_lbp_pick_kind, g_lbp_pick_id;   /* a file dialog's answer: 1 import, 2 export (of level id) */
static std::string g_lbp_said; static bool g_lbp_bad;   /* the last import / export, said under the Community's buttons */
static void SDLCALL lbp_picked(void *kind, const char *const *files, int) {
	if (!files || !files[0]) return;
	std::lock_guard<std::mutex> l(g_lbp_mx); g_lbp_pick = files[0]; g_lbp_pick_kind = (int)(intptr_t)kind;
}
static const SDL_DialogFileFilter g_zip[] = {{"LittleBigPlanet level (.zip)", "zip"}};
static void lbp_take_pick(void) {
	std::string f; int kind, id;
	{ std::lock_guard<std::mutex> l(g_lbp_mx); if (g_lbp_pick.empty()) return; f.swap(g_lbp_pick); kind = g_lbp_pick_kind; id = g_lbp_pick_id; }
	char b[256];
	if (kind == 1 && lbp_import_fn) {
		char name[128]; const int r = lbp_import_fn(f.c_str(), name, sizeof name);
		if (r > 0) { snprintf(b, sizeof b, L(lbpw::IMPORTED), name); g_lbp_said = b; g_lbp_bad = false; }
		else { g_lbp_said = L(r == 0 ? lbpw::NOT_LEVEL : lbpw::DIDNT_WORK); g_lbp_bad = true; }
	} else if (kind == 2 && lbp_export_fn) {
		if (f.size() < 4 || strcasecmp(f.c_str() + f.size() - 4, ".zip")) f += ".zip";
		if (lbp_export_fn(id, f.c_str())) { const char *s = strrchr(f.c_str(), '/'), *t = strrchr(f.c_str(), '\\'); if (t > s) s = t; snprintf(b, sizeof b, L(lbpw::SAVED), s ? s + 1 : f.c_str()); g_lbp_said = b; g_lbp_bad = false; }
		else { g_lbp_said = L(lbpw::DIDNT_WORK); g_lbp_bad = true; }
	}
}
static void lbp_safe_name(const char *in, char *out, size_t n) {   /* a level's name as a file's */
	size_t k = 0;
	for (const char *p = in; *p && k + 1 < n; p++) { const unsigned char c = (unsigned char)*p; out[k++] = (c < 32 || strchr("\\/:*?\"<>|", c)) ? '_' : (char)c; }
	while (k && (out[k - 1] == ' ' || out[k - 1] == '.')) k--;
	out[k] = 0; if (!k) snprintf(out, n, "level");
}

/* ---- starting again (a language, internet play or a name take effect at the game's start): this program, anew */
static void lbp_relaunch(void) {
#ifdef _WIN32
	wchar_t exe[MAX_PATH]; GetModuleFileNameW(nullptr, exe, MAX_PATH);
	{ char pid[16]; snprintf(pid, sizeof pid, "%lu", (unsigned long)GetCurrentProcessId()); _putenv_s("RECOMP_WAIT_PID", pid); }   /* (the new run waits for this one to end: main.c) */
	STARTUPINFOW si; PROCESS_INFORMATION pi; memset(&si, 0, sizeof si); si.cb = sizeof si;
	static wchar_t cmd[32768]; wcsncpy(cmd, GetCommandLineW(), 32767);   /* (as it was started) */
	if (CreateProcessW(exe, cmd, nullptr, nullptr, FALSE, 0, nullptr, nullptr, &si, &pi)) { CloseHandle(pi.hThread); CloseHandle(pi.hProcess); }
#elif !defined(__ANDROID__)   /* (the Thor's app restarts itself: FeltPadView) */
	char exe[4096] = "";
#ifdef __APPLE__
	uint32_t n = sizeof exe; if (_NSGetExecutablePath(exe, &n)) exe[0] = 0;
#else
	ssize_t n = readlink("/proc/self/exe", exe, sizeof exe - 1); exe[n > 0 ? n : 0] = 0;
#endif
	{ char me[16]; snprintf(me, sizeof me, "%ld", (long)getpid()); setenv("RECOMP_WAIT_PID", me, 1); }
	extern char **recomp_argv;   /* (main.c: as it was started -- a Mac build is given its image and entry) */
	char *argv1[] = {exe, nullptr};
	if (exe[0]) { pid_t pid; posix_spawn(&pid, exe, nullptr, nullptr, recomp_argv && recomp_argv[0] ? recomp_argv : argv1, environ); }
#endif
	g_want_quit = true;
}
static void lbp_open_logs(void) {
	char *cwd = SDL_GetCurrentDirectory(); if (!cwd) return;
	std::string u = "file:///"; for (const char *p = cwd; *p; p++) { if (*p == '\\') u += '/'; else if (*p == ' ') u += "%20"; else u += *p; }
	if (u.compare(0, 9, "file:////") == 0) u.erase(7, 1);
	SDL_OpenURL(u.c_str()); SDL_free(cwd);
}

/* a test's (window.c's RECOMP_INPUT_SCRIPT "ac:..."): restart | logs | import=<file> | export=<level id>=<file> -- the menu's
 * buttons without a hand on them, a file dialog's answer given */
extern "C" void lbp_test_action(const char *a) {
	if (!strcmp(a, "restart")) { lbp_relaunch(); return; }
	if (!strcmp(a, "logs")) { lbp_open_logs(); return; }
	if (!strncmp(a, "levels", 6) && lbp_levels_fn) {
		static LbpLevel lv[64]; const int n = lbp_levels_fn(lv, 64);
		for (int i = 0; i < n; i++) fprintf(stderr, "    lbp test: level %d \"%s\" by %s\n", lv[i].id, lv[i].name, lv[i].author);
		fprintf(stderr, "    lbp test: %d levels\n", n); return;
	}
	const char *eq = strchr(a, '='); if (!eq) return;
	{ std::lock_guard<std::mutex> l(g_lbp_mx);
	  if (!strncmp(a, "import", 6)) { g_lbp_pick = eq + 1; g_lbp_pick_kind = 1; }
	  else { g_lbp_pick_id = atoi(eq + 1); const char *f = strchr(eq + 1, '='); g_lbp_pick = f ? f + 1 : ""; g_lbp_pick_kind = 2; } }
	lbp_take_pick();
	fprintf(stderr, "    lbp test: %s -> %s%s\n", a, g_lbp_bad ? "FAILED: " : "", g_lbp_said.c_str());
}

/* ---- the page's pieces */
static int g_lbp_tab, g_lbp_tab_req = -1;
int g_lbp_tab_first;   /* (build_closed, on the first start: open at Help) */
static int g_lbp_lang0 = -1, g_lbp_dht0 = -1, g_lbp_tag0; static char g_lbp_id0[32], g_lbp_peers0[128];   /* what the game started with: a change asks for the restart */
static void lbp_started(void) {
	if (g_lbp_dht0 >= 0) return;
	g_lbp_lang0 = lbp_lang(); g_lbp_dht0 = settings_int("online_dht", 0); settings_str("online_id", "", g_lbp_id0, sizeof g_lbp_id0);
	g_lbp_tag0 = settings_int("online_tag", 1); settings_str("online_peers", "", g_lbp_peers0, sizeof g_lbp_peers0);
}
static int lbp_lang_chosen(void) {
	char b[32]; settings_str("game_language", "auto", b, sizeof b);
	for (int i = 0; i < lbpw::NLANG; i++) if (!strcmp(b, lbpw::KEYS[i])) return i;
	return lbp_lang();
}
static bool lbp_need_restart(void) {
	/* (internet play, the router's port and a friend's address apply while the game plays since 2.1: discovery.c live_tick) */
	lbp_started(); char id[32]; settings_str("online_id", "", id, sizeof id);
	return lbp_lang_chosen() != g_lbp_lang0 || strcmp(id, g_lbp_id0) != 0 || settings_int("online_tag", 1) != g_lbp_tag0;
}
static void lbp_row(const char *label, const char *note = nullptr) { ui::row(label, note); }
static bool lbp_check(const char *id, const char *key, int def) {   /* an on / off setting, a tick */
	bool on = settings_int(key, def) != 0; ImGui::PushID(id);
	const bool ch = ImGui::Checkbox("##c", &on); ImGui::PopID();
	if (ch) { settings_set_int(key, on ? 1 : 0); settings_save(); }
	return ch;
}
static void lbp_para(const char *title, std::initializer_list<const char *> lines) {
	section_label(title);
	for (const char *l : lines) ImGui::TextWrapped("%s", l);
}
static bool lbp_text_field(const char *id, const char *key, int max, bool upper) {   /* letters and digits only, up to max */
	static char bufs[2][40]; static bool loaded[2]; const int k = !strcmp(id, "room") ? 0 : 1;
	if (loaded[k] && (int)strlen(bufs[k]) > max) bufs[k][max] = 0;
	if (!loaded[k]) { loaded[k] = true; settings_str(key, "", bufs[k], sizeof bufs[k]); for (const char *tag : {"ntv_", "nativ_", "ativ_"}) if (k && !strncasecmp(bufs[k], tag, strlen(tag))) memmove(bufs[k], bufs[k] + strlen(tag), strlen(bufs[k]) - strlen(tag) + 1); bufs[k][max] = 0; }
	ImGui::SetNextItemWidth(-FLT_MIN); ImGui::PushID(id);
	ImGui::InputText("##t", bufs[k], (size_t)max + 1, ImGuiInputTextFlags_CallbackCharFilter, [](ImGuiInputTextCallbackData *d) { return isalnum((int)d->EventChar) && d->EventChar < 128 ? 0 : 1; });
	ImGui::PopID();
	if (ImGui::IsItemDeactivatedAfterEdit()) {
		if (upper) for (char *p = bufs[k]; *p; p++) *p = (char)toupper((unsigned char)*p);
		settings_set_str(key, bufs[k]); settings_save(); return true;
	}
	return false;
}

/* ---- the menu's size (settings "lbp_ui_size", the first PC tester's wish): the style at 15 points times it, and the
 * default by the screen -- a 4K one's points are tiny at 15 */
static float lbp_ui_size(void) {
	const float d = ImGui::GetIO().DisplaySize.y >= 1900 ? 1.5f : ImGui::GetIO().DisplaySize.y >= 1300 ? 1.25f : 1.0f;
	float v = (float)settings_float("lbp_ui_size", d); return v < 0.5f ? 0.5f : v > 3 ? 3 : v;
}
extern "C" void lbp_ui_size_apply(void) {   /* (overlay.cpp, each frame on a computer: a change takes at once) */
	static float at = 0; const float v = lbp_ui_size();
	if (fabsf(v - at) > 0.001f) { at = v; ui::apply(15.0f * v, 1.0f); }
}
/* ---- the welcome guide: the first start's four steps (how to move, touch, tilt, and where the settings are), then the
 * game; F10's General and Help open it again */
static int g_lbp_welcome, g_lbp_welcome_page; static double g_lbp_welcome_t0 = -1;   /* (t0: when it came up -- the scene rises, the card drops in) */
static void lbp_welcome_open(void) {   /* (RECOMP_LBP_WELCOME_PAGE=n: at step n, a test's look at each) */
	const char *e = getenv("RECOMP_LBP_WELCOME_PAGE");
	g_lbp_welcome = 1; g_lbp_welcome_page = e ? atoi(e) - 1 : 0; g_lbp_welcome_t0 = -1; fprintf(stderr, "lbp menu: welcome guide shown\n");
}
static int lbp_welcome_on(void) { return g_lbp_welcome; }
static void lbp_general(void) {
	if (!ui::rows_begin("g")) return;
	lbp_row(L(lbpw::LANGUAGE), L(lbpw::LANGUAGE_NOTE));
	{ int v = lbp_lang_chosen(); if (ui::choice("##lang", lbpw::NAMES, lbpw::NLANG, &v)) { settings_set_str("game_language", lbpw::KEYS[v]); settings_save(); } }
	lbp_row(L(lbpw::VOLUME), L(lbpw::VOLUME_NOTE));
	{ float pct = P.vol * 100.0f; ImGui::SetNextItemWidth(-FLT_MIN); if (ImGui::SliderFloat("##vol", &pct, 0.0f, 100.0f, "%.0f%%")) set_volume(pct / 100.0f); }
	lbp_row(L(lbpw::PC_FULLSCREEN), L(lbpw::PC_FULLSCREEN_NOTE));
	{ bool fs = window_get_fullscreen() != 0; if (ImGui::Checkbox("##fs", &fs)) window_set_fullscreen(fs ? 1 : 0); }
	if (window_gyro_present()) {
		lbp_row(L(lbpw::MOTION), L(lbpw::PC_MOTION_NOTE));
		static const char *const g[4] = {"1×##gy", "1.5×##gy", "2×##gy", "3×##gy"}; static const float gv[4] = {1, 1.5f, 2, 3};
		const float cur = (float)settings_float("gyro_gain", 1.0); int v = 0; for (int i = 0; i < 4; i++) if (fabsf(cur - gv[i]) < 0.01f) v = i;
		if (ui::segmented(g, 4, &v)) { settings_set_float("gyro_gain", gv[v]); settings_save(); }
	}
	lbp_row(L(lbpw::PC_UI_SIZE), L(lbpw::PC_UI_SIZE_NOTE));
	{	static const char *const n[5] = {"80%##us", "100%##us", "125%##us", "150%##us", "200%##us"}; static const float sv[5] = {0.8f, 1.0f, 1.25f, 1.5f, 2.0f};
		const float cur = lbp_ui_size(); int v = 1; for (int i = 0; i < 5; i++) if (fabsf(cur - sv[i]) < 0.01f) v = i;
		/* five buttons sharing the column's width (ui::segmented sizes them by their words: the last fell off the edge) */
		const float sp = ImGui::GetStyle().ItemInnerSpacing.x, bw = (ImGui::GetContentRegionAvail().x - sp * 4) / 5;
		for (int i = 0; i < 5; i++) {
			if (i) ImGui::SameLine(0, sp);
			const bool on = i == v;
			if (on) { ImGui::PushStyleColor(ImGuiCol_Button, look::v4(look::ORANGE)); ImGui::PushStyleColor(ImGuiCol_ButtonHovered, look::v4(look::ORANGE)); ImGui::PushStyleColor(ImGuiCol_Text, look::v4(0xFFFFFF)); }
			if (ImGui::Button(n[i], ImVec2(bw, 0)) && !on) { settings_set_float("lbp_ui_size", sv[i]); settings_save(); }
			if (on) ImGui::PopStyleColor(3);
		}
	}
	lbp_row(L(lbpw::PC_OB_AGAIN), L(lbpw::PC_OB_AGAIN_NOTE));
	if (ImGui::Button(L(lbpw::PC_OB_SHOW))) lbp_welcome_open();
	lbp_row(L(lbpw::PC_ADVANCED), L(lbpw::PC_ADVANCED_NOTE));
	if (ImGui::Button(L(lbpw::PC_OPEN))) { g_lbp_adv = true; g_section = TAB_CONTROLS; }
	ui::rows_end();
}
static void lbp_picture(void) {
	if (!ui::rows_begin("p")) return;
	lbp_row(L(lbpw::RES), L(lbpw::RES_NOTE));
	{	const int mx = gfx_gpu_render_scale_max() < 4 ? gfx_gpu_render_scale_max() : 4; int v = gfx_gpu_render_scale_wanted() - 1;
		static const char *const names[4] = {"960×544##rs", "1920×1088##rs", "2880×1632##rs", "3840×2176##rs"};
		if (mx > 0 && ui::segmented(names, mx, &v)) { gfx_gpu_render_scale_request(v + 1); settings_set_int("render_scale", v + 1); settings_save(); }
	}
	lbp_row(L(lbpw::SHARP), L(lbpw::SHARP_NOTE));
	{	char a[64], b[64], c[64]; snprintf(a, sizeof a, "%s##sh", L(lbpw::OFF)); snprintf(b, sizeof b, "%s##sh", L(lbpw::SOFT)); snprintf(c, sizeof c, "%s##sh", L(lbpw::STRONG));
		const char *const n[3] = {a, b, c}; const float s = (float)settings_float("sharpen", 0.35); int v = s <= 0.01f ? 0 : s < 0.5f ? 1 : 2;
		if (ui::segmented(n, 3, &v)) { settings_set_float("sharpen", v == 0 ? 0.0 : v == 1 ? 0.35 : 0.7); settings_save(); }
	}
	lbp_row(L(lbpw::SMOOTH), L(lbpw::SMOOTH_NOTE)); lbp_check("fg", "frame_gen", 0);
	lbp_row(L(lbpw::FPS), L(lbpw::PC_FPS_NOTE));
	{ bool on = metrics_osd_level() > 0; if (ImGui::Checkbox("##fps", &on)) set_osd(on ? 1 : 0); }
	ui::rows_end();
}
static void lbp_community(void) {
	if (ui::primary_button(L(lbpw::IMPORT_LEVEL))) SDL_ShowOpenFileDialog(lbp_picked, (void *)(intptr_t)1, g_window, g_zip, 1, nullptr, false);
	ImGui::SameLine(); ImGui::TextDisabled("%s", L(lbpw::PC_IMPORT_NOTE));
	if (!g_lbp_said.empty()) { ImGui::PushStyleColor(ImGuiCol_Text, g_lbp_bad ? ui::error : ui::accent); ImGui::TextWrapped("%s", g_lbp_said.c_str()); ImGui::PopStyleColor(); }
	static std::vector<LbpLevel> lv; static double at = -1; const double now = ImGui::GetTime();
	if (lbp_levels_fn && (at < 0 || now - at > 2.0)) { lv.resize(400); lv.resize((size_t)lbp_levels_fn(lv.data(), 400)); at = now; }
	section_label(L(lbpw::EXPORT_LEVEL));
	if (lv.empty()) {
		ui::muted_wrapped(L(lbpw::NO_LEVELS));
		section_label(L(lbpw::HOW_LEVEL));
		char a[256], b[256]; snprintf(a, sizeof a, L(lbpw::OPEN_MOON), L(lbpw::MOON)); snprintf(b, sizeof b, L(lbpw::PC_SHOWS_HERE), L(lbpw::EXPORT));
		ImGui::TextWrapped("1. %s", a); ImGui::TextWrapped("2. %s", L(lbpw::MAKE_LEVEL)); ImGui::TextWrapped("3. %s", L(lbpw::PUBLISH_IT)); ImGui::TextWrapped("4. %s", b);
		return;
	}
	if (!ImGui::BeginTable("lv", 2, ImGuiTableFlags_BordersInnerH | ImGuiTableFlags_RowBg | ImGuiTableFlags_SizingStretchProp)) return;
	ImGui::TableSetupColumn("n", ImGuiTableColumnFlags_WidthStretch); ImGui::TableSetupColumn("b", ImGuiTableColumnFlags_WidthFixed);
	for (const LbpLevel &v : lv) {
		ImGui::TableNextRow(); ImGui::TableNextColumn(); ImGui::PushID(v.id);
		ImGui::TextUnformatted(v.name[0] ? v.name : "?");
		if (v.author[0]) { char b[96]; snprintf(b, sizeof b, L(lbpw::LEVEL_BY), v.author); ImGui::TextDisabled("%s", b); }
		ImGui::TableNextColumn();
		if (ImGui::Button(L(lbpw::EXPORT))) {
			char f[160]; lbp_safe_name(v.name, f, sizeof f - 4); strcat(f, ".zip");
			{ std::lock_guard<std::mutex> l(g_lbp_mx); g_lbp_pick_id = v.id; }
			SDL_ShowSaveFileDialog(lbp_picked, (void *)(intptr_t)2, g_window, g_zip, 1, f);
		}
		ImGui::PopID();
	}
	ImGui::EndTable();
}
static void lbp_online(void) {
	using namespace look; const float em = ImGui::GetFontSize();
	static OnlineStatus st; static double at = -1; const double now = ImGui::GetTime();
	if (at < 0 || now - at > 0.5) { online_status(&st); at = now; }
	ui::muted_wrapped(L(lbpw::PC_ON_INTRO));
	ImGui::Dummy(ImVec2(0, em * 0.4f));
	{	/* the state at a glance, on a card: a dot (green linked, amber looking, grey off), how many linked and found */
		ImDrawList *dl = ImGui::GetWindowDrawList(); const ImVec2 p = ImGui::GetCursorScreenPos(); const float w = ImGui::GetContentRegionAvail().x;
		const bool off = settings_int("online_dht", 0) == 0; const unsigned dc = st.linked > 0 ? GREEN : off ? 0x8A9AA2 : YELLOW;
		char l1[160], l2[160];   /* who, by name ("2 players linked" said nothing of whom, nor in good grammar for one) */
		if (st.linked > 0 && st.who[0]) snprintf(l1, sizeof l1, L(lbpw::LINKED_TO), st.who); else snprintf(l1, sizeof l1, "%s", L(lbpw::LINKED_NONE));
		const char *net = off ? L(lbpw::NET_OFF) : st.pub[0] && st.dht_on ? L(lbpw::NET_READY) : L(lbpw::NET_LOOKING);
		if (off) snprintf(l2, sizeof l2, "%s", net); else { char f[96]; snprintf(f, sizeof f, L(lbpw::PC_FOUND), st.known); snprintf(l2, sizeof l2, "%s · %s", net, f); }
		const float h = em * 3.4f;
		dl->AddRectFilled(p, ImVec2(p.x + w, p.y + h), col(FELT_L, 0.9f), em * 0.6f);
		const ImVec2 c(p.x + em * 1.5f, p.y + h * 0.5f); const float pulse = st.linked > 0 || off ? 0 : 0.5f + 0.5f * sinf((float)now * 3);
		dl->AddCircleFilled(c, em * (0.55f + 0.25f * pulse), col(dc, 0.25f)); dl->AddCircleFilled(c, em * 0.45f, col(dc));
		dl->AddText(ImGui::GetFont(), em * 1.2f, ImVec2(p.x + em * 2.8f, p.y + h * 0.5f - em * 1.15f), col(CREAM), l1);
		dl->AddText(ImVec2(p.x + em * 2.8f, p.y + h * 0.5f + em * 0.2f), col(CREAM, 0.65f), l2);
		ImGui::Dummy(ImVec2(w, h));
		if (!off && st.linked == 0 && st.up > 120) ui::muted_wrapped(L(lbpw::STUCK));   /* (two minutes on the internet and nobody: what to check; the first PC tester's try) */
		/* (no warning from the DHT's count: it holds made-up addresses too -- dht.c echo_port; only a copy that answered counts) */
	}
	section_label(L(lbpw::PC_ON_CONN));
	const bool off = settings_int("online_dht", 0) == 0;
	if (ui::rows_begin("oc")) {
		lbp_row(L(lbpw::INTERNET), L(lbpw::PC_INTERNET_NOTE)); lbp_check("dht", "online_dht", 0);
		lbp_row(L(lbpw::UPNP), L(lbpw::UPNP_NOTE));
		ImGui::BeginDisabled(off); lbp_check("upnp", "online_upnp", 1); ImGui::EndDisabled();
		if (!off && settings_int("online_upnp", 1)) {   /* what the router said (upnp.c upnp_state) */
			const int u = st.upnp; ImGui::SameLine(); ImGui::AlignTextToFramePadding();
			if (u == 2) ImGui::TextColored(ImGui::ColorConvertU32ToFloat4(col(GREEN)), "%s", L(lbpw::UPNP_OPEN));
			else if (u == 3) ImGui::TextDisabled("%s", L(lbpw::UPNP_NO)); else if (u == 1) ImGui::TextDisabled("%s", L(lbpw::UPNP_ASKING));
		}
		lbp_row(L(lbpw::PC_MY_ADDR), L(lbpw::PC_MY_ADDR_NOTE));
		if (!off && st.pub[0]) {
			ImGui::AlignTextToFramePadding(); ImGui::TextUnformatted(st.pub); ImGui::SameLine();
			if (ImGui::Button(L(lbpw::PC_COPY))) { SDL_SetClipboardText(st.pub); overlay_toast_titled(L(lbpw::PC_MY_ADDR), st.pub, 2.5); }
		} else { ImGui::AlignTextToFramePadding(); ImGui::TextDisabled("%s", L(lbpw::ADDR_NONE)); }
		lbp_row(L(lbpw::PC_FRIEND), L(lbpw::PC_FRIEND_NOTE));
		{	static char pb[128]; static bool pl; if (!pl) { pl = true; settings_str("online_peers", "", pb, sizeof pb); }
			ImGui::SetNextItemWidth(-FLT_MIN);
			ImGui::InputTextWithHint("##peer", "203.0.113.7:36581", pb, sizeof pb, ImGuiInputTextFlags_CallbackCharFilter, [](ImGuiInputTextCallbackData *d) { const ImWchar c = d->EventChar; return (c < 128 && (isalnum((int)c) || c == '.' || c == ':' || c == ',' || c == '-')) ? 0 : 1; });
			if (ImGui::IsItemDeactivatedAfterEdit()) { settings_set_str("online_peers", pb); settings_save(); }
			{	/* one's own address typed there (the first PC tester did): nobody can answer, so it says so */
				const size_t ml = strcspn(st.pub, ":"); bool own = false;
				for (const char *q = pb; ml && *q; ) { const size_t w = strcspn(q, ", "), h = strcspn(q, ":, "); own |= h == ml && !strncmp(q, st.pub, ml); q += w; q += strspn(q, ", "); }
				if (own) { ImGui::PushStyleColor(ImGuiCol_Text, ImGui::ColorConvertU32ToFloat4(col(YELLOW))); ImGui::TextWrapped("%s", L(lbpw::FRIEND_OWN)); ImGui::PopStyleColor(); }
			}
		}
		ui::rows_end();
	}
	section_label(L(lbpw::ROOM));
	if (ui::rows_begin("or")) {
		lbp_row(L(lbpw::ROOM), L(lbpw::PC_ROOM_NOTE));
		lbp_text_field("room", "lbp_room", 16, true);
		{ char r[40]; settings_str("lbp_room", "", r, sizeof r); if (!r[0]) ImGui::TextDisabled("%s", L(lbpw::EVERYONE)); }
		ui::rows_end();
	}
	section_label(L(lbpw::PC_ON_YOU));
	if (ui::rows_begin("oy")) {
		lbp_row(L(lbpw::MY_NAME), L(lbpw::MY_NAME_NOTE));
		lbp_text_field("name", "online_id", settings_int("online_tag", 1) ? 10 : 14, false);
		if (st.name[0]) ImGui::TextDisabled("%s", st.name);
		lbp_row(L(lbpw::PC_TAG), L(lbpw::PC_TAG_NOTE)); lbp_check("tag", "online_tag", 1);
		lbp_row(L(lbpw::NAME_TAGS), L(lbpw::NAME_TAGS_NOTE)); lbp_check("names", "thor_names", 1);
		ui::rows_end();
	}
	section_label(L(lbpw::HOW_PLAY));
	{	/* the three steps, each on a numbered felt dot */
		const int steps[3] = {lbpw::HOW_PLAY_1, lbpw::HOW_PLAY_2, lbpw::HOW_PLAY_3};
		for (int i = 0; i < 3; i++) {
			ImDrawList *dl = ImGui::GetWindowDrawList(); const ImVec2 p = ImGui::GetCursorScreenPos(); const float r = em * 0.62f;
			dl->AddCircleFilled(ImVec2(p.x + r, p.y + r), r, col(i == 2 ? TEAL : ORANGE)); char n[4]; snprintf(n, sizeof n, "%d", i + 1);
			text_c(dl, ImGui::GetFont(), em, ImVec2(p.x + r, p.y + r), IM_COL32(255, 255, 255, 255), n);
			ImGui::Dummy(ImVec2(r * 2, r * 2)); ImGui::SameLine(0, em * 0.6f);
			ImGui::SetCursorPosY(ImGui::GetCursorPosY() + r - ImGui::GetTextLineHeight() * 0.5f);
			ImGui::TextWrapped("%s", L(steps[i]));
		}
	}
}
static void lbp_tweaks(void) {
	if (!ui::rows_begin("t")) return;
	lbp_row(L(lbpw::SKIP_INTRO), L(lbpw::SKIP_INTRO_NOTE)); lbp_check("si", "thor_skip_intro", 0);
	{	/* (the intro plays once, at the start: ticked while playing, it is already behind -- a tester ticked it and it "didn't skip") */
		static int at_start = -1; if (at_start < 0) at_start = settings_int("thor_skip_intro", 0);
		if (settings_int("thor_skip_intro", 0) && !at_start) ImGui::TextDisabled("%s", L(lbpw::PC_INTRO_NEXT));
	}
	lbp_row(L(lbpw::SKIP), L(lbpw::SKIP_NOTE)); lbp_check("sk", "thor_skip", 0);
	lbp_row(L(lbpw::UNLOCK), L(lbpw::UNLOCK_NOTE)); lbp_check("ul", "thor_unlock_all", 0);
	lbp_row(L(lbpw::MOON), L(lbpw::MOON_NOTE));
	if (settings_int("thor_moon", 0)) ImGui::TextDisabled("%s", L(lbpw::UNLOCKED));
	else if (ImGui::Button(L(lbpw::UNLOCK_IT))) ImGui::OpenPopup("##moon");
	if (ImGui::BeginPopupModal("##moon", nullptr, ImGuiWindowFlags_AlwaysAutoResize | ImGuiWindowFlags_NoTitleBar)) {
		ui::heading(L(lbpw::MOON_ASK_TITLE), ImGui::GetFontSize() * 1.2f);
		ImGui::PushTextWrapPos(ImGui::GetFontSize() * 26); ImGui::TextWrapped("%s", L(lbpw::MOON_ASK)); ImGui::PopTextWrapPos();
		if (ui::primary_button(L(lbpw::UNLOCK_IT))) { settings_set_int("thor_moon", 1); settings_save(); ImGui::CloseCurrentPopup(); }
		ImGui::SameLine(); if (ImGui::Button(L(lbpw::CANCEL))) ImGui::CloseCurrentPopup();
		ImGui::EndPopup();
	}
	lbp_row(L(lbpw::CRASH_REPORT), L(lbpw::PC_CRASH_NOTE));
	if (ImGui::Button(L(lbpw::PC_OPEN))) lbp_open_logs();
	ui::rows_end();
}
/* the Controls tab: every key and controller button, as they are bound now (window.c's kb_binds: the first four are the
 * left stick, then Cross, Circle, Square, Triangle, L, R, Start, Select and the D-pad; a pad action is that row less four) */
static void lbp_controls(void) {
	{	/* which controller plays (window.c pad_pick): Automatic, then each one connected, as cards; a press lights its card */
		using namespace look; const float em = ImGui::GetFontSize();
		section_label(L(lbpw::PC_PAD));
		ui::muted_wrapped(L(lbpw::PC_PAD_NOTE));
		char want[72]; settings_str("pad_choice", "", want, sizeof want);
		const int n = window_pads_connected();
		struct P { char name[64], key[72]; int kind, active, ago; } ps[8]; int np = 0;
		for (int i = 0; i < n && np < 8; i++) { P &q = ps[np]; if (window_pad_info(i, q.name, q.key, &q.kind, &q.active, &q.ago)) np++; }
		bool chosen_here = !want[0]; for (int i = 0; i < np; i++) if (!strcmp(want, ps[i].key) || !strcmp(want, ps[i].name)) chosen_here = true;
		auto card = [&](int id, const char *title, const char *sub, bool sel, bool playing, int ago, int kind) -> bool {
			ImGui::PushID(id); const float w = ImGui::GetContentRegionAvail().x, h = em * 2.9f; const ImVec2 p = ImGui::GetCursorScreenPos();
			const bool hit = ImGui::InvisibleButton("##c", ImVec2(w, h)); const bool hov = ImGui::IsItemHovered() || ImGui::IsItemFocused();
			ImDrawList *dl = ImGui::GetWindowDrawList();
			const float flash = ago >= 0 && ago < 600 ? 1.0f - ago / 600.0f : 0;   /* (a button pressed on it, just now) */
			dl->AddRectFilled(p, ImVec2(p.x + w, p.y + h), col(sel ? FELT_H : FELT_L, hov ? 1.0f : 0.85f), em * 0.55f);
			if (flash > 0) dl->AddRectFilled(p, ImVec2(p.x + w, p.y + h), col(ORANGE, 0.35f * flash), em * 0.55f);
			if (sel) stitched_rect(dl, p, ImVec2(p.x + w, p.y + h), em * 0.55f, em * 0.22f, em * 0.4f, 1.4f, col(CREAM, 0.55f));
			{	const ImVec2 c(p.x + em * 1.4f, p.y + h * 0.5f); dl->AddCircle(c, em * 0.5f, col(CREAM, 0.7f), 20, em * 0.09f);
				if (sel) dl->AddCircleFilled(c, em * 0.3f, col(ORANGE)); }
			icon(dl, id == 0 ? IC_STAR : IC_PAD, ImVec2(p.x + em * 3.1f, p.y + h * 0.5f), em * 0.6f, col(kind ? YELLOW : CREAM, kind ? 0.9f : 0.75f));
			dl->AddText(ImVec2(p.x + em * 4.3f, p.y + h * 0.5f - em * 1.05f), col(CREAM), title);
			dl->AddText(ImVec2(p.x + em * 4.3f, p.y + h * 0.5f + em * 0.05f), col(kind ? YELLOW : CREAM, kind ? 0.85f : 0.6f), sub);
			if (playing) { const char *t = L(lbpw::PC_PAD_PLAYING); const ImVec2 ts = ImGui::CalcTextSize(t); const ImVec2 a(p.x + w - ts.x - em * 1.6f, p.y + h * 0.5f - ts.y * 0.5f - em * 0.2f);
				dl->AddRectFilled(a, ImVec2(a.x + ts.x + em * 0.9f, a.y + ts.y + em * 0.4f), col(GREEN), em * 0.6f); dl->AddText(ImVec2(a.x + em * 0.45f, a.y + em * 0.2f), IM_COL32(255, 255, 255, 255), t); }
			ImGui::PopID(); ImGui::Dummy(ImVec2(0, em * 0.15f));
			return hit;
		};
		if (!np) ImGui::TextDisabled("%s", L(lbpw::PC_PAD_NONE));
		if (card(0, L(lbpw::PC_PAD_AUTO), L(lbpw::PC_PAD_AUTO_NOTE), !want[0] || !chosen_here, false, -1, 0)) { settings_set_str("pad_choice", ""); settings_save(); window_pad_repick(); }
		for (int i = 0; i < np; i++) {
			int same = 0; for (int j = 0; j < np; j++) if (!strcmp(ps[j].name, ps[i].name)) same++;
			char title[96]; const char *hash = strrchr(ps[i].key, '#');
			if (same > 1 && hash) snprintf(title, sizeof title, "%s  %s", ps[i].name, hash); else snprintf(title, sizeof title, "%s", ps[i].name);
			const char *sub = ps[i].kind ? L(lbpw::PC_PAD_ODD) : L(lbpw::PC_PAD_PRESS);
			const bool sel = want[0] && (!strcmp(want, ps[i].key) || !strcmp(want, ps[i].name));
			if (card(1 + i, title, sub, sel, ps[i].active, ps[i].ago, ps[i].kind)) { settings_set_str("pad_choice", ps[i].key); settings_save(); window_pad_repick(); }
		}
		ImGui::Dummy(ImVec2(0, em * 0.3f));
	}
	ui::muted_wrapped(L(lbpw::PC_C_NOTE));
	if (!ImGui::BeginTable("ctl", 3, ImGuiTableFlags_BordersInnerH | ImGuiTableFlags_RowBg | ImGuiTableFlags_SizingStretchProp)) return;
	ImGui::TableSetupColumn(L(lbpw::PC_C_ACTION), ImGuiTableColumnFlags_WidthStretch, 0.8f);
	ImGui::TableSetupColumn(L(lbpw::PC_C_KEYS), ImGuiTableColumnFlags_WidthStretch, 1.0f);
	ImGui::TableSetupColumn(L(lbpw::PC_C_PAD), ImGuiTableColumnFlags_WidthStretch, 1.1f);
	ImGui::PushStyleColor(ImGuiCol_Text, ui::muted); ImGui::TableHeadersRow(); ImGui::PopStyleColor();
	auto row = [](const char *action, const char *key, const char *pad) {
		ImGui::TableNextRow(); ImGui::TableNextColumn(); ImGui::TextWrapped("%s", action);
		ImGui::TableNextColumn(); ImGui::TextWrapped("%s", key && *key ? key : "—");
		ImGui::TableNextColumn(); ImGui::TextWrapped("%s", pad && *pad ? pad : "—");
	};
	auto key = [](int i) { const char *k = window_kb_key_name(i); return k && *k ? k : "—"; };
	auto pad = [](int i) { return pad_input_label(window_pad_input(i - 4)); };
	char b[160], c[160];
	snprintf(b, sizeof b, "%s %s %s %s", key(0), key(2), key(1), key(3)); row(L(lbpw::PC_A_MOVE), b, L(lbpw::PC_LSTICK));
	row(L(lbpw::PC_RSTICK), L(lbpw::PC_MOUSE), L(lbpw::PC_RSTICK));
	/* (the Vita's names in words: the menu's font has no triangle) */
	snprintf(b, sizeof b, "Cross · %s", L(lbpw::PC_A_JUMP)); row(b, key(4), pad(4));
	row("Circle", key(5), pad(5));
	row("Square", key(6), pad(6));
	row("Triangle", key(7), pad(7));
	row("L", key(8), pad(8));
	snprintf(b, sizeof b, "R · %s", L(lbpw::PC_A_GRAB)); row(b, key(9), pad(9));
	row("Start", key(10), pad(10));
	row("Select", key(11), pad(11));
	snprintf(b, sizeof b, "%s (%s %s %s %s)", L(lbpw::PC_ARROWS), key(12), key(13), key(14), key(15)); row(L(lbpw::PC_DPAD), b, L(lbpw::PC_DPAD));
	row(L(lbpw::PC_H_TOUCH), L(lbpw::PC_K_TOUCH), L(lbpw::PC_P_TOUCH));
	row(L(lbpw::H_L2), L(lbpw::PC_K_REAR), L(lbpw::PC_P_REAR));   /* (L2's cursor: × the rear, ○ the front -- PC_P_TOUCH) */
	row(L(lbpw::H_TILT), L(lbpw::PC_K_TILT), L(lbpw::PC_P_TILT));
	row(L(lbpw::H_SHAKE), L(lbpw::PC_K_SHAKE), "L2 + R2 (LT + RT)");
	row(L(lbpw::SETTINGS), "F10 / Esc", L(lbpw::PC_P_MENU));
	row(L(lbpw::PC_FULLSCREEN), "F11 / Alt+Enter", nullptr);
	snprintf(c, sizeof c, "%s", L(lbpw::FPS)); row(c, "F1", nullptr);
	ImGui::EndTable();
}
/* how to get around this menu, for what is plugged in (the footer) */
static void lbp_nav_hint(char *b, size_t n) {
	if (SDL_HasGamepad()) {
		const char *bump, *trig; shoulder_names(&bump, &trig);
		snprintf(b, n, L(lbpw::PC_NAV_PAD), bump, pad_input_label(0), pad_input_label(1));
	} else snprintf(b, n, "%s", L(lbpw::PC_NAV_KEYS));
}
/* the badges' words (overlay.cpp at the game's start, window.c as a controller is plugged in) */
extern "C" void lbp_toast_hint(int pad) {
	if (pad) overlay_toast_titled(L(lbpw::PC_PAD_TITLE), L(lbpw::PC_PAD_HINT), 6.0);
	else overlay_toast_titled(L(lbpw::PC_HINT_TITLE), L(lbpw::PC_HINT), 7.0);
}
static void lbp_help(void) {
	if (!settings_has("lbp_pc_help_shown")) { ImGui::PushStyleColor(ImGuiCol_Text, ui::accent); ImGui::TextWrapped("%s", L(lbpw::PC_FIRST)); ImGui::PopStyleColor(); }
	lbp_para(L(lbpw::PC_H_TOUCH), {L(lbpw::PC_H_TOUCH_A), L(lbpw::PC_H_TOUCH_B)});
	lbp_para(L(lbpw::H_L2), {L(lbpw::PC_H_REAR_A), L(lbpw::PC_H_REAR_B)});
	lbp_para(L(lbpw::H_TILT), {L(lbpw::PC_H_TILT_A), L(lbpw::PC_H_TILT_B)});
	lbp_para(L(lbpw::H_SHAKE), {L(lbpw::PC_H_SHAKE_A)});
	lbp_para(L(lbpw::PC_H_KEYS), {L(lbpw::PC_H_KEYS_A), L(lbpw::PC_H_KEYS_B)});
	lbp_para(L(lbpw::SETTINGS), {L(lbpw::PC_H_MENU_A), L(lbpw::H_MENU_B)});
	ImGui::Dummy(ImVec2(0, ImGui::GetFontSize() * 0.4f));
	if (ImGui::Button(L(lbpw::PC_OB_AGAIN))) lbp_welcome_open();
}

/* the welcome guide's card: a step's two columns (keyboard and mouse, a controller), dots, Back / Next, and Play at the end
 * (Esc or F10 too: overlay_close). Seen once (settings "lbp_pc_welcome_shown"), then the game starts with a badge only */
static void lbp_welcome_done(void) {
	fprintf(stderr, "lbp menu: welcome guide closed at step %d\n", g_lbp_welcome_page + 1);
	g_lbp_welcome = 0;
	if (!settings_has("lbp_pc_welcome_shown")) { settings_set_int("lbp_pc_welcome_shown", 1); settings_set_int("lbp_pc_help_shown", 1); settings_save(); }
}
/* the step's picture, in the box a..b: what to press, moving */
static void lbp_welcome_art(ImDrawList *dl, ImFont *f, int pg, ImVec2 a, ImVec2 b, float t) {
	using namespace look;
	const float w = b.x - a.x, h = b.y - a.y, cy = (a.y + b.y) * 0.5f, k = fminf(h * 0.24f, w * 0.075f);
	const ImVec2 L(a.x + w * 0.27f, cy), R(a.x + w * 0.74f, cy + h * 0.06f); const float pw = fminf(w * 0.36f, h * 1.45f);
	dl->AddLine(ImVec2(a.x + w * 0.5f, a.y + h * 0.08f), ImVec2(a.x + w * 0.5f, b.y - h * 0.08f), col(THREAD, 0.35f), 2);   /* (the two halves: keys and mouse | controller) */
	if (pg == 0) {
		const int lit = (int)(t * 1.7f) % 4; const float jump = fmodf(t, 2.4f) < 0.35f ? 1.f : 0.f;
		key(dl, f, ImVec2(L.x - k * 0.5f, L.y - k * 1.55f), k, k, "W", lit == 0); key(dl, f, ImVec2(L.x - k * 1.6f, L.y - k * 0.45f), k, k, "A", lit == 1);
		key(dl, f, ImVec2(L.x - k * 0.5f, L.y - k * 0.45f), k, k, "S", lit == 2); key(dl, f, ImVec2(L.x + k * 0.6f, L.y - k * 0.45f), k, k, "D", lit == 3);
		key(dl, f, ImVec2(L.x + k * 1.9f, L.y - k * 1.55f), k, k, "R", fmodf(t + 1.2f, 2.4f) < 0.5f);
		key(dl, f, ImVec2(L.x - k * 2.2f, L.y + k * 0.8f), k * 4.4f, k * 0.9f, "Space", jump);
		const float an = lit * 1.5708f;
		pad(dl, f, R, pw, lit == 1 ? -1.f : lit == 3 ? 1.f : 0.f, lit == 0 ? -1.f : lit == 2 ? 1.f : 0.f, 0, 0, (jump > 0 ? P_A : 0) | P_LS | (fmodf(t + 1.2f, 2.4f) < 0.5f ? P_RB : 0)); (void)an;
	} else if (pg == 1) {
		const float ph = fmodf(t, 3.2f); const bool front = ph < 1.6f; const float u = fmodf(ph, 1.6f), hit = u > 0.8f && u < 1.25f ? 1.f : 0.f;
		const ImVec2 s0(a.x + w * 0.05f, cy - h * 0.34f), s1(a.x + w * 0.32f, cy + h * 0.3f);   /* a screen, the pointer going to a spot on it */
		dl->AddRectFilled(ImVec2(s0.x + 4, s0.y + 6), ImVec2(s1.x + 4, s1.y + 6), IM_COL32(0, 0, 0, 45), k * 0.2f);
		dl->AddRectFilled(s0, s1, col(front ? 0x2B8AA3 : 0x1F5F70), k * 0.2f); dl->AddRect(s0, s1, col(INK, 0.8f), k * 0.2f, 0, 2.5f);
		const ImVec2 spot(s0.x + (s1.x - s0.x) * (front ? 0.62f : 0.38f), s0.y + (s1.y - s0.y) * (front ? 0.45f : 0.6f)), from(s0.x + (s1.x - s0.x) * 0.2f, s1.y - 6);
		const float go = ease(u / 0.8f); const ImVec2 at(from.x + (spot.x - from.x) * go, from.y + (spot.y - from.y) * go);
		if (hit > 0) { const float r = k * (0.2f + 1.2f * (u - 0.8f) / 0.45f), al = 1 - (u - 0.8f) / 0.45f;
			if (front) dl->AddCircle(spot, r, col(ORANGE, al), 32, 4); else { ImVec2 q[40]; for (int i = 0; i < 40; i++) q[i] = ImVec2(spot.x + cosf(i * 0.157f) * r, spot.y + sinf(i * 0.157f) * r); dash_poly(dl, q, 40, true, 7, 6, 4, col(TEAL, al)); } }
		pointer(dl, at, k * 0.75f);
		mouse(dl, ImVec2(a.x + w * 0.41f, cy), h * 0.62f, front ? hit : 0, front ? 0 : hit);
		pad(dl, f, R, pw, 0, 0, sinf(t * 2.0f), cosf(t * 2.0f) * 0.6f, P_LT | (hit > 0 ? (front ? P_B : P_A) : 0));
	} else if (pg == 2) {
		const float an = 0.3f * sinf(t * 1.25f), shake = fmodf(t, 5.0f) > 4.2f ? 1.f : 0.f;
		const float vw = fminf(w * 0.26f, h * 1.5f); const ImVec2 vc(a.x + w * 0.5f, cy);
		key(dl, f, ImVec2(a.x + w * 0.04f, cy - k * 1.0f), k * 2.1f, k, "Shift", 1); 
		key(dl, f, ImVec2(a.x + w * 0.04f + k * 0.2f, cy + k * 0.3f), k, k, "A", an < -0.12f); key(dl, f, ImVec2(a.x + w * 0.04f + k * 1.3f, cy + k * 0.3f), k, k, "D", an > 0.12f);
		key(dl, f, ImVec2(a.x + w * 0.04f + k * 2.4f, cy - k * 1.0f), k * 1.6f, k, "Ctrl", shake);
		const int v0 = dl->VtxBuffer.Size;
		ui::vita(dl, ImVec2(vc.x - vw * 0.5f, vc.y - vw * 0.5f * 280 / 600), vw, col(INK, 0.9f), col(TEAL), 12, 2);
		turn_from(dl, v0, an + (shake > 0 ? 0.08f * sinf(t * 60) : 0), vc);
		pad(dl, f, ImVec2(a.x + w * 0.82f, R.y), pw * 0.8f, sinf(t * 1.25f), 0, 0, 0, P_RT | P_LS | (shake > 0 ? P_LT : 0));
	} else {
		const float pulse = 0.5f + 0.5f * sinf(t * 3.0f);
		/* the keys above, what the menu holds as a row of buttons below them (the left half); the controller's PS / Xbox
		 * button glowing on the right */
		const float ky = a.y + h * 0.3f - k * 0.6f;
		key(dl, f, ImVec2(L.x - k * 2.0f, ky), k * 1.7f, k * 1.2f, "F10", pulse > 0.5f); key(dl, f, ImVec2(L.x + k * 0.3f, ky), k * 1.5f, k * 1.2f, "Esc", pulse <= 0.5f);
		pad(dl, f, R, pw, 0, 0, 0, 0, pulse > 0.3f ? P_GUIDE : 0);
		static const int ics[7] = {IC_GEAR, IC_PICTURE, IC_PAD, IC_GLOBE, IC_ONLINE, IC_STAR, IC_HELP};   /* (what is in there) */
		for (int i = 0; i < 7; i++) { const ImVec2 c(L.x + (i - 3) * fminf(w * 0.062f, k * 1.05f), a.y + h * 0.74f); const float bob = 3 * sinf(t * 2 + i * 0.8f);
			dl->AddCircleFilled(ImVec2(c.x + 2, c.y + 4 + bob), k * 0.42f, IM_COL32(0, 0, 0, 40)); dl->AddCircleFilled(ImVec2(c.x, c.y + bob), k * 0.42f, col(i & 1 ? TEAL : ORANGE));
			icon(dl, ics[i], ImVec2(c.x, c.y + bob), k * 0.24f, IM_COL32(255, 248, 235, 255)); }
	}
}
static float g_lbp_welcome_over;   /* how much taller than the window the card was (its picture gives that up) */
static void build_lbp_welcome(void) {
	using namespace look;
	ImGuiIO &io = ImGui::GetIO(); const float em = ImGui::GetFontSize(); const float t = (float)ImGui::GetTime();
	if (g_lbp_welcome_t0 < 0 || t - g_lbp_welcome_t0 < 0) g_lbp_welcome_t0 = t;
	const float since = t - (float)g_lbp_welcome_t0;
	scene(ImGui::GetBackgroundDrawList(), io.DisplaySize.x, io.DisplaySize.y, t, clamp01(since / 1.3f));
	ImFont *hand = g_hand ? g_hand : ImGui::GetFont();
	const float W = io.DisplaySize.x - 4 * em < 50 * em ? io.DisplaySize.x - 4 * em : 50 * em, drop = 1 - spring((since - 0.45f) / 0.75f);
	ImGui::SetNextWindowPos(ImVec2(io.DisplaySize.x * 0.5f, io.DisplaySize.y * (g_lbp_welcome_over > 0 ? 0.5f : 0.47f) - drop * io.DisplaySize.y), ImGuiCond_Always, ImVec2(0.5f, 0.5f));
	ImGui::SetNextWindowSize(ImVec2(W, 0), ImGuiCond_Always);
	ImGui::PushStyleVar(ImGuiStyleVar_WindowPadding, ImVec2(em * 2.2f, em * 1.9f)); ImGui::PushStyleVar(ImGuiStyleVar_WindowBorderSize, 0);
	ImGui::PushStyleColor(ImGuiCol_Text, v4(INK)); ImGui::PushStyleColor(ImGuiCol_TextDisabled, v4(INK, 0.62f));
	ImGui::PushStyleColor(ImGuiCol_Button, v4(PAPER_D)); ImGui::PushStyleColor(ImGuiCol_ButtonHovered, v4(0xEADCC0)); ImGui::PushStyleColor(ImGuiCol_ButtonActive, v4(0xD8C7A5));
	ImGui::PushStyleColor(ImGuiCol_NavCursor, v4(ORANGE));
	ImGui::Begin("##lbpw", nullptr, ImGuiWindowFlags_NoTitleBar | ImGuiWindowFlags_NoResize | ImGuiWindowFlags_NoMove | ImGuiWindowFlags_NoCollapse | ImGuiWindowFlags_NoSavedSettings | ImGuiWindowFlags_NoScrollbar | ImGuiWindowFlags_AlwaysAutoResize | ImGuiWindowFlags_NoBackground);
	ImDrawList *dl = ImGui::GetWindowDrawList();
	{ const ImVec2 p = ImGui::GetWindowPos(), z = ImGui::GetWindowSize(); paper(dl, p, ImVec2(p.x + z.x, p.y + z.y), em); }
	enum { NP = 4 }; int &pg = g_lbp_welcome_page; if (pg < 0) pg = 0; if (pg >= NP) pg = NP - 1;
	const float iw = ImGui::GetContentRegionAvail().x;
	{	/* the title, by hand, and the steps as buttons sewn on at the right */
		const ImVec2 p = ImGui::GetCursorScreenPos(); const float ts = em * 2.3f;
		dl->AddText(hand, ts, ImVec2(p.x + 2, p.y + 3), IM_COL32(0, 0, 0, 30), L(lbpw::PC_OB_TITLE)); dl->AddText(hand, ts, p, col(INK), L(lbpw::PC_OB_TITLE));
		for (int i = 0; i < NP; i++) {
			const ImVec2 c(p.x + iw - em * 0.6f - (NP - 1 - i) * em * 1.55f, p.y + ts * 0.55f);
			if (i == pg) craftload::button(dl, c, em * 0.62f, t * 0.6f, ORANGE, ORANGE_D, em / 30.0f);
			else { dl->AddCircleFilled(c, em * 0.42f, col(i < pg ? TEAL : PAPER_D)); dl->AddCircle(c, em * 0.42f, col(THREAD, 0.8f), 20, 1.5f); }
		}
		ImGui::Dummy(ImVec2(iw, ts * 1.12f));
	}
	ImGui::PushStyleColor(ImGuiCol_Text, v4(INK, 0.7f)); ImGui::TextWrapped("%s", L(lbpw::PC_OB_SUB)); ImGui::PopStyleColor();
	ImGui::Dummy(ImVec2(0, em * 0.5f));
	static const int titles[NP] = {lbpw::PC_OB_MOVE, lbpw::PC_H_TOUCH, lbpw::H_TILT, lbpw::PC_OB_MENU};
	{	const ImVec2 p = ImGui::GetCursorScreenPos(); const float ts = em * 1.65f; char b[96]; snprintf(b, sizeof b, "%d. %s", pg + 1, L(titles[pg]));
		dl->AddText(hand, ts, p, col(ORANGE_D), b); ImGui::Dummy(ImVec2(iw, ts * 1.15f)); }
	{	/* the picture, on a sheet of felt */
		const ImVec2 p = ImGui::GetCursorScreenPos(); const float ah = fmaxf(em * 5.5f, fminf(em * 11.5f, io.DisplaySize.y * 0.3f) - g_lbp_welcome_over);   /* (smaller when the card wouldn't fit the window: g_lbp_welcome_over, the last frame's overflow) */
		dl->AddRectFilled(ImVec2(p.x + 3, p.y + 5), ImVec2(p.x + iw + 3, p.y + ah + 5), IM_COL32(0, 0, 0, 30), em * 0.6f);
		dl->AddRectFilled(p, ImVec2(p.x + iw, p.y + ah), col(0xFBF4E6), em * 0.6f);
		stitched_rect(dl, p, ImVec2(p.x + iw, p.y + ah), em * 0.6f, em * 0.35f, em * 0.45f, 1.6f, col(THREAD, 0.45f));
		lbp_welcome_art(dl, ImGui::GetFont(), pg, ImVec2(p.x + em * 0.6f, p.y + em * 0.5f), ImVec2(p.x + iw - em * 0.6f, p.y + ah - em * 0.4f), t);
		ImGui::Dummy(ImVec2(iw, ah));
	}
	ImGui::Dummy(ImVec2(0, em * 0.5f));
	auto pad_l = [](int a) { return pad_input_label(window_pad_input(a)); };
	char b[400];
	if (pg == NP - 1) ImGui::TextWrapped("%s", L(lbpw::PC_OB_MENU_A));
	else if (ImGui::BeginTable("ob", 2, ImGuiTableFlags_SizingStretchSame)) {
		auto head = [&](int ic, const char *s) {   /* a column's heading: its icon on a felt dot, then the words */
			const ImVec2 p = ImGui::GetCursorScreenPos(); const float r = em * 0.62f;
			dl->AddCircleFilled(ImVec2(p.x + r, p.y + r), r, col(ic == IC_KEYS ? ORANGE : TEAL)); icon(dl, ic, ImVec2(p.x + r, p.y + r), r * 0.56f, IM_COL32(255, 248, 235, 255));
			ImGui::Dummy(ImVec2(r * 2, r * 2)); ImGui::SameLine(0, em * 0.5f); ImGui::SetCursorPosY(ImGui::GetCursorPosY() + r - ImGui::GetTextLineHeight() * 0.5f);
			ImGui::PushStyleColor(ImGuiCol_Text, v4(ORANGE_D)); ImGui::TextUnformatted(s); ImGui::PopStyleColor();
		};
		ImGui::TableNextRow(); ImGui::TableNextColumn(); head(IC_KEYS, L(lbpw::PC_OB_KEYS)); ImGui::TableNextColumn(); head(IC_PAD, L(lbpw::PC_C_PAD));
		ImGui::TableNextRow(); ImGui::TableNextColumn();
		/* a legend line: the key (or button) as a little cap, then what it does -- the keys as bound now */
		auto cap = [&](const char *k, const char *what) {
			const ImVec2 ts = ImGui::CalcTextSize(k); const ImVec2 p = ImGui::GetCursorScreenPos(); const float h = ImGui::GetTextLineHeight() + em * 0.3f, w = ts.x + em * 0.9f;
			dl->AddRectFilled(ImVec2(p.x, p.y + em * 0.12f), ImVec2(p.x + w, p.y + h + em * 0.12f), col(0xC9B48F), em * 0.3f);
			dl->AddRectFilled(p, ImVec2(p.x + w, p.y + h), col(0xFFFBF2), em * 0.3f); dl->AddRect(p, ImVec2(p.x + w, p.y + h), col(INK, 0.35f), em * 0.3f);
			dl->AddText(ImVec2(p.x + em * 0.45f, p.y + em * 0.15f), col(INK), k);
			ImGui::Dummy(ImVec2(w, h + em * 0.12f)); ImGui::SameLine(0, em * 0.5f); ImGui::SetCursorPosY(ImGui::GetCursorPosY() + em * 0.15f); ImGui::TextUnformatted(what);
		};
		auto kk = [](int i) { const char *k = window_kb_key_name(i); return k && *k ? k : "—"; };
		auto pk = [](int i) { return pad_input_label(window_pad_input(i - 4)); };
		if (pg == 0) {
			char w4[64]; snprintf(w4, sizeof w4, "%s %s %s %s", kk(0), kk(2), kk(1), kk(3));
			cap(w4, L(lbpw::PC_A_MOVE)); cap(kk(4), L(lbpw::PC_A_JUMP)); cap(kk(9), L(lbpw::PC_A_GRAB));
			char se[64]; snprintf(se, sizeof se, "%s / %s", kk(10), kk(11)); cap(se, "Start / Select");
			ImGui::PushStyleColor(ImGuiCol_Text, v4(INK, 0.65f)); ImGui::TextWrapped("%s", L(lbpw::PC_H_KEYS_B)); ImGui::PopStyleColor();
		}
		else if (pg == 1) { ImGui::TextWrapped("%s", L(lbpw::PC_H_TOUCH_A)); ImGui::TextWrapped("%s: %s", L(lbpw::H_L2), L(lbpw::PC_H_REAR_A)); }
		else { ImGui::TextWrapped("%s", L(lbpw::PC_H_TILT_A)); ImGui::TextWrapped("%s: %s", L(lbpw::H_SHAKE), L(lbpw::PC_H_SHAKE_A)); }
		ImGui::TableNextColumn();
		if (pg == 0) { cap(L(lbpw::PC_LSTICK), L(lbpw::PC_A_MOVE)); cap(pk(4), L(lbpw::PC_A_JUMP)); cap(pk(9), L(lbpw::PC_A_GRAB)); }
		else if (pg == 1) ImGui::TextWrapped("%s", L(lbpw::PC_OB_PAD_TOUCH));
		else { ImGui::TextWrapped("%s", L(lbpw::PC_P_TILT)); ImGui::PushStyleColor(ImGuiCol_Text, v4(INK, 0.65f)); ImGui::TextWrapped("%s", L(lbpw::PC_H_TILT_B)); ImGui::PopStyleColor(); }
		ImGui::EndTable();
	}
	ImGui::Dummy(ImVec2(0, em * 0.9f));
	const bool nav_ok = !ImGui::IsAnyItemActive();   /* the arrow keys, the D-pad, LB / RB step too */
	if (nav_ok && (ImGui::IsKeyPressed(ImGuiKey_RightArrow, false) || ImGui::IsKeyPressed(ImGuiKey_GamepadR1, false)) && pg < NP - 1) pg++;
	if (nav_ok && (ImGui::IsKeyPressed(ImGuiKey_LeftArrow, false) || ImGui::IsKeyPressed(ImGuiKey_GamepadL1, false)) && pg > 0) pg--;
	const ImVec2 bpad(em * 1.2f, em * 0.55f);
	ImGui::PushStyleVar(ImGuiStyleVar_FramePadding, bpad); ImGui::PushStyleVar(ImGuiStyleVar_FrameRounding, em * 0.6f);
	if (pg > 0) { if (ImGui::Button(L(lbpw::PC_OB_BACK))) pg--; } else ImGui::Dummy(ImVec2(1, ImGui::GetFrameHeight()));
	const bool last = pg == NP - 1; const char *go = last ? L(lbpw::PC_OB_PLAY) : L(lbpw::PC_OB_NEXT);
	const float gw = ImGui::CalcTextSize(go).x + bpad.x * 2;
	ImGui::SameLine(ImGui::GetWindowContentRegionMax().x - gw);
	if (ImGui::IsWindowAppearing() || g_lbp_welcome == 1) { ImGui::SetKeyboardFocusHere(); g_lbp_welcome = 2; }
	ImGui::PushStyleColor(ImGuiCol_Button, v4(ORANGE)); ImGui::PushStyleColor(ImGuiCol_ButtonHovered, v4(0xF06A4E)); ImGui::PushStyleColor(ImGuiCol_ButtonActive, v4(ORANGE_D)); ImGui::PushStyleColor(ImGuiCol_Text, v4(0xFFFFFF));
	const bool pressed = ImGui::Button(go);
	{ const ImVec2 q0 = ImGui::GetItemRectMin(), q1 = ImGui::GetItemRectMax(); stitched_rect(dl, q0, q1, em * 0.6f, em * 0.22f, em * 0.4f, 1.5f, col(CREAM, 0.8f)); }
	ImGui::PopStyleColor(4); ImGui::PopStyleVar(2);
	if (pressed) {
		if (last) { lbp_welcome_done(); overlay_close(); lbp_toast_hint(0); }
		else { pg++; g_lbp_welcome = 1; }
	}
	{ const float over = ImGui::GetWindowSize().y - (ImGui::GetIO().DisplaySize.y - ImGui::GetFontSize() * 1.5f); g_lbp_welcome_over = fminf(ImGui::GetFontSize() * 6, fmaxf(0, g_lbp_welcome_over + over)); }   /* (next frame's picture: the card fits) */
	ImGui::End();
	ImGui::PopStyleColor(6); ImGui::PopStyleVar(2);
}
enum { LT_GENERAL, LT_PICTURE, LT_CONTROLS, LT_COMMUNITY, LT_ONLINE, LT_TWEAKS, LT_HELP, LT_N };
/* the menu: over the craft scene (the paused game gone behind it), a panel of felt -- the game's name by hand, Paused, Back
 * to the game; the pages as felt tags down the side, each with its icon, the chosen one orange and sewn on; the page on
 * darker felt, its icon, title and what it holds at the top */
static double g_lbp_open_t0 = -1;
static void build_lbp(void) {
	using namespace look;
	ImGuiIO &io = ImGui::GetIO(); const float em = ImGui::GetFontSize(); const float t = (float)ImGui::GetTime();
	prefs_load(); lbp_started(); lbp_take_pick();
	if (g_lbp_welcome) { build_lbp_welcome(); g_lbp_open_t0 = -1; return; }
	if (g_lbp_tab_first) { g_lbp_tab_first = 0; g_lbp_tab_req = LT_HELP; }
	if (g_lbp_tab_req >= 0) { g_lbp_tab = g_lbp_tab_req; g_lbp_tab_req = -1; }
	{	static int last_frame = -10; const int fr = ImGui::GetFrameCount(); if (fr - last_frame > 2) g_lbp_open_t0 = t; last_frame = fr; }   /* (opened anew: the scene rises again) */
	const float since = t - (float)g_lbp_open_t0;
	ImDrawList *bg = ImGui::GetBackgroundDrawList();
	scene(bg, io.DisplaySize.x, io.DisplaySize.y, t, clamp01(since / 0.9f));
	bg->AddRectFilled(ImVec2(0, 0), io.DisplaySize, IM_COL32(8, 14, 18, (int)(110 * clamp01(since / 0.5f))));
	ImFont *hand = g_hand ? g_hand : ImGui::GetFont();
	const float W = io.DisplaySize.x - 2 * em < 56 * em ? io.DisplaySize.x - 2 * em : 56 * em;
	const float H = io.DisplaySize.y - 2 * em < 38 * em ? io.DisplaySize.y - 2 * em : 38 * em, drop = 1 - spring(since / 0.55f);
	ImGui::SetNextWindowPos(ImVec2(io.DisplaySize.x * 0.5f, io.DisplaySize.y * 0.5f + drop * em * 6), ImGuiCond_Always, ImVec2(0.5f, 0.5f));
	ImGui::SetNextWindowSize(ImVec2(W, H), ImGuiCond_Always);
	/* the craft palette on ImGui's own controls */
	ImGui::PushStyleVar(ImGuiStyleVar_WindowPadding, ImVec2(em * 1.5f, em * 1.2f)); ImGui::PushStyleVar(ImGuiStyleVar_WindowBorderSize, 0); ImGui::PushStyleVar(ImGuiStyleVar_ChildBorderSize, 0);
	ImGui::PushStyleVar(ImGuiStyleVar_FrameRounding, em * 0.45f); ImGui::PushStyleVar(ImGuiStyleVar_ChildRounding, em * 0.7f); ImGui::PushStyleVar(ImGuiStyleVar_FrameBorderSize, 1.0f);   /* (a box on felt: its edge shows) */
	const struct { ImGuiCol c; ImVec4 v; } pal[] = {
		{ImGuiCol_Text, v4(CREAM)}, {ImGuiCol_TextDisabled, v4(CREAM, 0.58f)}, {ImGuiCol_FrameBg, v4(FELT_L)}, {ImGuiCol_FrameBgHovered, v4(FELT_H)}, {ImGuiCol_FrameBgActive, v4(FELT_H)},
		{ImGuiCol_Button, v4(FELT_L)}, {ImGuiCol_ButtonHovered, v4(FELT_H)}, {ImGuiCol_ButtonActive, v4(TEAL_D)}, {ImGuiCol_CheckMark, v4(YELLOW)},
		{ImGuiCol_SliderGrab, v4(ORANGE)}, {ImGuiCol_SliderGrabActive, v4(0xF06A4E)}, {ImGuiCol_Header, v4(ORANGE, 0.55f)}, {ImGuiCol_HeaderHovered, v4(ORANGE, 0.4f)}, {ImGuiCol_HeaderActive, v4(ORANGE, 0.7f)},
		{ImGuiCol_TableBorderLight, v4(CREAM, 0.12f)}, {ImGuiCol_TableRowBgAlt, v4(0xFFFFFF, 0.025f)}, {ImGuiCol_PopupBg, v4(FELT)}, {ImGuiCol_Border, v4(CREAM, 0.28f)},
		{ImGuiCol_ChildBg, v4(0, 0)}, {ImGuiCol_NavCursor, v4(YELLOW)}, {ImGuiCol_ScrollbarBg, v4(0, 0)}, {ImGuiCol_ScrollbarGrab, v4(CREAM, 0.25f)}, {ImGuiCol_TableHeaderBg, v4(FELT_L)}};
	for (auto &p : pal) ImGui::PushStyleColor(p.c, p.v);
	ImGui::Begin("##lbp", nullptr, ImGuiWindowFlags_NoTitleBar | ImGuiWindowFlags_NoResize | ImGuiWindowFlags_NoMove | ImGuiWindowFlags_NoCollapse | ImGuiWindowFlags_NoSavedSettings | ImGuiWindowFlags_NoScrollbar | ImGuiWindowFlags_NoBackground);
	ImDrawList *dl = ImGui::GetWindowDrawList();
	const ImVec2 wp = ImGui::GetWindowPos(), ws = ImGui::GetWindowSize();
	felt(dl, wp, ImVec2(wp.x + ws.x, wp.y + ws.y), em * 0.9f, FELT, FELT_D, em);
	{	/* the header: a felt star on a thread, the name by hand, Paused; Back to the game, an orange felt button */
		const ImVec2 p = ImGui::GetCursorScreenPos(); const float ts = em * 2.0f, sw = 0.15f * sinf(t * 1.4f);
		craftload::star(dl, ImVec2(p.x + em * 0.9f + sinf(sw) * em * 0.4f, p.y + ts * 0.55f), em * 0.85f, sw * 2, col(YELLOW), col(THREAD), em / 30.0f);
		dl->AddText(hand, ts, ImVec2(p.x + em * 2.3f + 2, p.y + 3), IM_COL32(0, 0, 0, 70), "LittleBigPlanet"); dl->AddText(hand, ts, ImVec2(p.x + em * 2.3f, p.y), col(CREAM), "LittleBigPlanet");
		const float tw = hand->CalcTextSizeA(ts, FLT_MAX, 0, "LittleBigPlanet").x;
		ImGui::Dummy(ImVec2(em * 2.3f + tw, ts * 1.05f)); ImGui::SameLine(0, em * 0.8f); ImGui::SetCursorPosY(ImGui::GetCursorPosY() + ts * 0.32f);
		ui::chip(thorlang::tr(thorlang::PAUSED), v4(YELLOW));
		const char *back = L(lbpw::TO_GAME); const ImVec2 bp(em * 1.1f, em * 0.5f); const float rw = ImGui::CalcTextSize(back).x + bp.x * 2;
		ImGui::SameLine(ImGui::GetWindowContentRegionMax().x - rw); ImGui::SetCursorPosY(ImGui::GetCursorPosY() - ts * 0.18f);
		ImGui::PushStyleVar(ImGuiStyleVar_FramePadding, bp);
		ImGui::PushStyleColor(ImGuiCol_Button, v4(ORANGE)); ImGui::PushStyleColor(ImGuiCol_ButtonHovered, v4(0xF06A4E)); ImGui::PushStyleColor(ImGuiCol_ButtonActive, v4(ORANGE_D)); ImGui::PushStyleColor(ImGuiCol_Text, v4(0xFFFFFF));
		const bool b = ImGui::Button(back);
		stitched_rect(dl, ImGui::GetItemRectMin(), ImGui::GetItemRectMax(), em * 0.45f, em * 0.2f, em * 0.38f, 1.5f, col(CREAM, 0.85f));
		ImGui::PopStyleColor(4); ImGui::PopStyleVar();
		if (b) overlay_close();
	}
	ImGui::Dummy(ImVec2(0, em * 0.25f));
	const bool restart = lbp_need_restart();
	const float foot = ImGui::GetFrameHeightWithSpacing() * (restart ? 2.0f : 1.0f) + em * 0.9f;
	static const int names[LT_N] = {lbpw::TAB_GENERAL, lbpw::TAB_PICTURE, lbpw::PC_TAB_CONTROLS, lbpw::COMMUNITY, lbpw::TAB_ONLINE, lbpw::TAB_MORE, lbpw::TAB_HELP};
	static const int subs[LT_N] = {lbpw::PC_SUB_GENERAL, lbpw::PC_SUB_PICTURE, lbpw::PC_SUB_CONTROLS, lbpw::PC_SUB_COMMUNITY, lbpw::PC_SUB_ONLINE, lbpw::PC_SUB_TWEAKS, lbpw::PC_SUB_HELP};
	static const int icons[LT_N] = {IC_GEAR, IC_PICTURE, IC_PAD, IC_GLOBE, IC_ONLINE, IC_STAR, IC_HELP};
	static bool focus_page;
	/* Circle / B with nothing held open (a text field, a list, the moon's question): back to the game, as Esc does */
	if (!ImGui::IsAnyItemActive() && !ImGui::IsPopupOpen("", ImGuiPopupFlags_AnyPopupId | ImGuiPopupFlags_AnyPopupLevel) && ImGui::IsKeyPressed(ImGuiKey_GamepadFaceRight, false)) overlay_close();
	if (!ImGui::IsAnyItemActive()) {   /* L1 / R1, or Ctrl+Tab: the tabs in turn */
		int step = 0;
		if (ImGui::IsKeyPressed(ImGuiKey_GamepadL1, false) || (io.KeyCtrl && io.KeyShift && ImGui::IsKeyPressed(ImGuiKey_Tab, false))) step = -1;
		if (ImGui::IsKeyPressed(ImGuiKey_GamepadR1, false) || (io.KeyCtrl && !io.KeyShift && ImGui::IsKeyPressed(ImGuiKey_Tab, false))) step = 1;
		if (step) { g_lbp_tab = (g_lbp_tab + step + LT_N) % LT_N; focus_page = true; }
	}
	ImGui::BeginChild("nav", ImVec2(em * 12, -foot), 0, ImGuiWindowFlags_NoScrollbar);
	for (int i = 0; i < LT_N; i++) {   /* the tags: felt, the chosen one orange and sewn on, a little to the right */
		const bool on = g_lbp_tab == i;
		const ImVec2 p0 = ImGui::GetCursorScreenPos(); const float h = em * 2.35f, w = ImGui::GetContentRegionAvail().x;
		ImGui::PushID(i);
		if (ImGui::InvisibleButton("sec", ImVec2(w, h))) g_lbp_tab = i;
		const bool hov = ImGui::IsItemHovered() || ImGui::IsItemFocused();
		ImDrawList *nd = ImGui::GetWindowDrawList(); const float dx = on ? em * 0.35f : hov ? em * 0.15f : 0;
		const ImVec2 a(p0.x + dx, p0.y + em * 0.12f), b(p0.x + w - em * 0.2f + dx * 0.3f, p0.y + h - em * 0.12f);
		if (on) felt(nd, a, b, em * 0.55f, ORANGE, ORANGE_D, em * 0.7f, 1, true, CREAM);
		else if (hov) nd->AddRectFilled(a, b, col(FELT_H, 0.85f), em * 0.55f);
		const float ir = em * 0.55f; const ImVec2 ic(a.x + em * 1.15f, (a.y + b.y) * 0.5f);
		icon(nd, icons[i], ic, ir, on ? IM_COL32(255, 250, 240, 255) : col(CREAM, hov ? 0.95f : 0.7f));
		nd->AddText(ImVec2(a.x + em * 2.25f, (a.y + b.y) * 0.5f - ImGui::GetTextLineHeight() * 0.5f), on ? IM_COL32(255, 255, 255, 255) : col(CREAM, hov ? 1 : 0.82f), L(names[i]));
		ImGui::PopID();
	}
	ImGui::EndChild();
	ImGui::SameLine(0, em * 0.8f);
	{	/* the page, on darker felt */
		const ImVec2 p = ImGui::GetCursorScreenPos(); const ImVec2 z(ImGui::GetContentRegionAvail().x, ImGui::GetContentRegionAvail().y - foot);
		dl->AddRectFilled(p, ImVec2(p.x + z.x, p.y + z.y), col(FELT_D, 0.92f), em * 0.7f);
		stitched_rect(dl, p, ImVec2(p.x + z.x, p.y + z.y), em * 0.7f, em * 0.3f, em * 0.45f, 1.4f, col(CREAM, 0.22f));
	}
	ImGui::PushStyleVar(ImGuiStyleVar_WindowPadding, ImVec2(em * 1.3f, em * 1.0f));
	ImGui::BeginChild("page", ImVec2(0, -foot), ImGuiChildFlags_AlwaysUseWindowPadding);
	{	/* its heading: the icon on an orange felt dot, the title by hand, what the page holds */
		ImDrawList *pd = ImGui::GetWindowDrawList(); const ImVec2 p = ImGui::GetCursorScreenPos(); const float r = em * 1.05f, ts = em * 1.55f;
		pd->AddCircleFilled(ImVec2(p.x + r + 2, p.y + r + 4), r, IM_COL32(0, 0, 0, 60)); pd->AddCircleFilled(ImVec2(p.x + r, p.y + r), r, col(ORANGE));
		ImVec2 q[40]; for (int i = 0; i < 40; i++) q[i] = ImVec2(p.x + r + cosf(i * 0.157f) * r * 0.82f, p.y + r + sinf(i * 0.157f) * r * 0.82f);
		dash_poly(pd, q, 40, true, em * 0.3f, em * 0.22f, 1.4f, col(CREAM, 0.8f));
		icon(pd, icons[g_lbp_tab], ImVec2(p.x + r, p.y + r), r * 0.52f, IM_COL32(255, 250, 240, 255));
		pd->AddText(hand, ts, ImVec2(p.x + r * 2 + em * 0.7f, p.y - ts * 0.08f), col(CREAM), L(names[g_lbp_tab]));
		pd->AddText(ImVec2(p.x + r * 2 + em * 0.7f, p.y + ts * 0.98f), col(CREAM, 0.6f), L(subs[g_lbp_tab]));
		ImGui::Dummy(ImVec2(0, r * 2 + em * 0.6f));
	}
	if (focus_page) { ImGui::SetKeyboardFocusHere(); focus_page = false; }
	static void (*const pages[LT_N])(void) = {lbp_general, lbp_picture, lbp_controls, lbp_community, lbp_online, lbp_tweaks, lbp_help};
	pages[g_lbp_tab]();
	ImGui::EndChild();
	ImGui::PopStyleVar();
	ImGui::Dummy(ImVec2(0, em * 0.15f));
	if (restart) {
		if (ui::primary_button(L(lbpw::RESTART))) lbp_relaunch();
		ImGui::SameLine(); ImGui::TextDisabled("%s", L(lbpw::LOSS));
	}
	{ char nav[256]; lbp_nav_hint(nav, sizeof nav); ImGui::AlignTextToFramePadding(); ImGui::TextDisabled("%s", nav); }
	const char *quit = L(lbpw::PC_QUIT); float qw = ImGui::CalcTextSize(quit).x + ImGui::GetStyle().FramePadding.x * 2;
	ImGui::SameLine(ImGui::GetWindowContentRegionMax().x - qw);
	ImGui::PushStyleColor(ImGuiCol_Text, v4(0xF08A70));
	if (ImGui::Button(quit)) g_want_quit = true;
	ImGui::PopStyleColor();
	ImGui::End();
	ImGui::PopStyleColor((int)(sizeof pal / sizeof *pal)); ImGui::PopStyleVar(6);
}
