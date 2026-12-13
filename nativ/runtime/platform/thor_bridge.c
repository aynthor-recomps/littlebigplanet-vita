/* The AYN Thor app's calls into the runtime (Android only; the Java side is android/thor/ThorBridge.java). The bottom
 * screen's felt pad is the Vita's rear panel, and its settings drawer reads and writes the runtime's settings. */
#if defined(__ANDROID__)
#include <jni.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include "settings.h"

void window_thor_rear_finger(int id, float nx, float ny, int down);   /* (window.c) */
void gfx_gpu_render_scale_request(int n);                             /* (gfx_gpu.c: applied at the next scene) */
int gfx_gpu_render_scale_wanted(void);
void metrics_osd_set(int level);                                     /* (metrics.c: 0 off, 1 the frame rate, 2 everything) */
int metrics_osd_level(void);
void window_thor_motion(int gyro, const float v[3], uint64_t ns);    /* (window.c) */
void overlay_set_away(int on);                                        /* (overlay.cpp: the app off the screen) */
int overlay_thor_menu(void);                                         /* (overlay.cpp: Select + Start, how many times so far) */
void overlay_set_paused(int on);                                      /* (overlay.cpp: the game held, its clock too) */
void window_thor_trigger(int k, float v);                             /* (window.c: L2 / R2 as the app reads them) */

JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_rearTouch(JNIEnv *env, jclass cls, jint id, jfloat x, jfloat y, jboolean down) {
	(void)env; (void)cls; window_thor_rear_finger(id, x, y, down);
}
int window_thor_place(void);
JNIEXPORT jint JNICALL Java_org_projectnativ_thor_ThorBridge_place(JNIEnv *env, jclass cls) { (void)env; (void)cls; return window_thor_place(); }
JNIEXPORT jint JNICALL Java_org_projectnativ_thor_ThorBridge_getInt(JNIEnv *env, jclass cls, jstring key, jint def) {
	(void)cls; const char *k = (*env)->GetStringUTFChars(env, key, 0); int v = settings_int(k, def); (*env)->ReleaseStringUTFChars(env, key, k); return v;
}
JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_setInt(JNIEnv *env, jclass cls, jstring key, jint v) {
	(void)cls; const char *k = (*env)->GetStringUTFChars(env, key, 0); settings_set_int(k, v); settings_save(); (*env)->ReleaseStringUTFChars(env, key, k);
}
JNIEXPORT jstring JNICALL Java_org_projectnativ_thor_ThorBridge_getString(JNIEnv *env, jclass cls, jstring key, jstring def) {
	(void)cls; const char *k = (*env)->GetStringUTFChars(env, key, 0), *d = (*env)->GetStringUTFChars(env, def, 0); char b[64]; const char *s = settings_str(k, d, b, sizeof b);
	jstring r = (*env)->NewStringUTF(env, s ? s : d); (*env)->ReleaseStringUTFChars(env, key, k); (*env)->ReleaseStringUTFChars(env, def, d); return r;
}
JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_setString(JNIEnv *env, jclass cls, jstring key, jstring v) {
	(void)cls; const char *k = (*env)->GetStringUTFChars(env, key, 0), *s = (*env)->GetStringUTFChars(env, v, 0);
	settings_set_str(k, s); settings_save(); (*env)->ReleaseStringUTFChars(env, key, k); (*env)->ReleaseStringUTFChars(env, v, s);
}
JNIEXPORT jfloat JNICALL Java_org_projectnativ_thor_ThorBridge_getFloat(JNIEnv *env, jclass cls, jstring key, jfloat def) {
	(void)cls; const char *k = (*env)->GetStringUTFChars(env, key, 0); char b[32]; const char *s = settings_str(k, "", b, sizeof b);
	float v = s && *s ? (float)atof(s) : def; (*env)->ReleaseStringUTFChars(env, key, k); return v;
}
JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_setFloat(JNIEnv *env, jclass cls, jstring key, jfloat v) {
	(void)cls; const char *k = (*env)->GetStringUTFChars(env, key, 0); char b[32]; snprintf(b, sizeof b, "%.3f", v);
	settings_set_str(k, b); settings_save(); (*env)->ReleaseStringUTFChars(env, key, k);
}
/* the drawer's resolution: now, and kept for the next start */
JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_setRenderScale(JNIEnv *env, jclass cls, jint n) {
	(void)env; (void)cls; gfx_gpu_render_scale_request(n); settings_set_int("render_scale", n); settings_save();
}
JNIEXPORT jint JNICALL Java_org_projectnativ_thor_ThorBridge_renderScale(JNIEnv *env, jclass cls) { (void)env; (void)cls; return gfx_gpu_render_scale_wanted(); }
/* the frame rate on the game's screen: now, and kept for the next start */
JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_setFps(JNIEnv *env, jclass cls, jboolean on) {
	(void)env; (void)cls; metrics_osd_set(on ? 1 : 0); settings_set_int("osd", on ? 1 : 0); settings_save();
}
JNIEXPORT jboolean JNICALL Java_org_projectnativ_thor_ThorBridge_fps(JNIEnv *env, jclass cls) { (void)env; (void)cls; return metrics_osd_level() > 0; }
JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_setAway(JNIEnv *env, jclass cls, jboolean on) { (void)env; (void)cls; overlay_set_away(on); }
JNIEXPORT jint JNICALL Java_org_projectnativ_thor_ThorBridge_menu(JNIEnv *env, jclass cls) { (void)env; (void)cls; return overlay_thor_menu(); }
JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_motion(JNIEnv *env, jclass cls, jboolean gyro, jfloat x, jfloat y, jfloat z, jlong ns) {
	(void)env; (void)cls; const float v[3] = {x, y, z}; window_thor_motion(gyro, v, (uint64_t)ns);
}
/* the drawer open: the game holds still, as the desktop's menu does */
JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_setPaused(JNIEnv *env, jclass cls, jboolean on) { (void)env; (void)cls; overlay_set_paused(on); }
JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_trigger(JNIEnv *env, jclass cls, jint k, jfloat v) { (void)env; (void)cls; window_thor_trigger(k, v); }
/* the game's text-input dialog (sceImeDialog), typed on the bottom screen: null while none is up, else
 * "seq<TAB>type<TAB>maxlen<TAB>multiline<TAB>password<TAB>title<TAB>text" (tabs in the title or text become spaces) */
