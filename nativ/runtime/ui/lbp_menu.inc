/* LittleBigPlanet's menu on a computer (Windows, the Mac): what the Thor's bottom screen holds (android/thor/FeltPadView.java),
 * as the full menu, in the game's language (lbp_words.h, the Thor's own words and a computer's), over the same settings keys
 * the Thor's screen writes -- so a level, a room code or a name means the same on either. Included by overlay.cpp; on with
 * window_lbp_pc() (RECOMP_LBP_MENU=1, not on the Thor). Nativ's own menu stays behind "Advanced settings" (keys, buttons). */
#include "lbp_words.h"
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
static int g_lbp_lang0 = -1, g_lbp_dht0 = -1; static char g_lbp_id0[32];   /* what the game started with: a change asks for the restart */
static void lbp_started(void) {
	if (g_lbp_dht0 >= 0) return;
	g_lbp_lang0 = lbp_lang(); g_lbp_dht0 = settings_int("online_dht", 0); settings_str("online_id", "", g_lbp_id0, sizeof g_lbp_id0);
}
static int lbp_lang_chosen(void) {
	char b[32]; settings_str("game_language", "auto", b, sizeof b);
	for (int i = 0; i < lbpw::NLANG; i++) if (!strcmp(b, lbpw::KEYS[i])) return i;
	return lbp_lang();
}
static bool lbp_need_restart(void) {
	lbp_started(); char id[32]; settings_str("online_id", "", id, sizeof id);
	return lbp_lang_chosen() != g_lbp_lang0 || settings_int("online_dht", 0) != g_lbp_dht0 || strcmp(id, g_lbp_id0) != 0;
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
	if (!ui::rows_begin("o")) return;
	lbp_row(L(lbpw::INTERNET), L(lbpw::INTERNET_NOTE)); lbp_check("dht", "online_dht", 0);
	lbp_row(L(lbpw::NOW));
	{	static OnlineStatus st; static double at = -1; const double now = ImGui::GetTime();
		if (at < 0 || now - at > 0.5) { online_status(&st); at = now; }
		char b[96]; snprintf(b, sizeof b, L(lbpw::LINKED), st.linked);
		const char *net = g_lbp_dht0 == 0 ? L(lbpw::NET_OFF) : st.pub[0] ? L(lbpw::NET_READY) : L(lbpw::NET_LOOKING);
		ImGui::TextUnformatted(b); ImGui::TextDisabled("%s", net);
	}
	lbp_row(L(lbpw::ROOM), L(lbpw::ROOM_NOTE));
	lbp_text_field("room", "lbp_room", 16, true);
	{ char r[40]; settings_str("lbp_room", "", r, sizeof r); if (!r[0]) ImGui::TextDisabled("%s", L(lbpw::EVERYONE)); }
	lbp_row(L(lbpw::MY_NAME), L(lbpw::MY_NAME_NOTE));
	lbp_text_field("name", "online_id", 10, false);
	lbp_row(L(lbpw::NAME_TAGS), L(lbpw::NAME_TAGS_NOTE)); lbp_check("names", "thor_names", 1);
	ui::rows_end();
	lbp_para(L(lbpw::HOW_PLAY), {L(lbpw::HOW_PLAY_1), L(lbpw::HOW_PLAY_2), L(lbpw::HOW_PLAY_3)});
}
static void lbp_tweaks(void) {
	if (!ui::rows_begin("t")) return;
	lbp_row(L(lbpw::SKIP_INTRO), L(lbpw::SKIP_INTRO_NOTE)); lbp_check("si", "thor_skip_intro", 0);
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
	row(L(lbpw::H_L2), L(lbpw::PC_K_REAR), L(lbpw::PC_P_REAR));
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
}

