package org.projectnativ.thor;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/* The Thor's bottom screen: a felt pad that is the Vita's rear touch panel, a sewing button that opens the settings drawer,
 * and a note on first launch saying how to touch behind. Everything is drawn by Craft; the board, felt and stitching are
 * drawn once into a bitmap and only the marks of the fingers move. */
public class FeltPadView extends View {
    private static final int MAX = 4;
    private final Craft k;
    private final SharedPreferences prefs;
    private Bitmap board;
    private final RectF pad = new RectF();
    private float btnX, btnY, btnR;
    private final float[] fx = new float[MAX], fy = new float[MAX];
    private final boolean[] fdown = new boolean[MAX];
    private final int[] fid = new int[MAX];
    private final float[] rx = new float[8], ry = new float[8]; private final long[] rt = new long[8]; private int rn;
    private boolean drawer, welcome, btnPressed;
    private int drawerPress = -1;
    private final RectF[] tags = new RectF[5];   /* the settings, a row each */
    private final RectF[] tabs = {new RectF(), new RectF()};   /* ... on two pages, a tab each */
    private int tab;
    private final RectF[] langs = new RectF[Lang.KEYS.length];   /* the languages page */
    private final RectF restart = new RectF();
    private boolean page;   /* the languages, over the settings */
    private int lang, started;   /* the language chosen, and the one the game started in */
    private int rw;   /* the next ripple's slot */
    private android.os.Vibrator buzz;

