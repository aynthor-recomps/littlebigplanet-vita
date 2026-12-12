package org.projectnativ.thor;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/* The Thor's bottom screen: a pad that is the Vita's rear touch panel, a button that opens the settings drawer, and a note
 * on first launch saying how to touch behind. Everything is drawn by Craft; the board and the pad are drawn once into a
 * bitmap and only the light under the fingers moves. */
public class FeltPadView extends View {
    private static final int MAX = 4;
    private final Craft k;
    private final SharedPreferences prefs;
    private Bitmap board, old;   /* the board as drawn, and the one before a theme's change while it fades out */
    private long fadeAt;
    private int theme;   /* Craft.THEME_*: the one chosen */
    private float[] mood;   /* Automatic: the top screen's hue, colour and light the palette was made for (null: none yet) */
    private int[] cols;   /* ... and its left, middle and right colours, the pad's light */
    private int pending;   /* how many looks in a row have differed from those */
    private int place, black;   /* Automatic: where the player is (ThorBridge.place()), and how many looks in a row found the top screen black (a loading of the game's own) */
    private long loadAt;
    private final RectF pad = new RectF();
    private float btnX, btnY, btnR;
    private final float[] fx = new float[MAX], fy = new float[MAX];
    private final boolean[] fdown = new boolean[MAX];
    private final int[] fid = new int[MAX];
    private final float[] fa = new float[MAX];   /* how lit the pad is under each finger (0-1): up as it lands, down after it lifts */
    private long drawn;
    private boolean drawer, welcome, btnPressed;
    private int drawerPress = -1;
    private final RectF[] tags = new RectF[5];   /* the settings, a row each */
    private final RectF[] tabs = {new RectF(), new RectF(), new RectF(), new RectF()};   /* ... on pages, a tab each: General, Picture, Tweaks, and Help */
    private final RectF tabBar = new RectF();
    private float touchX;
    private final RectF[] helps = {new RectF(), new RectF(), new RectF(), new RectF(), new RectF()};   /* the Help page's cards */
    private int tab;
    private final RectF[] langs = new RectF[Lang.KEYS.length];   /* the languages page */
    private final RectF restart = new RectF();
    private boolean page;   /* the languages, over the settings */
    private int lang, started;   /* the language chosen, and the one the game started in */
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
        theme = prefs.getInt("theme", Craft.THEME_ADAPTIVE);
        if (theme != Craft.THEME_PIANO && theme != Craft.THEME_WHITE) theme = Craft.THEME_ADAPTIVE;   /* (Classic, as it was, is Automatic) */
        palette();
    }
    private void palette() {
        if (theme == Craft.THEME_PIANO) Craft.palette(Craft.PIANO, true);
        else if (theme == Craft.THEME_WHITE) Craft.palette(Craft.WHITE, true);
        else {
            float[] m = mood != null ? mood : new float[] {0, 0, 0.5f};
            Craft.palette(Craft.pop(m[0], m[1], m[2])); Craft.POP = true; Craft.POPC = Craft.confetti(m[0], m[1]); Craft.PLACE = place;
            if (cols != null) { Craft.AMB = cols; Craft.AMB_K = Math.min(0.52f, 0.22f + 0.45f * mood[2]); }
        }
    }
    /* Automatic: the light as it is now on the top screen */
    private void light(float[] now, int[] cl) { mood = now; cols = cl; pending = 0; palette(); drawBoard(); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        float m = 22 * k.dp;
        btnR = 34 * k.dp;
        pad.set(m, m, w - m, h - m - btnR * 2 - 10 * k.dp);
        btnX = w - m - btnR - 6 * k.dp; btnY = h - m - btnR + 2 * k.dp;
        board = old = null; drawBoard();
        float top = m + 34 * k.dp, gap = 10 * k.dp, bottom = btnY - btnR - 12 * k.dp, th = 46 * k.dp, rows = m + th + gap + 2 * k.dp, rh = (bottom - rows - gap * 4) / 5;
        float in = 4 * k.dp, tw = (w - 2 * m - in * (tabs.length + 1)) / tabs.length;   /* (the tabs: one bar, a piece each) */
        tabBar.set(m, m, w - m, m + th);
        for (int i = 0; i < tabs.length; i++) { float x = m + in + i * (tw + in); tabs[i].set(x, m + in, x + tw, m + th - in); }
        float hh = (bottom - rows - gap * (helps.length - 1)) / helps.length;
        for (int i = 0; i < helps.length; i++) { float y = rows + i * (hh + gap); helps[i].set(m, y, w - m, y + hh); }
        for (int i = 0; i < tags.length; i++) { float y = rows + i * (rh + gap); tags[i].set(m, y, w - m, y + rh); }
        float lh = (bottom - top - gap * 4) / 5, third = (w - 2 * m - gap * 2) / 3;
        for (int i = 0; i < langs.length; i++) { float x = m + (i % 3) * (third + gap), y = top + (i / 3) * (lh + gap); langs[i].set(x, y, x + third, y + lh); }
        restart.set(m + 6 * k.dp, btnY - 24 * k.dp, m + 206 * k.dp, btnY + 24 * k.dp);
    }

    /* the board, in the palette as it is now; the one before it fading out over 1.1 s */
    private void drawBoard() {
        int w = getWidth(), h = getHeight(); if (w <= 0 || h <= 0) return;
        Bitmap b = old != null && old.getWidth() == w && old.getHeight() == h ? old : Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        old = board; fadeAt = old != null ? SystemClock.uptimeMillis() : 0;
        Canvas c = new Canvas(b);
        k.cardboard(c, w, h);
        k.felt(c, pad, 26 * k.dp);
        board = b;
        invalidate();
    }
    private void setTheme(int t) {
        theme = t; prefs.edit().putInt("theme", t).apply(); mood = null; cols = null; pending = 0;
        palette();
        drawBoard();
        if (t == Craft.THEME_ADAPTIVE) { removeCallbacks(lookUp); post(lookUp); }
    }

    /* Automatic: every second and a half a 32 x 18 copy of the top screen, made by the GPU, is read for its mood -- the hue
     * most of its colour leans to, how colourful and how light it is -- and for the colours of its left, middle and right.
     * A change holds for two looks in a row before the screen follows (a cut or a flash doesn't repaint it), and a black
     * screen (loading, a fade) is skipped. */
    private final Bitmap look = Bitmap.createBitmap(32, 18, Bitmap.Config.ARGB_8888);
    private boolean looking;
    private final Runnable lookUp = new Runnable() { @Override public void run() {
        if (theme != Craft.THEME_ADAPTIVE) return;
        postDelayed(this, 1500);
        android.view.SurfaceView top = ThorBridge.top;
        if (looking || top == null || android.os.Build.VERSION.SDK_INT < 24 || !top.getHolder().getSurface().isValid()) return;
        looking = true;
        try {
            android.view.PixelCopy.request(top, look, new android.view.PixelCopy.OnPixelCopyFinishedListener() { @Override public void onPixelCopyFinished(int r) { looking = false; if (r == android.view.PixelCopy.SUCCESS) read(); } }, getHandler());
        } catch (RuntimeException e) { looking = false; }
    } };
    private void read() {
        int n = 32 * 18; int[] px = new int[n]; look.getPixels(px, 0, 32, 0, 0, 32, 18);
        double hx = 0, hy = 0, cs = 0, ls = 0; double[][] col = new double[3][4];
        for (int k = 0; k < n; k++) {
            int p = px[k], r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255, mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
            float[] hsv = new float[3]; android.graphics.Color.RGBToHSV(r, g, b, hsv);
            float ch = (mx - mn) / 255f; double a = Math.toRadians(hsv[0]);
            hx += ch * Math.cos(a); hy += ch * Math.sin(a); cs += ch; ls += (0.299 * r + 0.587 * g + 0.114 * b) / 255;
            double w = 0.4 + (k / 32) / 17.0; double[] o = col[Math.min(2, (k % 32) * 3 / 32)];   /* (the rows nearer the bottom screen count more) */
            o[0] += r * w; o[1] += g * w; o[2] += b * w; o[3] += w;
        }
        float v = (float) (ls / n), c = (float) (cs / n), hue = (float) Math.toDegrees(Math.atan2(hy, hx));
        if (v < 0.035f) { if (v < 0.012f) black++; return; }
        black = 0;
        int[] cl = new int[3];
        for (int i = 0; i < 3; i++) {   /* each third's colour as light: its hue, more vivid, at full brightness (how strong is the picture's own brightness) */
            float[] hsv = new float[3]; android.graphics.Color.RGBToHSV((int) (col[i][0] / col[i][3]), (int) (col[i][1] / col[i][3]), (int) (col[i][2] / col[i][3]), hsv);
            hsv[1] = hsv[1] < 0.08f ? 0 : Math.min(1f, hsv[1] * 1.5f + 0.15f); hsv[2] = 1;
            cl[i] = android.graphics.Color.HSVToColor(hsv);
        }
        float[] now = {hue, c, v};
        boolean far = mood == null || cols == null || !same(mood, now);
        if (!far) for (int i = 0; i < 3; i++) for (int sh = 0; sh < 24; sh += 8) far |= Math.abs(((cl[i] >> sh) & 255) - ((cols[i] >> sh) & 255)) > 56;
        if (!far) { pending = 0; return; }
        if (mood != null && ++pending < 2) return;
        light(now, cl);
    }
    /* the same mood: as dark or as light (with a margin either way), and as grey or of a hue within 25 degrees */
    private static boolean same(float[] a, float[] b) {
        if ((a[2] < 0.30f) != (b[2] < 0.30f) && Math.abs(a[2] - b[2]) > 0.04f) return false;
        boolean ga = a[1] < 0.06f, gb = b[1] < 0.06f; if (ga || gb) return ga == gb;
        float d = Math.abs(a[0] - b[0]) % 360; if (d > 180) d = 360 - d; return d < 25;
    }

    /* ---- drawing */
    @Override protected void onDraw(Canvas c) {
        k.letters(lang);
        if (board != null) c.drawBitmap(board, 0, 0, null);
        if (fadeAt != 0 && old != null) {
            float t = (SystemClock.uptimeMillis() - fadeAt) / 1100f;
            if (t < 1) { fadePaint.setAlpha(Math.round(255 * (1 - t))); c.drawBitmap(old, 0, 0, fadePaint); postInvalidateOnAnimation(); } else fadeAt = 0;
        }
        if (!drawer) k.button(c, btnX, btnY, btnR, btnPressed, false);
        if (!drawer && !Craft.FLAT) k.tag(c, 142 * k.dp, btnY, 220 * k.dp, 44 * k.dp, -3, Craft.PAPER, Craft.INK, tr(Lang.PAD), null);
        if (!drawer && Craft.FLAT) {   /* (what the pad is, said once and quietly) */
            String s = tr(Lang.PAD).toUpperCase(java.util.Locale.ROOT);
            k.text.setTextAlign(android.graphics.Paint.Align.LEFT); k.text.setColor(Craft.LABEL); k.text.setAlpha(120); k.text.setLetterSpacing(0.16f); k.text.setTextSize(11 * k.dp);
            c.drawText(s, pad.left + 8 * k.dp, k.middle(btnY), k.text);
            k.text.setLetterSpacing(0); k.text.setAlpha(255); k.text.setTextAlign(android.graphics.Paint.Align.CENTER);
        }
        long now = SystemClock.uptimeMillis(); float dt = drawn == 0 ? 16 : Math.min(48, now - drawn); drawn = now;
        boolean anim = false;
        if (!drawer && theme == Craft.THEME_ADAPTIVE && place == 3) { k.wave(c, pad, 26 * k.dp, (now - loadAt) / 1000f); anim = true; }   /* (loading: the wave) */
        if (!drawer) for (int i = 0; i < MAX; i++) {
            float to = fdown[i] ? 1 : 0;
            if (fa[i] != to) { fa[i] = to > fa[i] ? Math.min(1, fa[i] + dt / 90f) : Math.max(0, fa[i] - dt / 360f); anim = true; }
            if (fa[i] > 0) k.glow(c, pad, 26 * k.dp, fx[i], fy[i], fa[i] * fa[i] * (3 - 2 * fa[i]));
        }
        if (drawer) drawDrawer(c);
        if (welcome) drawWelcome(c);
        if (anim) postInvalidateOnAnimation();
    }

    private final android.graphics.Paint fadePaint = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
    private void drawDrawer(Canvas c) {
        c.drawColor(Craft.BG);
        k.text.setColor(Craft.LABEL); k.text.setTextSize(22 * k.dp); k.text.setTextAlign(android.graphics.Paint.Align.LEFT);
        if (page) {
            c.drawText(tr(Lang.LANGUAGE), tags[0].left + 4 * k.dp, langs[0].top - 14 * k.dp, k.text);
            float title = k.text.measureText(tr(Lang.LANGUAGE));   /* (the game asks for its language once, as it starts) */
            k.text.setTextAlign(android.graphics.Paint.Align.RIGHT); k.fit(tr(Lang.LOSS), 13 * k.dp, tags[0].width() - title - 30 * k.dp);
            c.drawText(tr(Lang.LOSS), tags[0].right - 4 * k.dp, langs[0].top - 14 * k.dp, k.text);
        } else {
            if (Craft.FLAT) { k.fill.setStyle(android.graphics.Paint.Style.FILL); k.fill.setColor(Craft.TAB_OFF); c.drawRoundRect(tabBar, 14 * k.dp, 14 * k.dp, k.fill); }
            for (int i = 0; i < tabs.length; i++) drawTab(c, i);
        }
        k.text.setTextAlign(android.graphics.Paint.Align.CENTER);
        if (page) for (int i = 0; i < langs.length; i++) k.pick(c, langs[i], drawerPress == i, lang == i, Lang.NAMES[i]);
        else if (tab == 0) {   /* General: the Thor and this screen */
            row(c, 0, tr(Lang.LANGUAGE), tr(lang != started ? Lang.LOSS : Lang.LANGUAGE_NOTE), Lang.NAMES[lang], -1);
            row(c, 1, tr(Lang.VOLUME), tr(Lang.VOLUME_NOTE), Math.round(ThorBridge.getFloat("volume", 1f) * 100) + "%", -1);
            k.row(c, tags[2], drawerPress == 2, tr(Lang.THEME), tr(themeName(theme)), null, -1, themeAt(theme));
            row(c, 3, tr(Lang.BUZZ), tr(Lang.BUZZ_NOTE), null, ThorBridge.getInt("thor_buzz", 1));
            row(c, 4, tr(Lang.MOTION), tr(Lang.MOTION_NOTE), tiltName(), -1);
        } else if (tab == 1) {   /* Picture: the top screen */
            row(c, 0, tr(Lang.RES), tr(Lang.RES_NOTE), ThorBridge.renderScale() + "x", -1);
            row(c, 1, tr(Lang.SHARP), tr(Lang.SHARP_NOTE), sharpName(), -1);
            row(c, 2, tr(Lang.SMOOTH), tr(Lang.SMOOTH_NOTE), null, ThorBridge.getInt("frame_gen", 0));
            row(c, 3, tr(Lang.FPS), tr(Lang.FPS_NOTE), null, ThorBridge.fps() ? 1 : 0);
            row(c, 4, tr(Lang.MARK), tr(Lang.MARK_NOTE), null, ThorBridge.getInt("thor_rear_mark", 1));
        } else if (tab == 2) {   /* Tweaks: what changes the game itself (packs/PCSF00021/hooks.c) */
            row(c, 0, tr(Lang.SKIP_INTRO), tr(Lang.SKIP_INTRO_NOTE), null, ThorBridge.getInt("thor_skip_intro", 1));
            row(c, 1, tr(Lang.SKIP), tr(Lang.SKIP_NOTE), null, ThorBridge.getInt("thor_skip", 0));
            row(c, 2, tr(Lang.UNLOCK), tr(Lang.UNLOCK_NOTE), null, ThorBridge.getInt("thor_unlock_all", 0));
        } else {   /* Help (L2 and R2 are always on: nothing to switch here, only what they do) */
            k.helpCard(c, helps[0], 0, "L2", null, tr(Lang.H_L2), tr(Lang.H_L2_A), tr(Lang.H_L2_B));
            k.helpCard(c, helps[1], 0, "R2", null, tr(Lang.H_TILT), tr(Lang.H_TILT_A), tr(Lang.H_TILT_B));
            k.helpCard(c, helps[2], 3, "L2", "R2", tr(Lang.H_SHAKE), tr(Lang.H_SHAKE_A), tr(Lang.H_SHAKE_B));
            k.helpCard(c, helps[3], 1, null, null, tr(Lang.H_FELT), tr(Lang.H_FELT_A), tr(Lang.H_FELT_B));
            k.helpCard(c, helps[4], 2, "SELECT", "START", tr(Lang.SETTINGS), tr(Lang.H_MENU_A), tr(Lang.H_MENU_B));
        }
        if (lang != started) k.tag(c, restart.centerX(), restart.centerY(), restart.width(), restart.height(), drawerPress == RESTART ? 0 : -2, drawerPress == RESTART ? Craft.RED_DARK : Craft.RED, 0xFFFFFFFF, tr(Lang.RESTART), null);
        k.button(c, btnX, btnY, btnR, btnPressed, true);
        k.text.setColor(Craft.LABEL); k.text.setTextAlign(android.graphics.Paint.Align.RIGHT); k.fit(tr(page ? Lang.BACK : Lang.TO_GAME), 17 * k.dp, btnX - btnR - 28 * k.dp - restart.right);
        c.drawText(tr(page ? Lang.BACK : Lang.TO_GAME), btnX - btnR - (Craft.FLAT ? 6 : 14) * k.dp, k.middle(btnY), k.text); k.text.setTextAlign(android.graphics.Paint.Align.CENTER);
    }
    /* a tab. Craft: the accent, stitched, when it's the one open. Flat: the open piece of the one bar. */
    private void drawTab(Canvas c, int i) {
        boolean on = tab == i; RectF r = tabs[i]; float d = !Craft.FLAT && drawerPress == TAB + i && !on ? 2 * k.dp : 0, rad = (Craft.FLAT ? 10 : 12) * k.dp;
        RectF b = new RectF(r.left, r.top + d, r.right, r.bottom + d);
        k.fill.setStyle(android.graphics.Paint.Style.FILL);
        if (Craft.POP) {   /* a sticker each, in its own party colour when open: lifted, and a little crooked */
            c.save(); if (on) c.rotate(i % 2 == 0 ? -2.2f : 2.2f, r.centerX(), r.centerY());
            k.hard(c, on ? new RectF(r.left, r.top - 3 * k.dp, r.right, r.bottom) : b, rad, on ? Craft.POPC[i & 3] : Craft.TAB_OFF, on, (on ? 2.8f : 2f) * k.dp);
            k.text.setTextAlign(android.graphics.Paint.Align.CENTER); k.text.setColor(Craft.INK); k.fit(tr(TAB_NAMES[i]), 17 * k.dp, r.width() - 20 * k.dp);
            c.drawText(tr(TAB_NAMES[i]), b.centerX(), k.middle(b.centerY() - (on ? 1.5f * k.dp : 0)), k.text);
            c.restore();
            return;
        }
        if (Craft.FLAT) {
            if (on || drawerPress == TAB + i) { k.fill.setColor(on ? Craft.ACCENT : Craft.OFF); c.drawRoundRect(b, rad, rad, k.fill); }
        } else {
            k.fill.setColor(on ? Craft.ACCENT : Craft.TAB_OFF); c.drawRoundRect(b, rad, rad, k.fill);
            if (on) k.stitch(c, new RectF(b.left + 6 * k.dp, b.top + 6 * k.dp, b.right - 6 * k.dp, b.bottom - 6 * k.dp), 7 * k.dp, Craft.THREAD);
        }
        k.text.setTextAlign(android.graphics.Paint.Align.CENTER); k.text.setColor(on ? Craft.ON_ACCENT : Craft.LABEL); k.fit(tr(TAB_NAMES[i]), (Craft.FLAT ? 15 : 17) * k.dp, r.width() - 20 * k.dp);
        c.drawText(tr(TAB_NAMES[i]), b.centerX(), k.middle(b.centerY()), k.text);
    }
    private static final int RESTART = 100, TAB = 200, HELP = 3;
    private static final int[] TAB_NAMES = {Lang.TAB_GENERAL, Lang.TAB_PICTURE, Lang.TAB_MORE, Lang.TAB_HELP};
    private static final int[] ROWS = {5, 5, 3, 0};   /* (how many rows each tab has) */
    /* the themes, in the order they are offered */
    private static final int[] THEMES = {Craft.THEME_ADAPTIVE, Craft.THEME_PIANO, Craft.THEME_WHITE};
    private static int themeAt(int t) { for (int i = 0; i < THEMES.length; i++) if (THEMES[i] == t) return i; return 0; }
    private static int themeName(int t) { return t == Craft.THEME_PIANO ? Lang.THEME_PIANO : t == Craft.THEME_WHITE ? Lang.THEME_WHITE : Lang.THEME_ADAPT; }
    private String tr(int what) { return Lang.tr(lang, what); }
    private void row(Canvas c, int i, String title, String note, String value, int on) { k.row(c, tags[i], drawerPress == i, title, note, value, on < 0 ? -1 : on != 0 ? 1 : 0, -1); }

    private void drawWelcome(Canvas c) {
        float w = getWidth(), h = getHeight(), cw = w * .84f, ch = h * .62f, cx = w / 2, cy = h * .44f;
        RectF r = new RectF(cx - cw / 2, cy - ch / 2, cx + cw / 2, cy + ch / 2);
        k.fill.setStyle(android.graphics.Paint.Style.FILL);
        if (Craft.FLAT) {
            c.drawColor((Craft.BG & 0x00FFFFFF) | 0xE6000000);
            k.fill.setColor(Craft.PAPER); c.drawRoundRect(r, 18 * k.dp, 18 * k.dp, k.fill);
            k.line.setPathEffect(null); k.line.setColor(Craft.PAPER_EDGE); k.line.setAlpha(255); k.line.setStrokeWidth(1 * k.dp); c.drawRoundRect(r, 18 * k.dp, 18 * k.dp, k.line);
        } else {
            c.drawColor(Craft.POP ? (Craft.INK & 0x00FFFFFF) | 0xC0000000 : 0xB0302014);
            c.save(); c.rotate(-1.2f, cx, cy);
            if (Craft.POP) k.hard(c, r, 18 * k.dp, Craft.PAPER, true, 3 * k.dp); else {
            k.fill.setColor(0x44000000); c.drawRoundRect(r.left + 3 * k.dp, r.top + 6 * k.dp, r.right + 3 * k.dp, r.bottom + 6 * k.dp, 14 * k.dp, 14 * k.dp, k.fill);
            k.fill.setColor(Craft.PAPER); c.drawRoundRect(r, 14 * k.dp, 14 * k.dp, k.fill);
            k.stitch(c, new RectF(r.left + 10 * k.dp, r.top + 10 * k.dp, r.right - 10 * k.dp, r.bottom - 10 * k.dp), 10 * k.dp, Craft.PAPER_EDGE);
            }
        }
        k.text.setTextAlign(android.graphics.Paint.Align.CENTER); k.text.setColor(Craft.INK); k.text.setTextSize((Craft.FLAT ? 21 : 24) * k.dp);
        c.drawText(tr(Lang.HELP_TITLE), cx, r.top + 52 * k.dp, k.text);
        if (Craft.FLAT) k.text.setColor(Craft.LABEL);
        String[] lines = {tr(Lang.HELP1), tr(Lang.HELP2), "", tr(Lang.HELP3), "", tr(Lang.HELP4)};
        float y = r.top + 96 * k.dp;
        for (String s : lines) { k.fit(s, (Craft.FLAT ? 15 : 16) * k.dp, cw - 40 * k.dp); c.drawText(s, cx, y, k.text); y += 24 * k.dp; }
        if (!Craft.FLAT) c.restore();
        k.tag(c, cx, r.bottom + 34 * k.dp, 160 * k.dp, (Craft.FLAT ? 44 : 50) * k.dp, 2, Craft.FLAT ? Craft.ACCENT : Craft.RED, Craft.FLAT ? Craft.ON_ACCENT : 0xFFFFFFFF, tr(Lang.GOT_IT), null);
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
                fa[s] = 0;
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
        float x = e.getX(), y = e.getY(); touchX = x;
        RectF[] rows = page ? langs : tags;
        int hit = -1; for (int i = 0; i < (page ? rows.length : ROWS[tab]); i++) if (rows[i].contains(x, y)) hit = i;   /* (the Help cards aren't buttons) */
        if (lang != started && restart.contains(x, y)) hit = RESTART;
        if (!page) for (int i = 0; i < tabs.length; i++) if (tabs[i].contains(x, y)) hit = TAB + i;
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
            case 2: {   /* a swatch touched is that theme; anywhere else on the row, the next one */
                int t = -1; for (int n = 0; n < THEMES.length; n++) if (Math.abs(touchX - k.swatchX(tags[2], n)) < (Craft.SWATCH + Craft.SWATCH_GAP / 2) * k.dp) t = n;
                setTheme(THEMES[t >= 0 ? t : (themeAt(theme) + 1) % THEMES.length]); break;
            }
            case 3: flip("thor_buzz", 1); buzz(); break;
            case 4: {   /* how far the game turns for a tilt of the Thor: 1x, 1.5x, 2x, 3x, and round again (never off: the game needs it) */
                float g = ThorBridge.getFloat("gyro_gain", 1f);
                ThorBridge.setInt("gyro", 1); ThorBridge.setFloat("gyro_gain", g < 1.25f ? 1.5f : g < 1.75f ? 2f : g < 2.5f ? 3f : 1f);
                break;
            }
            case 10: { int n = ThorBridge.renderScale() % maxScale() + 1; ThorBridge.setRenderScale(n); break; }
            case 11: { float s = ThorBridge.getFloat("sharpen", 0.35f); ThorBridge.setFloat("sharpen", s <= 0.01f ? 0.35f : s < 0.5f ? 0.7f : 0f); break; }
            case 12: flip("frame_gen", 0); break;
            case 13: ThorBridge.setFps(!ThorBridge.fps()); break;
            case 14: flip("thor_rear_mark", 1); break;
            case 20: flip("thor_skip_intro", 1); break;
            case 21: flip("thor_skip", 0); break;
            case 22: flip("thor_unlock_all", 0); break;
        }
    }
    private String tiltName() {
        float g = ThorBridge.getFloat("gyro_gain", 1f); return (g == Math.round(g) ? String.valueOf(Math.round(g)) : String.valueOf(g)) + "x";
    }
    private static void flip(String key, int def) { ThorBridge.setInt(key, ThorBridge.getInt(key, def) != 0 ? 0 : 1); }

    /* the Thor Lite (Snapdragon 865) is offered up to 2x, the others 3x: the picture past that isn't worth its frames on a
     * 1920x1080 screen */
    private static int maxScale() { return ThorBottom.lite() ? 2 : 3; }

    /* a short, soft buzz as a finger lands on the pad: the touch is felt behind, where it can't be seen */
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
        if (open) for (int s = 0; s < MAX; s++) { if (fdown[s]) { fdown[s] = false; send(s); fid[s] = -1; } fa[s] = 0; }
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
            int p = black >= 2 ? 3 : ThorBridge.place();   /* Automatic: the screen follows where the player is */
            if (p != place) { place = p; if (p == 3) loadAt = SystemClock.uptimeMillis(); if (theme == Craft.THEME_ADAPTIVE) { palette(); drawBoard(); } }
            if (menus < 0 && ThorBridge.getInt("gyro", 1) == 0) ThorBridge.setInt("gyro", 1);   /* (it could be turned off once: the game's tilt levels can't be played without it) */
            int n = ThorBridge.menu();
            if (menus >= 0 && n != menus) { if (drawer && page) { page = false; invalidate(); } else openDrawer(!drawer); }
            menus = n;
        }
        postDelayed(this, 80);
    } };
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(menuPoll); if (theme == Craft.THEME_ADAPTIVE) post(lookUp); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(menuPoll); removeCallbacks(lookUp); super.onDetachedFromWindow(); }

    private int slot(int pointer) {
        if (pointer >= 0) { for (int i = 0; i < MAX; i++) if (fid[i] == pointer) return i; return -1; }
        int free = -1; for (int i = 0; i < MAX; i++) if (fid[i] < 0 && (free < 0 || fa[i] < fa[free])) free = i;   /* (a free one: the least lit, so a fading light isn't moved) */
        return free;
    }
    private void send(int s) {
        ThorBridge.rearTouch(s, (fx[s] - pad.left) / pad.width(), (fy[s] - pad.top) / pad.height(), fdown[s]);
    }
    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : v > hi ? hi : v; }
}