enum { LT_GENERAL, LT_PICTURE, LT_CONTROLS, LT_COMMUNITY, LT_ONLINE, LT_TWEAKS, LT_HELP, LT_N };
static void build_lbp(void) {
	ImGuiIO &io = ImGui::GetIO(); const float em = ImGui::GetFontSize();
	prefs_load(); lbp_started(); lbp_take_pick();
	if (g_lbp_tab_first) { g_lbp_tab_first = 0; g_lbp_tab_req = LT_HELP; }
	if (g_lbp_tab_req >= 0) { g_lbp_tab = g_lbp_tab_req; g_lbp_tab_req = -1; }
	ImGui::GetBackgroundDrawList()->AddRectFilled(ImVec2(0, 0), io.DisplaySize, ui::u32(ui::bg, 0.62f));
	const float W = io.DisplaySize.x - 2 * em < 52 * em ? io.DisplaySize.x - 2 * em : 52 * em;
	const float H = io.DisplaySize.y - 2 * em < 36 * em ? io.DisplaySize.y - 2 * em : 36 * em;
	ImGui::SetNextWindowPos(ImVec2(io.DisplaySize.x * 0.5f, io.DisplaySize.y * 0.5f), ImGuiCond_Always, ImVec2(0.5f, 0.5f));
	ImGui::SetNextWindowSize(ImVec2(W, H), ImGuiCond_Always);
	ImGui::PushStyleColor(ImGuiCol_WindowBg, ui::surface);
	ImGui::Begin("##lbp", nullptr, ImGuiWindowFlags_NoTitleBar | ImGuiWindowFlags_NoResize | ImGuiWindowFlags_NoMove | ImGuiWindowFlags_NoCollapse | ImGuiWindowFlags_NoSavedSettings | ImGuiWindowFlags_NoScrollbar);
	ImGui::PopStyleColor();
	{	ui::heading("LittleBigPlanet", em * 1.35f);
		ImGui::SameLine(0, em * 0.7f); ImGui::SetCursorPosY(ImGui::GetCursorPosY() + em * 0.18f); ui::chip(thorlang::tr(thorlang::PAUSED), ui::accent);
		const char *back = L(lbpw::TO_GAME); float rw = ImGui::CalcTextSize(back).x + ImGui::GetStyle().FramePadding.x * 2;
		ImGui::SameLine(ImGui::GetWindowContentRegionMax().x - rw);
		if (ui::primary_button(back)) overlay_close();
	}
	ImGui::Dummy(ImVec2(0, em * 0.2f));
	const bool restart = lbp_need_restart();
	const float foot = ImGui::GetFrameHeightWithSpacing() * (restart ? 2.0f : 1.0f) + em * 0.9f;
	static const int names[LT_N] = {lbpw::TAB_GENERAL, lbpw::TAB_PICTURE, lbpw::PC_TAB_CONTROLS, lbpw::COMMUNITY, lbpw::TAB_ONLINE, lbpw::TAB_MORE, lbpw::TAB_HELP};
	static bool focus_page;
	/* Circle / B with nothing held open (a text field, a list, the moon's question): back to the game, as Esc does */
	if (!ImGui::IsAnyItemActive() && !ImGui::IsPopupOpen("", ImGuiPopupFlags_AnyPopupId | ImGuiPopupFlags_AnyPopupLevel) && ImGui::IsKeyPressed(ImGuiKey_GamepadFaceRight, false)) overlay_close();
	if (!ImGui::IsAnyItemActive()) {   /* L1 / R1, or Ctrl+Tab: the tabs in turn */
		int step = 0;
		if (ImGui::IsKeyPressed(ImGuiKey_GamepadL1, false) || (io.KeyCtrl && io.KeyShift && ImGui::IsKeyPressed(ImGuiKey_Tab, false))) step = -1;
		if (ImGui::IsKeyPressed(ImGuiKey_GamepadR1, false) || (io.KeyCtrl && !io.KeyShift && ImGui::IsKeyPressed(ImGuiKey_Tab, false))) step = 1;
		if (step) { g_lbp_tab = (g_lbp_tab + step + LT_N) % LT_N; focus_page = true; }
	}
	ImGui::BeginChild("nav", ImVec2(em * 11, -foot), 0);
	for (int i = 0; i < LT_N; i++) {
		const bool on = g_lbp_tab == i;
		ImVec2 p = ImGui::GetCursorScreenPos(); float h = ImGui::GetFrameHeight() * 1.15f, w = ImGui::GetContentRegionAvail().x;
		ImGui::PushID(i);
		if (ImGui::InvisibleButton("sec", ImVec2(w, h))) g_lbp_tab = i;
		const bool hov = ImGui::IsItemHovered() || ImGui::IsItemFocused();
		ImDrawList *dl = ImGui::GetWindowDrawList();
		if (on || hov) dl->AddRectFilled(p, ImVec2(p.x + w, p.y + h), ui::u32(on ? ui::card_hi : ui::card), ImGui::GetStyle().FrameRounding);
		if (on) dl->AddRectFilled(ImVec2(p.x, p.y + h * 0.22f), ImVec2(p.x + 3, p.y + h * 0.78f), ui::u32(ui::accent), 2);
		dl->AddText(ImVec2(p.x + em * 0.9f, p.y + (h - ImGui::GetTextLineHeight()) * 0.5f), ui::u32(on ? ui::text : ui::muted), L(names[i]));
		ImGui::PopID();
	}
	ImGui::EndChild();
	ImGui::SameLine(0, em * 0.8f);
	ImGui::PushStyleColor(ImGuiCol_ChildBg, ui::bg);
	ImGui::BeginChild("page", ImVec2(0, -foot), ImGuiChildFlags_Borders | ImGuiChildFlags_AlwaysUseWindowPadding);
	ImGui::PopStyleColor();
	ui::heading(L(names[g_lbp_tab]), em * 1.25f);
	if (focus_page) { ImGui::SetKeyboardFocusHere(); focus_page = false; }
	ImGui::Dummy(ImVec2(0, em * 0.2f));
	static void (*const pages[LT_N])(void) = {lbp_general, lbp_picture, lbp_controls, lbp_community, lbp_online, lbp_tweaks, lbp_help};
	pages[g_lbp_tab]();
	ImGui::EndChild();
	ImGui::Dummy(ImVec2(0, em * 0.15f));
	if (restart) {
		if (ui::primary_button(L(lbpw::RESTART))) lbp_relaunch();
		ImGui::SameLine(); ImGui::TextDisabled("%s", L(lbpw::LOSS));
	}
	{ char nav[256]; lbp_nav_hint(nav, sizeof nav); ImGui::AlignTextToFramePadding(); ImGui::TextDisabled("%s", nav); }
	const char *quit = L(lbpw::PC_QUIT); float qw = ImGui::CalcTextSize(quit).x + ImGui::GetStyle().FramePadding.x * 2;
	ImGui::SameLine(ImGui::GetWindowContentRegionMax().x - qw);
	ImGui::PushStyleColor(ImGuiCol_Text, ui::error);
	if (ImGui::Button(quit)) g_want_quit = true;
	ImGui::PopStyleColor();
	ImGui::End();
}