    public FeltPadView(Context c) {
        super(c);
        k = new Craft(c.getResources().getDisplayMetrics().density);
        prefs = c.getSharedPreferences("thor", Context.MODE_PRIVATE);
        welcome = !prefs.getBoolean("welcome_seen", false);
        for (int i = 0; i < MAX; i++) fid[i] = -1;
        for (int i = 0; i < tags.length; i++) tags[i] = new RectF();
        for (int i = 0; i < langs.length; i++) langs[i] = new RectF();
        lang = started = Lang.chosen(c.getApplicationContext());
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        float m = 22 * k.dp;
        btnR = 34 * k.dp;
        pad.set(m, m, w - m, h - m - btnR * 2 - 10 * k.dp);
        btnX = w - m - btnR - 6 * k.dp; btnY = h - m - btnR + 2 * k.dp;
        board = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.RGB_565);
        Canvas c = new Canvas(board);
        k.cardboard(c, w, h);
        k.felt(c, pad, 26 * k.dp);
        float top = m + 34 * k.dp, gap = 10 * k.dp, bottom = btnY - btnR - 12 * k.dp, half = (w - 2 * m - gap) / 2, th = 46 * k.dp, rows = m + th + gap + 2 * k.dp, rh = (bottom - rows - gap * 4) / 5;
        for (int i = 0; i < 2; i++) { float x = m + i * (half + gap); tabs[i].set(x, m, x + half, m + th); }
        for (int i = 0; i < tags.length; i++) { float y = rows + i * (rh + gap); tags[i].set(m, y, w - m, y + rh); }
        float lh = (bottom - top - gap * 4) / 5, third = (w - 2 * m - gap * 2) / 3;
        for (int i = 0; i < langs.length; i++) { float x = m + (i % 3) * (third + gap), y = top + (i / 3) * (lh + gap); langs[i].set(x, y, x + third, y + lh); }
        restart.set(m + 6 * k.dp, btnY - 24 * k.dp, m + 206 * k.dp, btnY + 24 * k.dp);
    }

    /* ---- drawing */
    @Override protected void onDraw(Canvas c) {
        k.letters(lang);
        if (board != null) c.drawBitmap(board, 0, 0, null);
        if (!drawer) k.button(c, btnX, btnY, btnR, btnPressed, false);
        if (!drawer) k.tag(c, 142 * k.dp, btnY, 220 * k.dp, 44 * k.dp, -3, Craft.PAPER, Craft.INK, tr(Lang.PAD), null);
        long now = SystemClock.uptimeMillis();
        boolean anim = false;
        for (int i = 0; i < rn; i++) { float t = (now - rt[i]) / 520f; if (t < 1) { k.ripple(c, rx[i], ry[i], t); anim = true; } }
        float turn = (now % 2400) * 360f / 2400f;
        for (int i = 0; i < MAX; i++) if (fdown[i]) { k.touchRing(c, fx[i], fy[i], turn, 1f); anim = true; }
        if (drawer) drawDrawer(c);
        if (welcome) drawWelcome(c);
        if (anim) postInvalidateOnAnimation();
    }

    private void drawDrawer(Canvas c) {
        c.drawColor(0xFF4A3724);
        k.text.setColor(Craft.PAPER); k.text.setTextSize(22 * k.dp); k.text.setTextAlign(android.graphics.Paint.Align.LEFT);
        if (page) {
            c.drawText(tr(Lang.LANGUAGE), tags[0].left + 4 * k.dp, langs[0].top - 14 * k.dp, k.text);
            float title = k.text.measureText(tr(Lang.LANGUAGE));   /* (the game asks for its language once, as it starts) */
            k.text.setTextAlign(android.graphics.Paint.Align.RIGHT); k.fit(tr(Lang.LOSS), 13 * k.dp, tags[0].width() - title - 30 * k.dp);
            c.drawText(tr(Lang.LOSS), tags[0].right - 4 * k.dp, langs[0].top - 14 * k.dp, k.text);
        } else for (int i = 0; i < 2; i++) drawTab(c, i);
        k.text.setTextAlign(android.graphics.Paint.Align.CENTER);
        if (page) for (int i = 0; i < langs.length; i++) k.pick(c, langs[i], drawerPress == i, lang == i, Lang.NAMES[i]);
        else if (tab == 0) {
            row(c, 0, tr(Lang.LANGUAGE), tr(lang != started ? Lang.LOSS : Lang.LANGUAGE_NOTE), Lang.NAMES[lang], -1);
            row(c, 1, tr(Lang.VOLUME), tr(Lang.VOLUME_NOTE), Math.round(ThorBridge.getFloat("volume", 1f) * 100) + "%", -1);
            row(c, 2, tr(Lang.MOTION), tr(Lang.MOTION_NOTE), null, ThorBridge.getInt("gyro", 1));
            row(c, 3, tr(Lang.L2), tr(Lang.L2_NOTE), null, ThorBridge.getInt("thor_l2_rear", 1));
            row(c, 4, tr(Lang.BUZZ), tr(Lang.BUZZ_NOTE), null, ThorBridge.getInt("thor_buzz", 1));
        } else {
            row(c, 0, tr(Lang.SKIP), tr(Lang.SKIP_NOTE), null, ThorBridge.getInt("thor_skip", 0));
            row(c, 1, tr(Lang.RES), tr(Lang.RES_NOTE), ThorBridge.renderScale() + "x", -1);
            row(c, 2, tr(Lang.SHARP), tr(Lang.SHARP_NOTE), sharpName(), -1);
            row(c, 3, tr(Lang.SMOOTH), tr(Lang.SMOOTH_NOTE), null, ThorBridge.getInt("frame_gen", 0));
            row(c, 4, tr(Lang.FPS), tr(Lang.FPS_NOTE), null, ThorBridge.fps() ? 1 : 0);
        }
        if (lang != started) k.tag(c, restart.centerX(), restart.centerY(), restart.width(), restart.height(), drawerPress == RESTART ? 0 : -2, Craft.RED, 0xFFFFFFFF, tr(Lang.RESTART), null);
        k.button(c, btnX, btnY, btnR, btnPressed, true);
        k.text.setColor(Craft.PAPER); k.text.setTextAlign(android.graphics.Paint.Align.RIGHT); k.fit(tr(page ? Lang.BACK : Lang.TO_GAME), 17 * k.dp, btnX - btnR - 28 * k.dp - restart.right);
        c.drawText(tr(page ? Lang.BACK : Lang.TO_GAME), btnX - btnR - 14 * k.dp, btnY + 6 * k.dp, k.text); k.text.setTextAlign(android.graphics.Paint.Align.CENTER);
    }
    /* a tab: paper like the rows when it's the one open, behind them otherwise */
    private void drawTab(Canvas c, int i) {
        boolean on = tab == i; RectF r = tabs[i]; float d = drawerPress == TAB + i && !on ? 2 * k.dp : 0;
        RectF b = new RectF(r.left, r.top + d, r.right, r.bottom + d);
        k.fill.setStyle(android.graphics.Paint.Style.FILL); k.fill.setColor(on ? Craft.FELT : 0xFF614A34); c.drawRoundRect(b, 12 * k.dp, 12 * k.dp, k.fill);
        if (on) k.stitch(c, new RectF(b.left + 5 * k.dp, b.top + 5 * k.dp, b.right - 5 * k.dp, b.bottom - 5 * k.dp), 8 * k.dp, Craft.THREAD);
        k.text.setTextAlign(android.graphics.Paint.Align.CENTER); k.text.setColor(on ? 0xFFFFFFFF : Craft.PAPER); k.fit(tr(i == 0 ? Lang.TAB_BASIC : Lang.TAB_MORE), 18 * k.dp, r.width() - 28 * k.dp);
        c.drawText(tr(i == 0 ? Lang.TAB_BASIC : Lang.TAB_MORE), b.centerX(), b.centerY() + 6 * k.dp, k.text);
    }
    private static final int RESTART = 100, TAB = 200;
    private String tr(int what) { return Lang.tr(lang, what); }
    private void row(Canvas c, int i, String title, String note, String value, int on) { k.row(c, tags[i], drawerPress == i, title, note, value, on < 0 ? -1 : on != 0 ? 1 : 0); }

    private void drawWelcome(Canvas c) {
        c.drawColor(0xB0302014);
        float w = getWidth(), h = getHeight(), cw = w * .84f, ch = h * .62f, cx = w / 2, cy = h * .44f;
        c.save(); c.rotate(-1.2f, cx, cy);
        RectF r = new RectF(cx - cw / 2, cy - ch / 2, cx + cw / 2, cy + ch / 2);
        k.fill.setStyle(android.graphics.Paint.Style.FILL);
        k.fill.setColor(0x44000000); c.drawRoundRect(r.left + 3 * k.dp, r.top + 6 * k.dp, r.right + 3 * k.dp, r.bottom + 6 * k.dp, 14 * k.dp, 14 * k.dp, k.fill);
        k.fill.setColor(Craft.PAPER); c.drawRoundRect(r, 14 * k.dp, 14 * k.dp, k.fill);
        k.stitch(c, new RectF(r.left + 10 * k.dp, r.top + 10 * k.dp, r.right - 10 * k.dp, r.bottom - 10 * k.dp), 10 * k.dp, Craft.PAPER_EDGE);
        k.text.setColor(Craft.INK); k.text.setTextSize(24 * k.dp);
        c.drawText(tr(Lang.HELP_TITLE), cx, r.top + 52 * k.dp, k.text);
        k.text.setTextSize(16 * k.dp);
        String[] lines = {tr(Lang.HELP1), tr(Lang.HELP2), "", tr(Lang.HELP3), "", tr(Lang.HELP4)};
        float y = r.top + 96 * k.dp;
        for (String s : lines) { k.fit(s, 16 * k.dp, cw - 40 * k.dp); c.drawText(s, cx, y, k.text); y += 24 * k.dp; }
        c.restore();
        k.tag(c, cx, r.bottom + 34 * k.dp, 160 * k.dp, 50 * k.dp, 2, Craft.RED, 0xFFFFFFFF, tr(Lang.GOT_IT), null);
    }

    private String sharpName() { float s = ThorBridge.getFloat("sharpen", 0.35f); return s <= 0.01f ? tr(Lang.OFF) : s < 0.5f ? tr(Lang.SOFT) : tr(Lang.STRONG); }

    /* ---- touch */
    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked(), idx = e.getActionIndex();
        if (welcome) {
            if (a == MotionEvent.ACTION_UP) { welcome = false; prefs.edit().putBoolean("welcome_seen", true).apply(); invalidate(); }
            return true;
        }
        if (drawer) return drawerTouch(e, a);
        switch (a) {
            case MotionEvent.ACTION_DOWN: case MotionEvent.ACTION_POINTER_DOWN: {
                float x = e.getX(idx), y = e.getY(idx);
                if (Math.hypot(x - btnX, y - btnY) < btnR * 1.3f) { btnPressed = true; invalidate(); return true; }
                if (!pad.contains(x, y)) return true;
                int s = slot(-1); if (s < 0) return true;
                fid[s] = e.getPointerId(idx); fdown[s] = true; fx[s] = x; fy[s] = y;
                rx[rw] = x; ry[rw] = y; rt[rw] = SystemClock.uptimeMillis(); rw = (rw + 1) % 8; rn = Math.min(rn + 1, 8);
                buzz();
                send(s); break;
            }
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int s = slot(e.getPointerId(i)); if (s < 0) continue;
                    fx[s] = clamp(e.getX(i), pad.left, pad.right); fy[s] = clamp(e.getY(i), pad.top, pad.bottom); send(s);
                }
                break;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_POINTER_UP: case MotionEvent.ACTION_CANCEL: {
                if (btnPressed && a != MotionEvent.ACTION_POINTER_UP) {
                    btnPressed = false;
                    if (a == MotionEvent.ACTION_UP && Math.hypot(e.getX(idx) - btnX, e.getY(idx) - btnY) < btnR * 1.6f) openDrawer(true);
                }
                if (a == MotionEvent.ACTION_CANCEL) { for (int s = 0; s < MAX; s++) if (fdown[s]) { fdown[s] = false; send(s); fid[s] = -1; } break; }
                int s = slot(e.getPointerId(idx));
                if (s >= 0) { fdown[s] = false; send(s); fid[s] = -1; }
                break;
            }
        }
        invalidate();
        return true;
    }

    private boolean drawerTouch(MotionEvent e, int a) {
        float x = e.getX(), y = e.getY();
        RectF[] rows = page ? langs : tags;
        int hit = -1; for (int i = 0; i < rows.length; i++) if (rows[i].contains(x, y)) hit = i;
        if (lang != started && restart.contains(x, y)) hit = RESTART;
        if (!page) for (int i = 0; i < 2; i++) if (tabs[i].contains(x, y)) hit = TAB + i;
        if (a == MotionEvent.ACTION_DOWN) drawerPress = hit;
        else if (a == MotionEvent.ACTION_UP) {
            if (hit == RESTART && drawerPress == RESTART) restart();
            else if (hit >= TAB && hit == drawerPress) tab = hit - TAB;
            else if (hit >= 0 && hit == drawerPress && page) { lang = hit; ThorBridge.setString("game_language", Lang.KEYS[hit]); }
            else if (hit >= 0 && hit == drawerPress) choose(hit);
            else if (hit < 0 && y > btnY - btnR * 1.3f && x > btnX - 230 * k.dp) { if (page) page = false; else openDrawer(false); }
            drawerPress = -1;
        } else if (a == MotionEvent.ACTION_CANCEL) drawerPress = -1;
        invalidate();
        return true;
    }

    private void choose(int i) {
        switch (tab * 10 + i) {
            case 0: page = true; break;
            case 1: { float v = ThorBridge.getFloat("volume", 1f); v = v > 0.99f ? 0.25f : Math.min(1f, Math.round(v * 4 + 1) / 4f); ThorBridge.setFloat("volume", v); break; }
            case 2: flip("gyro", 1); break;
            case 3: flip("thor_l2_rear", 1); break;
            case 4: flip("thor_buzz", 1); buzz(); break;
            case 10: flip("thor_skip", 0); break;
            case 11: { int n = ThorBridge.renderScale() % maxScale() + 1; ThorBridge.setRenderScale(n); break; }
            case 12: { float s = ThorBridge.getFloat("sharpen", 0.35f); ThorBridge.setFloat("sharpen", s <= 0.01f ? 0.35f : s < 0.5f ? 0.7f : 0f); break; }
            case 13: flip("frame_gen", 0); break;
            case 14: ThorBridge.setFps(!ThorBridge.fps()); break;
        }
    }
    private static void flip(String key, int def) { ThorBridge.setInt(key, ThorBridge.getInt(key, def) != 0 ? 0 : 1); }

    /* the Thor Lite (Snapdragon 865) is offered up to 2x, the others 3x: the picture past that isn't worth its frames on a
     * 1920x1080 screen */
    private static int maxScale() { return ThorBottom.lite() ? 2 : 3; }

    /* a short, soft buzz as a finger lands on the felt: the touch is felt behind, where it can't be seen */
    private void buzz() {
        if (ThorBridge.getInt("thor_buzz", 1) == 0) return;
        try {
            if (buzz == null) buzz = (android.os.Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
            if (buzz == null || !buzz.hasVibrator()) return;
            if (android.os.Build.VERSION.SDK_INT >= 26) buzz.vibrate(android.os.VibrationEffect.createOneShot(14, 70));
        } catch (Exception ignored) {}
    }

    private void openDrawer(boolean open) {
        drawer = open; page = false;
        if (open) for (int s = 0; s < MAX; s++) if (fdown[s]) { fdown[s] = false; send(s); fid[s] = -1; }
        ThorBridge.setPaused(open);
        invalidate();
    }

    /* the game again from its start, on its own screen, in the language chosen */
    private void restart() {
        Context app = getContext().getApplicationContext();
        android.content.Intent i = android.content.Intent.makeRestartActivityTask(new android.content.ComponentName(app.getPackageName(), ImportActivity.class.getName()));
        app.startActivity(i, android.app.ActivityOptions.makeBasic().setLaunchDisplayId(android.view.Display.DEFAULT_DISPLAY).toBundle());
        Runtime.getRuntime().exit(0);
    }

    /* Select + Start: the settings, opened and closed from the controller */
    private int menus = -1;
    private final Runnable menuPoll = new Runnable() { @Override public void run() {
        if (ThorBridge.ready()) {
            int n = ThorBridge.menu();
            if (menus >= 0 && n != menus) { if (drawer && page) { page = false; invalidate(); } else openDrawer(!drawer); }
            menus = n;
        }
        postDelayed(this, 80);
    } };
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(menuPoll); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(menuPoll); super.onDetachedFromWindow(); }

    private int slot(int pointer) {
        for (int i = 0; i < MAX; i++) if (pointer >= 0 ? fid[i] == pointer : fid[i] < 0) return i;
        return -1;
    }
    private void send(int s) {
        ThorBridge.rearTouch(s, (fx[s] - pad.left) / pad.width(), (fy[s] - pad.top) / pad.height(), fdown[s]);
    }
    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : v > hi ? hi : v; }
}
