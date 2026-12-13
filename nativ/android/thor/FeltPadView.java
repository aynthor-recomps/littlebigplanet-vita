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
    private float btnX, btnY, btnR;   /* the settings button (the rightmost), the row's height and the buttons' size */
    private final float[] bx = new float[3];   /* the bottom row, left to right: the touch pad's look, the tweaks, the settings */
    private static final int[] ICONS = {Craft.ICON_PAD, Craft.ICON_TWEAKS, Craft.ICON_COG};
    private int btnDown = -1;   /* the one being pressed */
    private final float[] fx = new float[MAX], fy = new float[MAX];
    private final boolean[] fdown = new boolean[MAX];
    private final int[] fid = new int[MAX];
    private final float[] fa = new float[MAX];   /* how lit the pad is under each finger (0-1): up as it lands, down after it lifts */
    private long drawn;
    private boolean drawer, welcome, btnPressed;
    private int drawerPress = -1;
    private final RectF[] tags = new RectF[5];   /* the settings, a row each */
    private final RectF[] tabs = {new RectF(), new RectF(), new RectF()};   /* ... the settings' tabs: General, Picture, Help */
    private final RectF tabBar = new RectF();
    private float touchX;
    private final RectF[] helps = {new RectF(), new RectF(), new RectF(), new RectF(), new RectF()};   /* the Help page's cards */
    private int tab;
    private final RectF[] langs = new RectF[Lang.KEYS.length];   /* the languages page */
    private final RectF restart = new RectF();
    private int page, entry;   /* what the drawer shows: 0 the settings' tabs, PAGE_LANG the languages, PAGE_LOOK the touch pad's look,
                                * PAGE_TWEAKS the game's tweaks; and the one its button opened (Back from there closes it) */
    private static final int PAGE_LANG = 1, PAGE_LOOK = 2, PAGE_TWEAKS = 3;
    private boolean asking;   /* "Unlock the Moon?" over the tweaks */
    private final RectF askYes = new RectF(), askNo = new RectF();
    private Bitmap boardPic;   /* the player's own picture around the pad (null: the theme's board) */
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
        look();
        if (theme != Craft.THEME_PIANO && theme != Craft.THEME_WHITE) theme = Craft.THEME_ADAPTIVE;   /* (Classic, as it was, is Automatic) */
        palette();
    }
    /* the touch pad's look as the player left it: shapes, button colour, name, pictures */
    private void look() {
        Craft.SYMBOLS = prefs.getBoolean("pad_symbols", true);
        int ci = prefs.getInt("cog_color", 0); Craft.COG = ci > 0 && ci < Craft.COGS.length ? Craft.COGS[ci] : 0;
        Craft.PAD_PIC = picture("pad"); boardPic = picture("board");
    }
    private java.io.File pictureFile(String which) { return new java.io.File(getContext().getFilesDir(), "thor_" + which + ".jpg"); }
    private Bitmap picture(String which) {
        java.io.File f = pictureFile(which); if (!f.isFile()) return null;
        try { return android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath()); } catch (Throwable e) { return null; }
    }
    private final Runnable pictureIn = new Runnable() { @Override public void run() { look(); drawBoard(); } };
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
        for (int i = 0; i < 3; i++) bx[i] = btnX - (2 - i) * (btnR * 2 + 16 * k.dp);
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
        float aw = Math.min(w - 2 * m, 560 * k.dp), bw = (aw - 3 * gap) / 2, by = h * .44f + h * .24f - 70 * k.dp;
        askNo.set(w / 2f - aw / 2 + gap, by, w / 2f - aw / 2 + gap + bw, by + 50 * k.dp); askYes.set(askNo.right + gap, by, askNo.right + gap + bw, by + 50 * k.dp);
    }

    /* the board, in the palette as it is now; the one before it fading out over 1.1 s */
    private void drawBoard() {
        int w = getWidth(), h = getHeight(); if (w <= 0 || h <= 0) return;
        Bitmap b = old != null && old.getWidth() == w && old.getHeight() == h ? old : Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        old = board; fadeAt = old != null ? SystemClock.uptimeMillis() : 0;
        Canvas c = new Canvas(b);
        k.cardboard(c, w, h);
        if (boardPic != null) { RectF all = new RectF(0, 0, w, h); k.cover(c, boardPic, all); k.shade(c, all, 0, .45f); }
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
        if (!drawer && kbSeq < 0) for (int b = 0; b < 3; b++) k.button(c, bx[b], btnY, btnR, btnDown == b, false, ICONS[b]);
        if (!drawer && kbSeq < 0) drawCaption(c);
        long now = SystemClock.uptimeMillis(); float dt = drawn == 0 ? 16 : Math.min(48, now - drawn); drawn = now;
        boolean anim = false;
        if (kbSeq >= 0) { drawKeyboard(c, now); if (welcome) drawWelcome(c); return; }
        if (!drawer && theme == Craft.THEME_ADAPTIVE && place == 3 && Craft.SYMBOLS) { k.wave(c, pad, 26 * k.dp, (now - loadAt) / 1000f); anim = true; }   /* (loading: the wave) */
        if (!drawer) for (int i = 0; i < MAX; i++) {
            float to = fdown[i] ? 1 : 0;
            if (fa[i] != to) { fa[i] = to > fa[i] ? Math.min(1, fa[i] + dt / 90f) : Math.max(0, fa[i] - dt / 360f); anim = true; }
            if (fa[i] > 0) k.glow(c, pad, 26 * k.dp, fx[i], fy[i], fa[i] * fa[i] * (3 - 2 * fa[i]));
        }
        if (drawer) drawDrawer(c);
        if (welcome) drawWelcome(c);
        if (anim) postInvalidateOnAnimation();
    }

    /* left of the buttons, quietly: what the pad is, how to reach the settings from the controller, and the app's version */
    private String version;
    private void drawCaption(Canvas c) {
        if (version == null) try { version = "v" + getContext().getPackageManager().getPackageInfo(getContext().getPackageName(), 0).versionName; } catch (Exception e) { version = ""; }
        float x = pad.left + 6 * k.dp, room = bx[0] - btnR - 14 * k.dp - x; if (room < 80 * k.dp) return;
        String one = tr(Lang.PAD); one = one.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + one.substring(1);
        String two = "SELECT + START  \u00b7  " + tr(Lang.SETTINGS);
        int col = boardPic != null ? 0xFFFFFFFF : Craft.POP ? Craft.PAPER : Craft.LABEL;
        k.text.setTextAlign(android.graphics.Paint.Align.LEFT);
        k.text.setColor(col); k.text.setAlpha(Craft.POP ? 235 : 200); k.fit(one, 15 * k.dp, room - 44 * k.dp);
        float y1 = btnY - 4 * k.dp; c.drawText(one, x, y1, k.text);
        float w1 = k.text.measureText(one);
        k.text.setAlpha(Craft.POP ? 170 : 110); k.text.setTextSize(11 * k.dp); c.drawText(version, x + w1 + 8 * k.dp, y1, k.text);
        k.text.setLetterSpacing(0.06f); k.fit(two, 11.5f * k.dp, room); c.drawText(two, x, btnY + 15 * k.dp, k.text);
        k.text.setLetterSpacing(0); k.text.setAlpha(255); k.text.setTextAlign(android.graphics.Paint.Align.CENTER);
    }
    private final android.graphics.Paint fadePaint = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
    private void drawDrawer(Canvas c) {
        c.drawColor(Craft.BG);
        k.text.setColor(Craft.LABEL); k.text.setTextSize(22 * k.dp); k.text.setTextAlign(android.graphics.Paint.Align.LEFT);
        if (page == PAGE_LOOK || page == PAGE_TWEAKS) c.drawText(tr(page == PAGE_LOOK ? Lang.PAD_LOOK : Lang.TAB_MORE), tags[0].left + 4 * k.dp, k.middle(tabBar.centerY()), k.text);
        else if (page == PAGE_LANG) {
            c.drawText(tr(Lang.LANGUAGE), tags[0].left + 4 * k.dp, langs[0].top - 14 * k.dp, k.text);
            float title = k.text.measureText(tr(Lang.LANGUAGE));   /* (the game asks for its language once, as it starts) */
            k.text.setTextAlign(android.graphics.Paint.Align.RIGHT); k.fit(tr(Lang.LOSS), 13 * k.dp, tags[0].width() - title - 30 * k.dp);
            c.drawText(tr(Lang.LOSS), tags[0].right - 4 * k.dp, langs[0].top - 14 * k.dp, k.text);
        } else {
            if (Craft.FLAT) { k.fill.setStyle(android.graphics.Paint.Style.FILL); k.fill.setColor(Craft.TAB_OFF); c.drawRoundRect(tabBar, 14 * k.dp, 14 * k.dp, k.fill); }
            for (int i = 0; i < tabs.length; i++) drawTab(c, i);
        }
        k.text.setTextAlign(android.graphics.Paint.Align.CENTER);
        if (page == PAGE_LANG) for (int i = 0; i < langs.length; i++) k.pick(c, langs[i], drawerPress == i, lang == i, Lang.NAMES[i]);
        else if (page == PAGE_LOOK) {   /* the touch pad: its shapes, the player's pictures, the buttons' colour */
            row(c, 0, tr(Lang.SYMBOLS), tr(Lang.SYMBOLS_NOTE), null, Craft.SYMBOLS ? 1 : 0);
            row(c, 1, tr(Lang.PAD_PIC), tr(Lang.PAD_PIC_NOTE), tr(Craft.PAD_PIC != null ? Lang.REMOVE : Lang.CHOOSE_PIC), -1);
            row(c, 2, tr(Lang.BOARD_PIC), tr(Lang.BOARD_PIC_NOTE), tr(boardPic != null ? Lang.REMOVE : Lang.CHOOSE_PIC), -1);
            row(c, 3, tr(Lang.COG), tr(Lang.COG_NOTE), Craft.COG != 0 ? "      " : tr(Lang.THEME), -1);
            if (Craft.COG != 0) {   /* (the colour itself, in its pill) */
                k.text.setTextSize(15 * k.dp); float pw = Math.max(50 * k.dp, k.text.measureText("      ") + 24 * k.dp), cx = tags[3].right - 16 * k.dp - pw / 2, cy = tags[3].centerY() + (drawerPress == 3 && !Craft.FLAT ? (Craft.POP ? 4 : 2) * k.dp : 0);
                k.fill.setStyle(android.graphics.Paint.Style.FILL); k.fill.setColor(Craft.COG); c.drawCircle(cx, cy, 10 * k.dp, k.fill);
                k.line.setPathEffect(null); k.line.setColor(Craft.INK); k.line.setAlpha(110); k.line.setStrokeWidth(1.2f * k.dp); c.drawCircle(cx, cy, 10 * k.dp, k.line); k.line.setAlpha(255);
            }
        } else if (page == 0 && tab == 0) {   /* General: the Thor and this screen */
            row(c, 0, tr(Lang.LANGUAGE), tr(lang != started ? Lang.LOSS : Lang.LANGUAGE_NOTE), Lang.NAMES[lang], -1);
            row(c, 1, tr(Lang.VOLUME), tr(Lang.VOLUME_NOTE), Math.round(ThorBridge.getFloat("volume", 1f) * 100) + "%", -1);
            k.row(c, tags[2], drawerPress == 2, tr(Lang.THEME), tr(themeName(theme)), null, -1, themeAt(theme));
            row(c, 3, tr(Lang.BUZZ), tr(Lang.BUZZ_NOTE), null, ThorBridge.getInt("thor_buzz", 1));
            row(c, 4, tr(Lang.MOTION), tr(Lang.MOTION_NOTE), tiltName(), -1);
        } else if (page == 0 && tab == 1) {   /* Picture: the top screen */
            row(c, 0, tr(Lang.RES), tr(Lang.RES_NOTE), ThorBridge.renderScale() + "x", -1);
            row(c, 1, tr(Lang.SHARP), tr(Lang.SHARP_NOTE), sharpName(), -1);
            row(c, 2, tr(Lang.SMOOTH), tr(Lang.SMOOTH_NOTE), null, ThorBridge.getInt("frame_gen", 0));
            row(c, 3, tr(Lang.FPS), tr(Lang.FPS_NOTE), null, ThorBridge.fps() ? 1 : 0);
        } else if (page == PAGE_TWEAKS) {   /* Tweaks: what changes the game itself (packs/PCSF00021/hooks.c) */
            row(c, 0, tr(Lang.SKIP_INTRO), tr(Lang.SKIP_INTRO_NOTE), null, ThorBridge.getInt("thor_skip_intro", 1));
            row(c, 1, tr(Lang.SKIP), tr(Lang.SKIP_NOTE), null, ThorBridge.getInt("thor_skip", 0));
            row(c, 2, tr(Lang.UNLOCK), tr(Lang.UNLOCK_NOTE), null, ThorBridge.getInt("thor_unlock_all", 0));
            row(c, 3, tr(Lang.MOON), tr(Lang.MOON_NOTE), tr(ThorBridge.getInt("thor_moon", 0) != 0 ? Lang.UNLOCKED : Lang.UNLOCK_IT), -1);
        } else if (page == 0) {   /* Help (L2 and R2 are always on: nothing to switch here, only what they do) */
            k.helpCard(c, helps[0], 0, "L2", null, tr(Lang.H_L2), tr(Lang.H_L2_A), tr(Lang.H_L2_B));
            k.helpCard(c, helps[1], 0, "R2", null, tr(Lang.H_TILT), tr(Lang.H_TILT_A), tr(Lang.H_TILT_B));
            k.helpCard(c, helps[2], 3, "L2", "R2", tr(Lang.H_SHAKE), tr(Lang.H_SHAKE_A), tr(Lang.H_SHAKE_B));
            k.helpCard(c, helps[3], 1, null, null, tr(Lang.H_FELT), tr(Lang.H_FELT_A), tr(Lang.H_FELT_B));
            k.helpCard(c, helps[4], 2, "SELECT", "START", tr(Lang.SETTINGS), tr(Lang.H_MENU_A), tr(Lang.H_MENU_B));
        }
        if (lang != started) k.tag(c, restart.centerX(), restart.centerY(), restart.width(), restart.height(), drawerPress == RESTART ? 0 : -2, drawerPress == RESTART ? Craft.RED_DARK : Craft.RED, 0xFFFFFFFF, tr(Lang.RESTART), null);
        k.button(c, btnX, btnY, btnR, btnPressed, true);
        k.text.setColor(Craft.LABEL); k.text.setTextAlign(android.graphics.Paint.Align.RIGHT); k.fit(tr(page != entry ? Lang.BACK : Lang.TO_GAME), 17 * k.dp, btnX - btnR - 28 * k.dp - restart.right);
        c.drawText(tr(page != entry ? Lang.BACK : Lang.TO_GAME), btnX - btnR - (Craft.FLAT ? 6 : 14) * k.dp, k.middle(btnY), k.text); k.text.setTextAlign(android.graphics.Paint.Align.CENTER);
        if (asking) drawAsk(c);
    }
    /* "Unlock the Moon?": what it does and that it stays, Cancel or Unlock */
    private void drawAsk(Canvas c) {
        float w = getWidth(), h = getHeight(), cw = Math.min(w - 44 * k.dp, 600 * k.dp), cx = w / 2, cy = h * .44f;
        RectF r = new RectF(cx - cw / 2, cy - h * .24f, cx + cw / 2, cy + h * .24f);
        c.drawColor((Craft.BG & 0x00FFFFFF) | 0xD8000000);
        k.fill.setStyle(android.graphics.Paint.Style.FILL); k.fill.setColor(Craft.PAPER); c.drawRoundRect(r, 18 * k.dp, 18 * k.dp, k.fill);
        k.line.setPathEffect(null); k.line.setColor(Craft.PAPER_EDGE); k.line.setAlpha(255); k.line.setStrokeWidth(1 * k.dp); c.drawRoundRect(r, 18 * k.dp, 18 * k.dp, k.line);
        k.text.setTextAlign(android.graphics.Paint.Align.CENTER); k.text.setColor(Craft.INK); k.fit(tr(Lang.MOON_ASK_TITLE), 22 * k.dp, cw - 40 * k.dp);
        c.drawText(tr(Lang.MOON_ASK_TITLE), cx, r.top + 56 * k.dp, k.text);
        k.text.setColor(Craft.LABEL); k.text.setTextSize(16 * k.dp);
        float y = r.top + 104 * k.dp; for (String line : wrap(tr(Lang.MOON_ASK), cw - 56 * k.dp)) { c.drawText(line, cx, y, k.text); y += 25 * k.dp; }
        k.tag(c, askNo.centerX(), askNo.centerY(), askNo.width(), askNo.height(), 0, drawerPress == ASK_NO ? Craft.PAPER_EDGE : Craft.OFF, Craft.INK, tr(Lang.CANCEL), null);
        k.tag(c, askYes.centerX(), askYes.centerY(), askYes.width(), askYes.height(), 0, drawerPress == ASK_YES ? Craft.ACCENT_DARK : Craft.ACCENT, Craft.ON_ACCENT, tr(Lang.UNLOCK_IT), null);
    }
    /* words in lines no wider than room (at the text's size as it is) */
    private java.util.List<String> wrap(String s, float room) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>(); StringBuilder l = new StringBuilder();
        for (String word : s.split(" ")) {
            String t = l.length() == 0 ? word : l + " " + word;
            if (k.text.measureText(t) > room && l.length() > 0) { out.add(l.toString()); l.setLength(0); l.append(word); } else { l.setLength(0); l.append(t); }
        }
        if (l.length() > 0) out.add(l.toString()); return out;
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
    private static final int RESTART = 100, TAB = 200, ASK_YES = 300, ASK_NO = 301;
    private static final int[] TAB_NAMES = {Lang.TAB_GENERAL, Lang.TAB_PICTURE, Lang.TAB_HELP};
    private static final int[] ROWS = {5, 4, 0};   /* (how many rows each tab has) */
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
        if (kbSeq >= 0) return keyboardTouch(e, a, idx);
        if (drawer) return drawerTouch(e, a);
        switch (a) {
            case MotionEvent.ACTION_DOWN: case MotionEvent.ACTION_POINTER_DOWN: {
                float x = e.getX(idx), y = e.getY(idx);
                for (int b = 0; b < 3; b++) if (Math.hypot(x - bx[b], y - btnY) < btnR * 1.25f) { btnDown = b; invalidate(); return true; }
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
                if (btnDown >= 0 && a != MotionEvent.ACTION_POINTER_UP) {
                    int b = btnDown; btnDown = -1;
                    if (a == MotionEvent.ACTION_UP && Math.hypot(e.getX(idx) - bx[b], e.getY(idx) - btnY) < btnR * 1.5f) openDrawer(true, b == 0 ? PAGE_LOOK : b == 1 ? PAGE_TWEAKS : 0);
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
        if (asking) {   /* the question takes every touch until it's answered */
            int hit = askYes.contains(x, y) ? ASK_YES : askNo.contains(x, y) ? ASK_NO : -1;
            if (a == MotionEvent.ACTION_DOWN) drawerPress = hit;
            else if (a == MotionEvent.ACTION_UP) { if (hit >= 0 && hit == drawerPress) { asking = false; if (hit == ASK_YES) ThorBridge.setInt("thor_moon", 1); } drawerPress = -1; }
            else if (a == MotionEvent.ACTION_CANCEL) drawerPress = -1;
            invalidate(); return true;
        }
        RectF[] rows = page == PAGE_LANG ? langs : tags;
        int hit = -1; for (int i = 0; i < (page == PAGE_LANG ? rows.length : page == PAGE_LOOK ? 4 : page == PAGE_TWEAKS ? 4 : ROWS[tab]); i++) if (rows[i].contains(x, y)) hit = i;   /* (the Help cards aren't buttons) */
        if (lang != started && restart.contains(x, y)) hit = RESTART;
        if (page == 0) for (int i = 0; i < tabs.length; i++) if (tabs[i].contains(x, y)) hit = TAB + i;
        if (a == MotionEvent.ACTION_DOWN) drawerPress = hit;
        else if (a == MotionEvent.ACTION_UP) {
            if (hit == RESTART && drawerPress == RESTART) restart();
            else if (hit >= TAB && hit == drawerPress) tab = hit - TAB;
            else if (hit >= 0 && hit == drawerPress && page == PAGE_LANG) { lang = hit; ThorBridge.setString("game_language", Lang.KEYS[hit]); }
            else if (hit >= 0 && hit == drawerPress && page == PAGE_LOOK) chooseLook(hit);
            else if (hit >= 0 && hit == drawerPress && page == PAGE_TWEAKS) chooseTweak(hit);
            else if (hit >= 0 && hit == drawerPress) choose(hit);
            else if (hit < 0 && y > btnY - btnR * 1.3f && x > btnX - 230 * k.dp) { if (page != entry) page = entry; else openDrawer(false, 0); }
            drawerPress = -1;
        } else if (a == MotionEvent.ACTION_CANCEL) drawerPress = -1;
        invalidate();
        return true;
    }

    private void choose(int i) {
        switch (tab * 10 + i) {
            case 0: page = PAGE_LANG; break;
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
        }
    }
    /* the game's tweaks; the Moon asks first (it stays in the save) and, once unlocked, stays so */
    private void chooseTweak(int i) {
        switch (i) {
            case 0: flip("thor_skip_intro", 1); break;
            case 1: flip("thor_skip", 0); break;
            case 2: flip("thor_unlock_all", 0); break;
            case 3: if (ThorBridge.getInt("thor_moon", 0) == 0) asking = true; break;
        }
    }
    /* the touch pad's look: shapes on/off, a picture chosen (the system's picker on the top screen) or taken away, the
     * button's colour round the list, the pad's name on/off */
    private void chooseLook(int i) {
        switch (i) {
            case 0: prefs.edit().putBoolean("pad_symbols", !Craft.SYMBOLS).apply(); break;
            case 1: case 2: {
                String which = i == 1 ? "pad" : "board";
                if ((i == 1 ? Craft.PAD_PIC : boardPic) != null) { pictureFile(which).delete(); break; }
                if (ThorBottom.pickPicture != null) ThorBottom.pickPicture.accept(which);
                return;
            }
            case 3: prefs.edit().putInt("cog_color", (prefs.getInt("cog_color", 0) + 1) % Craft.COGS.length).apply(); break;
        }
        look(); drawBoard();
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

    private void openDrawer(boolean open, int to) {
        drawer = open; page = entry = open ? to : 0; asking = false;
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
            if (menus >= 0 && n != menus && kbSeq < 0) { if (drawer && page != entry) { page = entry; invalidate(); } else openDrawer(!drawer, 0); }
            imePoll();
            menus = n;
        }
        postDelayed(this, 80);
    } };
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); ThorBottom.pictureChanged = pictureIn; post(menuPoll); if (theme == Craft.THEME_ADAPTIVE) post(lookUp); }
    @Override protected void onDetachedFromWindow() { if (ThorBottom.pictureChanged == pictureIn) ThorBottom.pictureChanged = null; removeCallbacks(menuPoll); removeCallbacks(lookUp); super.onDetachedFromWindow(); }

    private int slot(int pointer) {
        if (pointer >= 0) { for (int i = 0; i < MAX; i++) if (fid[i] == pointer) return i; return -1; }
        int free = -1; for (int i = 0; i < MAX; i++) if (fid[i] < 0 && (free < 0 || fa[i] < fa[free])) free = i;   /* (a free one: the least lit, so a fading light isn't moved) */
        return free;
    }
    private void send(int s) {
        ThorBridge.rearTouch(s, (fx[s] - pad.left) / pad.width(), (fy[s] - pad.top) / pad.height(), fdown[s]);
    }
    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : v > hi ? hi : v; }

    /* ---- the keyboard: a text the game asks for (its sceImeDialog: a level's name, a value to type) is typed here, on the
     * bottom screen, and shows on the top screen's card as it goes (overlay.cpp). OK or Cancel here, or Cross / Circle on the
     * controller up there. Pages: letters, accented letters, symbols, Cyrillic; a number the game asks for gets a keypad. */
    private int kbSeq = -1, kbAnswered = -1, kbType, kbMax, kbPage;
    private boolean kbPass, kbShift;
    private String kbTitle = "";
    private final StringBuilder kb = new StringBuilder();
    private static final int K_CHAR = 0, K_SHIFT = 1, K_BACK = 2, K_PAGE = 3, K_SPACE = 4, K_OK = 5, K_CANCEL = 6;
    private static final class Key { final RectF r = new RectF(); String out; int kind; float units; Key(int k, String o, float u) { kind = k; out = o; units = u; } }
    private final java.util.ArrayList<Key> keys = new java.util.ArrayList<>();
    private final RectF kbField = new RectF();
    private final int[] kbDown = new int[10];   /* the key under each pointer id (-1 none) */
    private int kbBuilt = -1;   /* the page and shift the keys were laid out for */
    private static final String[][] KB_ROWS = {
        {"1234567890", "qwertyuiop", "asdfghjkl'", "zxcvbnm", ",."},
        {"1234567890", "àáâãäåæçèé", "êëìíîïñòóô", "õöøùúûü", "ßœ"},
        {"1234567890", "!?@#&*()-_", "+=/:;\"%€$~", "<>[]{}^", ",."},
        {"1234567890", "йцукенгшщзхъ", "фывапролджэё", "ячсмитьбю", ",."},
    };
    private static final String[] KB_PAGE_NAME = {"ABC", "ÀÉ", "?!#", "АБВ"};
    private boolean numeric() { return kbType == 2 || kbType == 3; }
    private int nextPage() { return kbType == 1 ? (kbPage == 0 ? 2 : 0) : (kbPage + 1) % 4; }

    private void imePoll() {
        String s; try { s = ThorBridge.ime(); } catch (UnsatisfiedLinkError e) { return; }
        if (s == null) { if (kbSeq >= 0) { kbSeq = -1; invalidate(); } return; }
        String[] f = s.split("\t", -1); if (f.length < 7) return;
        int seq; try { seq = Integer.parseInt(f[0]); } catch (NumberFormatException e) { return; }
        if (seq == kbSeq || seq == kbAnswered) return;
        if (drawer) openDrawer(false, 0);
        for (int i = 0; i < MAX; i++) if (fdown[i]) { fdown[i] = false; send(i); fid[i] = -1; }
        kbSeq = seq; kbType = parse(f[1]); kbMax = Math.max(1, parse(f[2])); kbPass = parse(f[4]) != 0; kbTitle = f[5];
        kb.setLength(0); kb.append(f[6]); kbPage = 0; kbShift = false; kbBuilt = -1;
        java.util.Arrays.fill(kbDown, -1);
        invalidate();
    }
    private static int parse(String v) { try { return Integer.parseInt(v.trim()); } catch (NumberFormatException e) { return 0; } }

    private void layoutKeys() {
        int want = kbPage * 2 + (kbShift ? 1 : 0) + (numeric() ? 100 : 0);
        if (want == kbBuilt && !keys.isEmpty()) return;
        kbBuilt = want; keys.clear();
        float w = getWidth(), h = getHeight(), m = 22 * k.dp, gap = 8 * k.dp;
        kbField.set(m, m + 46 * k.dp, w - m, m + 46 * k.dp + 62 * k.dp);
        float top = kbField.bottom + 20 * k.dp, bottom = h - m, rh = (bottom - top - gap * 4) / 5;
        java.util.ArrayList<java.util.ArrayList<Key>> rows = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) rows.add(new java.util.ArrayList<>());
        if (numeric()) {
            String[] n = {"123", "456", "789", kbType == 3 ? "-0," : "-0."};
            for (int r = 0; r < 4; r++) for (char ch : n[r].toCharArray()) rows.get(r).add(new Key(K_CHAR, String.valueOf(ch), 1));
            if (kbType == 3) rows.get(3).add(new Key(K_CHAR, ".", 1));
            rows.get(4).add(new Key(K_BACK, "⌫", 1)); rows.get(4).add(new Key(K_CANCEL, null, 1)); rows.get(4).add(new Key(K_OK, "OK", 1));
        } else {
            String[] page = KB_ROWS[kbPage];
            for (int r = 0; r < 3; r++) for (int i = 0; i < page[r].length(); i++) rows.get(r).add(new Key(K_CHAR, cased(page[r].substring(i, i + 1)), 1));
            rows.get(3).add(new Key(K_SHIFT, "⇧", 1.5f));
            for (int i = 0; i < page[3].length(); i++) rows.get(3).add(new Key(K_CHAR, cased(page[3].substring(i, i + 1)), 1));
            rows.get(3).add(new Key(K_BACK, "⌫", 1.5f));
            java.util.ArrayList<Key> r4 = rows.get(4);
            r4.add(new Key(K_PAGE, KB_PAGE_NAME[nextPage()], 1.5f));
            r4.add(new Key(K_CHAR, cased(page[4].substring(0, 1)), 1));
            r4.add(new Key(K_SPACE, " ", 2.5f));
            r4.add(new Key(K_CHAR, cased(page[4].substring(1, 2)), 1));
            r4.add(new Key(K_CANCEL, null, 2));
            r4.add(new Key(K_OK, "OK", 2));
        }
        for (int r = 0; r < 5; r++) {
            java.util.ArrayList<Key> row = rows.get(r); float units = 0; for (Key q : row) units += q.units;
            float unit = Math.min((w - 2 * m + gap) / Math.max(units, numeric() ? 3 : 10), (w - 2 * m + gap) / units), x = (w - unit * units + gap) / 2, y = top + r * (rh + gap);
            for (Key q : row) { q.r.set(x, y, x + q.units * unit - gap, y + rh); x += q.units * unit; keys.add(q); }
        }
    }
    private String cased(String c) { if (!kbShift) return c; String u = c.toUpperCase(java.util.Locale.ROOT); return u.length() == 1 ? u : c; }

    private void drawKeyboard(Canvas c, long now) {
        layoutKeys();
        c.drawColor(Craft.BG);
        k.text.setTextAlign(android.graphics.Paint.Align.LEFT); k.text.setColor(Craft.LABEL);
        String title = kbTitle.isEmpty() ? tr(Lang.TYPE) : kbTitle; k.fit(title, 19 * k.dp, getWidth() - 44 * k.dp);
        c.drawText(title, 26 * k.dp, k.middle(22 * k.dp + 22 * k.dp), k.text);
        String shown = kbPass ? new String(new char[kb.length()]).replace('\0', '•') : kb.toString();
        k.field(c, kbField, shown, (now / 530) % 2 == 0, kb.length() + " / " + kbMax);
        for (int i = 0; i < keys.size(); i++) {
            Key q = keys.get(i); boolean pressed = false; for (int d : kbDown) pressed |= d == i;
            String lab = q.kind == K_CANCEL ? tr(Lang.CANCEL) : q.kind == K_SPACE ? tr(Lang.SPACE_KEY) : q.out;
            boolean on = q.kind == K_OK || (q.kind == K_SHIFT && kbShift);
            k.key(c, q.r, pressed, lab, on, (q.kind == K_CHAR ? 22 : 16) * k.dp);
        }
        postInvalidateDelayed(530 - now % 530);   /* (the caret) */
    }

    private final Runnable backRepeat = new Runnable() { @Override public void run() {
        boolean held = false; for (int d : kbDown) held |= d >= 0 && d < keys.size() && keys.get(d).kind == K_BACK;
        if (!held || kbSeq < 0) return;
        backspace(); postDelayed(this, 70);
    } };
    private void backspace() {
        if (kb.length() == 0) return;
        int n = kb.length(), cut = n >= 2 && Character.isLowSurrogate(kb.charAt(n - 1)) ? 2 : 1;
        kb.setLength(n - cut); changed();
    }
    private void changed() { try { ThorBridge.imeText(kbSeq, kb.toString()); } catch (UnsatisfiedLinkError ignored) {} invalidate(); }
    private void press(Key q) {
        switch (q.kind) {
            case K_CHAR: case K_SPACE: {
                String t = q.out;
                if (kbType == 1 && t.charAt(0) >= 0x80) return;   /* (Basic Latin: ASCII only, as the console's) */
                if (kb.length() + t.length() > kbMax) return;
                kb.append(t); if (kbShift && q.kind == K_CHAR) { kbShift = false; kbBuilt = -1; }
                changed(); break;
            }
            case K_SHIFT: kbShift = !kbShift; kbBuilt = -1; break;
            case K_BACK: backspace(); removeCallbacks(backRepeat); postDelayed(backRepeat, 450); break;
            case K_PAGE: kbPage = nextPage(); kbShift = false; kbBuilt = -1; break;
            case K_OK: case K_CANCEL: {
                boolean ok = q.kind == K_OK;
                try { ThorBridge.imeAnswer(kbSeq, ok, ok ? kb.toString() : ""); } catch (UnsatisfiedLinkError ignored) {}
                kbAnswered = kbSeq; kbSeq = -1; java.util.Arrays.fill(kbDown, -1); break;
            }
        }
        invalidate();
    }
    private boolean keyboardTouch(MotionEvent e, int a, int idx) {
        int pid = e.getPointerId(idx); if (pid >= kbDown.length) return true;
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
            float x = e.getX(idx), y = e.getY(idx); int hit = -1;
            for (int i = 0; i < keys.size(); i++) { RectF r = keys.get(i).r; if (x >= r.left - 4 * k.dp && x <= r.right + 4 * k.dp && y >= r.top - 4 * k.dp && y <= r.bottom + 4 * k.dp) hit = i; }
            kbDown[pid] = hit;
            if (hit >= 0) { buzz(); press(keys.get(hit)); }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_POINTER_UP) kbDown[pid] = -1;
        else if (a == MotionEvent.ACTION_CANCEL) java.util.Arrays.fill(kbDown, -1);
        invalidate();
        return true;
    }
}