#include "commondlg.h"
static jstring utf8_to_j(JNIEnv *env, const char *s) {
	static uint8_t u[(IME_MAX_TEXT * 2 + 600) * 2]; const size_t n = cdlg_utf8_to_utf16(s, u, sizeof u / 2 - 1);
	return (*env)->NewString(env, (const jchar *)u, (jsize)n);
}
JNIEXPORT jstring JNICALL Java_org_projectnativ_thor_ThorBridge_ime(JNIEnv *env, jclass cls) {
	(void)cls; ImeDlgView v; static char b[IME_MAX_TEXT * 4 + 700];
	const int k = imedlg_view(&v);
	if (k) {
		int n = snprintf(b, sizeof b, "%d\t%d\t%u\t%d\t%d\t", v.seq, v.type, v.maxlen, v.multiline, v.password);
		for (const char *t = v.title; *t && n < (int)sizeof b - 2; t++) b[n++] = *t == '\t' || *t == '\n' ? ' ' : *t;
		b[n++] = '\t';
		for (const char *t = v.text ? v.text : ""; *t && n < (int)sizeof b - 1; t++) b[n++] = *t == '\t' ? ' ' : *t;
		b[n] = 0;
	}
	imedlg_release();
	return k ? utf8_to_j(env, b) : NULL;
}
static void j_to_utf8(JNIEnv *env, jstring s, char *out, size_t n) {
	out[0] = 0; if (!s) return;
	const jsize len = (*env)->GetStringLength(env, s); const jchar *c = (*env)->GetStringChars(env, s, 0);
	if (c) { cdlg_utf16_to_utf8((const uint8_t *)c, (size_t)len, out, n); (*env)->ReleaseStringChars(env, s, c); }
}
JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_imeText(JNIEnv *env, jclass cls, jint seq, jstring text) {
	(void)cls; static char b[IME_MAX_TEXT * 4 + 4]; j_to_utf8(env, text, b, sizeof b); imedlg_set_text(seq, b);
}
JNIEXPORT void JNICALL Java_org_projectnativ_thor_ThorBridge_imeAnswer(JNIEnv *env, jclass cls, jint seq, jboolean ok, jstring text) {
	(void)cls; static char b[IME_MAX_TEXT * 4 + 4]; j_to_utf8(env, text, b, sizeof b); imedlg_answer(seq, ok, b);
}
#endif
