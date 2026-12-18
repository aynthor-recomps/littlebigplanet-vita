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
    private static final int[] OPENS = {2, 3, 0};   /* (the page each opens: PAGE_LOOK, PAGE_TWEAKS, the settings) */
    private int btnDown = -1;   /* the one being pressed */
    private final float[] fx = new float[MAX], fy = new float[MAX];
    private final boolean[] fdown = new boolean[MAX];
    private final int[] fid = new int[MAX];
    private final float[] fa = new float[MAX];   /* how lit the pad is under each finger (0-1): up as it lands, down after it lifts */
    private long drawn;
    private boolean drawer, welcome, btnPressed;
    private int drawerPress = -1;
    private final RectF[] tags = new RectF[5];   /* the settings, a row each */
    private final RectF[] tabs = {new RectF(), new RectF(), new RectF(), new RectF(), new RectF()};   /* ... the settings' tabs: General, Picture, Community, Online, Help */
    private final RectF tabBar = new RectF();
    private float touchX;
    private final RectF[] helps = {new RectF(), new RectF(), new RectF(), new RectF(), new RectF()};   /* the Help page's cards */
    private int tab;
    private final RectF[] langs = new RectF[Lang.KEYS.length];   /* the languages page */
    private final RectF restart = new RectF();
    private int page, entry;   /* what the drawer shows: 0 the settings' tabs, PAGE_LANG the languages, PAGE_LOOK the touch pad's look,
                                * PAGE_TWEAKS the game's tweaks; and the one its button opened (Back from there closes it) */
    private static final int PAGE_LANG = 1, PAGE_LOOK = 2, PAGE_TWEAKS = 3, PAGE_COMMUNITY = 4, PAGE_ADJUST = 5, PAGE_COLOR = 6;
    /* the touch pad's look, further in: a picture being placed (PAGE_ADJUST: "pad" or "board", the screen as it will look,
     * moved with a finger and zoomed with two), the one asked of the system's picker, and the buttons' colour (PAGE_COLOR) */
    private static String pickedFor;
    /* the picture being placed: which ("pad" / "board"), its frame as it moves, and whether it's a new one still waiting in
     * thor_<which>.new.jpg (the tick keeps it, the cross drops it and puts the old one back). Static: the system's picker on
     * the top screen makes this screen again. */
    private static String adjusting; private static float[] adjF; private static boolean adjNew;
    /* The system's pickers (a picture, a level, the report) open on the top screen, the app leaves the front and this screen
     * is made again when it's back: the page it was on, opened again there, and what the picker came to told to the new one */
    private static int reopen = -1, reopenEntry, reopenTab;
    private void remember() { reopen = page; reopenEntry = entry; reopenTab = tab; }
    /* the levels on this Thor: the settings' Community tab (its own page, PAGE_COMMUNITY, isn't opened by a button any more) */
    private boolean community() { return page == PAGE_COMMUNITY || page == 0 && tab == 2; }
    private float[] boardFrame = {1, .5f, .5f, 0};
    private float cogHue, cogTone = .5f;
    private int slide;   /* the colour's rainbow (1) or its light (2) under the finger */
    private String reportSaid;   /* what the crash report came to */
    /* the Community page: the levels on this Thor (Community.java), a few at a time, and what the last import or export came to */
    private java.util.List<Community.Level> levels = new java.util.ArrayList<>();
    private int levelsAt; private String levelsSaid; private static boolean saving;
    private final java.util.function.Consumer<String> levelsBack = said -> {
        levelsSaid = said == null ? tr(Lang.DIDNT_WORK) : said.equals("!") ? tr(Lang.NOT_LEVEL) : String.format(tr(saving ? Lang.SAVED : Lang.IMPORTED), said.substring(1));
        loadLevels(); invalidate();
    };
    private void loadLevels() { levels = Community.list(getContext()); if (levelsAt >= levels.size()) levelsAt = 0; }
    /* the Online tab: internet play as the game started with it (a change asks for a restart, as a language does), and what
     * the game says of its links (online_status.txt, rewritten every 5 s while it plays online: runtime/net/online/status.c) */
    private int netStarted; private String idStarted = ""; private boolean showHow, onlineMore;   /* onlineMore: the Address and router page */
    private boolean netRead;
    private void netStart() {   /* what the game started with: read once the game's library is there (not when this view is made) */
        if (netRead) return;
        try { netStarted = ThorBridge.getInt("online_dht", 0); idStarted = idNow(); netRead = true; } catch (UnsatisfiedLinkError ignored) {}
    }
    private boolean needRestart() { netStart(); return lang != started || !idNow().equals(idStarted); }   /* (internet play, the port and a friend's address apply at once since 2.1) */
    private static String idNow() { String v; try { v = ThorBridge.getString("online_id", ""); } catch (UnsatisfiedLinkError e) { v = ""; } return v == null ? "" : v; }
    private String myName = "";   /* (online_status.txt's name=: the one the game plays under, ntv_ and all) */
    private String netWho = "", netPub = "";   /* (online_status.txt's who= and public=) */
    private int netUp, netDhtOn, netUpnp;
    private int[] onlineStatus() {   /* {linked, dht nodes}, or null when the game hasn't said lately */
        java.io.File f = new java.io.File(getContext().getFilesDir(), "online_status.txt"); int linked = 0, nodes = 0; long time = 0;
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f))) {
            for (String l; (l = r.readLine()) != null; ) { int eq = l.indexOf('='); if (eq < 0) continue; String key = l.substring(0, eq), v = l.substring(eq + 1).trim();
                try { if (key.equals("linked")) linked = Integer.parseInt(v); else if (key.equals("dht_nodes")) nodes = Integer.parseInt(v); else if (key.equals("time")) time = Long.parseLong(v); else if (key.equals("name")) myName = v; else if (key.equals("who")) netWho = v; else if (key.equals("public")) netPub = v;
                    else if (key.equals("up")) netUp = Integer.parseInt(v); else if (key.equals("dht_on")) netDhtOn = Integer.parseInt(v); else if (key.equals("upnp")) netUpnp = Integer.parseInt(v); } catch (NumberFormatException ignored) {} }
        } catch (java.io.IOException e) { return null; }
        return System.currentTimeMillis() / 1000 - time > 20 ? null : new int[] {linked, nodes};
    }
    private static String roomCode() { String v; try { v = ThorBridge.getString("lbp_room", ""); } catch (UnsatisfiedLinkError e) { v = ""; } return v == null ? "" : v; }
    private int levelRows() { return levels.size() > 4 ? 3 : 4; }   /* (more than four: three and a row for the next ones) */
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
        if (prefs.contains("cog_rgb")) Craft.COG = prefs.getInt("cog_rgb", 0);
        else { int ci = prefs.getInt("cog_color", 0); Craft.COG = ci == 10 ? 0xFF26262B : ci > 0 && ci < 10 ? Craft.COGS[ci] : 0; }   /* (1.6 kept a place in its list) */
        cogHue = prefs.getFloat("cog_h", hueOf(Craft.COG)); cogTone = prefs.getFloat("cog_t", .5f);
        Craft.PAD_PIC = picture("pad"); boardPic = picture("board");
        Craft.PAD_FRAME = frame("pad"); boardFrame = frame("board");
        if (adjusting != null) {   /* (being placed: the new picture if there is one, and the frame as it is now) */
            Bitmap nb = adjNew ? picture(adjusting + ".new") : null;
            if (adjNew && nb == null) { adjusting = null; adjNew = false; return; }
            if ("pad".equals(adjusting)) { if (nb != null) Craft.PAD_PIC = nb; Craft.PAD_FRAME = adjF; } else { if (nb != null) boardPic = nb; boardFrame = adjF; }
        }
    }
    private float[] frame(String which) { return new float[] {prefs.getFloat("pic_" + which + "_z", 1), prefs.getFloat("pic_" + which + "_x", .5f), prefs.getFloat("pic_" + which + "_y", .5f), prefs.getFloat("pic_" + which + "_r", 0)}; }
    private void keepFrame(String which, float[] f) { prefs.edit().putFloat("pic_" + which + "_z", f[0]).putFloat("pic_" + which + "_x", f[1]).putFloat("pic_" + which + "_y", f[2]).putFloat("pic_" + which + "_r", f[3]).apply(); }
    private void forgetFrame(String which) { prefs.edit().remove("pic_" + which + "_z").remove("pic_" + which + "_x").remove("pic_" + which + "_y").remove("pic_" + which + "_r").apply(); }
    private java.io.File pictureFile(String which) { return new java.io.File(getContext().getFilesDir(), "thor_" + which + ".jpg"); }
    private Bitmap picture(String which) {
        java.io.File f = pictureFile(which); if (!f.isFile()) return null;
        try { return android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath()); } catch (Throwable e) { return null; }
    }
    /* a picture just chosen (NativActivity left it in thor_<which>.new.jpg): straight to placing it, in the middle */
    private final Runnable pictureIn = new Runnable() { @Override public void run() {
        String w = pickedFor; pickedFor = null;
        if (w != null && pictureFile(w + ".new").isFile()) { if (!drawer) openDrawer(true, PAGE_LOOK); startAdjust(w, true); }
        else look();
        drawBoard();
    } };
    private void startAdjust(String which, boolean fresh) {
        adjusting = which; adjNew = fresh; adjF = fresh ? new float[] {1, .5f, .5f, 0} : frame(which);
        look(); page = PAGE_ADJUST; drawBoard();
    }
    private void endAdjust(boolean keep) {
        String w = adjusting; if (w == null) return;
        if (keep) {
            if (adjNew) { java.io.File f = pictureFile(w); f.delete(); pictureFile(w + ".new").renameTo(f); }
            keepFrame(w, adjF);
        } else pictureFile(w + ".new").delete();
        adjusting = null; adjNew = false; look(); drawBoard(); page = PAGE_LOOK;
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
        for (int i = 0; i < bx.length; i++) bx[i] = btnX - (bx.length - 1 - i) * (btnR * 2 + 16 * k.dp);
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
        float left = (w - btnX) + btnR + 18 * k.dp, right = btnX - btnR - 18 * k.dp, tw2 = Math.min(190 * k.dp, (right - left - gap) / 2), mid = (left + right) / 2;
        adjRemove.set(mid - gap / 2 - tw2, btnY - 22 * k.dp, mid - gap / 2, btnY + 22 * k.dp); adjPick.set(mid + gap / 2, btnY - 22 * k.dp, mid + gap / 2 + tw2, btnY + 22 * k.dp);
    }
    private final RectF adjPick = new RectF(), adjRemove = new RectF();

    /* the board, in the palette as it is now; the one before it fading out over 1.1 s */
    private void drawBoard() {
        int w = getWidth(), h = getHeight(); if (w <= 0 || h <= 0) return;
        Bitmap b = old != null && old.getWidth() == w && old.getHeight() == h ? old : Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        old = board; fadeAt = old != null ? SystemClock.uptimeMillis() : 0;
        paintBoard(new Canvas(b), w, h);
        board = b;
        invalidate();
    }
    private void paintBoard(Canvas c, int w, int h) {
        k.cardboard(c, w, h);
        if (boardPic != null) { RectF all = new RectF(0, 0, w, h); k.cover(c, boardPic, all, boardFrame); k.shade(c, all, 0, .45f); }
        k.felt(c, pad, 26 * k.dp);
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
        if (!drawer && kbSeq < 0) for (int b = 0; b < bx.length; b++) k.button(c, bx[b], btnY, btnR, btnDown == b, false, ICONS[b]);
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
        if (!prefs.getBoolean("pad_label", true)) return;   /* (the player turned it off: Touch pad look) */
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
        if (adjusting != null && page != PAGE_ADJUST) endAdjust(false);   /* (left another way: Select + Start) */
        if (page == PAGE_ADJUST) { drawAdjust(c); return; }
        c.drawColor(Craft.BG);
        k.text.setColor(Craft.LABEL); k.text.setTextSize(22 * k.dp); k.text.setTextAlign(android.graphics.Paint.Align.LEFT);
        if (page == PAGE_LOOK || page == PAGE_TWEAKS || page == PAGE_COMMUNITY || page == PAGE_COLOR) c.drawText(tr(page == PAGE_LOOK ? Lang.PAD_LOOK : page == PAGE_TWEAKS ? Lang.TAB_MORE : page == PAGE_COLOR ? Lang.COG : Lang.COMMUNITY), tags[0].left + 4 * k.dp, k.middle(tabBar.centerY()), k.text);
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
            row(c, 1, tr(Lang.PAD_PIC), tr(Lang.PAD_PIC_NOTE), tr(Craft.PAD_PIC != null ? Lang.ADJUST : Lang.CHOOSE_PIC), -1);
            row(c, 2, tr(Lang.BOARD_PIC), tr(Lang.BOARD_PIC_NOTE), tr(boardPic != null ? Lang.ADJUST : Lang.CHOOSE_PIC), -1);
            row(c, 3, tr(Lang.COG), tr(Lang.COG_NOTE), Craft.COG != 0 ? "      " : tr(Lang.THEME), -1);
            row(c, 4, tr(Lang.PAD_NAME), tr(Lang.PAD_NAME_NOTE), null, prefs.getBoolean("pad_label", true) ? 1 : 0);
            if (Craft.COG != 0) {   /* (the colour itself, in its pill) */
                k.text.setTextSize(15 * k.dp); float pw = Math.max(50 * k.dp, k.text.measureText("      ") + 24 * k.dp), cx = tags[3].right - 16 * k.dp - pw / 2, cy = tags[3].centerY() + (drawerPress == 3 && !Craft.FLAT ? (Craft.POP ? 4 : 2) * k.dp : 0);
                k.fill.setStyle(android.graphics.Paint.Style.FILL); k.fill.setColor(Craft.COG); c.drawCircle(cx, cy, 10 * k.dp, k.fill);
                k.line.setPathEffect(null); k.line.setColor(Craft.INK); k.line.setAlpha(110); k.line.setStrokeWidth(1.2f * k.dp); c.drawCircle(cx, cy, 10 * k.dp, k.line); k.line.setAlpha(255);
            }
        } else if (page == PAGE_COLOR) drawColors(c);
        else if (page == 0 && tab == 0) {   /* General: the Thor and this screen */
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
        } else if (community()) {   /* the levels on this Thor: import one, export each */
            row(c, 0, tr(Lang.IMPORT_LEVEL), levelsSaid != null ? levelsSaid : tr(Lang.IMPORT_NOTE), tr(Lang.CHOOSE_PIC), -1);
            if (levels.isEmpty()) {   /* nothing to export yet: the button there but greyed, and how a level gets here (the moon first, if it's shut) */
                k.dim = true; row(c, 1, tr(Lang.EXPORT_LEVEL), tr(Lang.EXPORT_NONE), tr(Lang.EXPORT), -1); k.dim = false;
                final int moon = ThorBridge.getInt("thor_moon", 0) != 0 ? 1 : ThorBridge.getInt("thor_moon_open", -1);
                String publish = tr(Lang.PUBLISH_IT), here = String.format(tr(Lang.SHOWS_HERE), tr(Lang.EXPORT));
                String[] steps = moon == 0 ? new String[] {String.format(tr(Lang.OPEN_MOON), tr(Lang.TAB_MORE) + " \u2192 " + tr(Lang.MOON)), tr(Lang.MAKE_LEVEL), publish, here}
                                           : new String[] {tr(Lang.MAKE_LEVEL), publish, here};
                k.steps(c, new RectF(tags[2].left, tags[2].top, tags[4].right, tags[4].bottom), tr(Lang.HOW_LEVEL), steps);
            }
            final int rows = levelRows();
            for (int i = 0; i < rows && levelsAt + i < levels.size(); i++) {
                Community.Level l = levels.get(levelsAt + i);
                String when = android.text.format.DateFormat.getDateFormat(getContext()).format(new java.util.Date(l.time < 100000000000L ? l.time * 1000 : l.time));
                row(c, 1 + i, l.name.isEmpty() ? "#" + l.id : l.name, (l.author.isEmpty() ? "" : String.format(tr(Lang.LEVEL_BY), l.author) + "  \u00b7  ") + when, tr(Lang.EXPORT), -1);
            }
            if (levels.size() > 4) row(c, 4, tr(Lang.MORE_LEVELS), (levelsAt / 3 + 1) + " / " + ((levels.size() + 2) / 3), "\u203a", -1);
        } else if (page == 0 && tab == 3) {   /* Online: internet play and who is linked, a room code, the name, names over the Sackboys; then
                                                 * a page for when players don't find each other: the address, a friend's, the router's port, how */
            final int dht = ThorBridge.getInt("online_dht", 0); final String code = roomCode(); final int[] st = onlineStatus();
            final boolean fresh = st != null, linked = fresh && st[0] > 0;
            final String who = linked ? (netWho.isEmpty() ? String.format(tr(Lang.LINKED), st[0]) : String.format(tr(Lang.LINKED_TO), netWho)) : tr(Lang.LINKED_NONE);
            final String now = who + "  \u00b7  " + tr(dht == 0 ? Lang.NET_OFF : fresh && netDhtOn != 0 && !netPub.isEmpty() ? Lang.NET_READY : Lang.NET_LOOKING);
            final boolean stuck = dht != 0 && fresh && !linked && netUp > 120;
            if (showHow) k.steps(c, new RectF(tags[1].left, tags[1].top, tags[4].right, tags[4].bottom), tr(Lang.HOW_PLAY), new String[] {tr(Lang.HOW_PLAY_1), tr(Lang.HOW_PLAY_2), tr(Lang.HOW_PLAY_3)});
            if (onlineMore) {
                row(c, 0, tr(Lang.ADDR), dht != 0 && !netPub.isEmpty() ? tr(Lang.ADDR_NOTE) : tr(Lang.ADDR_NONE), dht != 0 && !netPub.isEmpty() ? netPub : "\u2026", -1);
                if (!showHow) {
                    final String fr = friends();
                    row(c, 1, tr(Lang.FRIEND), tr(ownAddress(fr) ? Lang.FRIEND_OWN : Lang.FRIEND_NOTE), fr.isEmpty() ? "\u2014" : fr, -1);
                    final int up = ThorBridge.getInt("online_upnp", 1);
                    row(c, 2, tr(Lang.UPNP), dht != 0 && up != 0 && netUpnp == 2 ? tr(Lang.UPNP_OPEN) : dht != 0 && up != 0 && netUpnp == 3 ? tr(Lang.UPNP_NO) : dht != 0 && up != 0 && netUpnp == 1 ? tr(Lang.UPNP_ASKING) : tr(Lang.UPNP_NOTE), null, up);
                    row(c, 3, tr(Lang.HOW_ROW), tr(Lang.HOW_ROW_NOTE), "?", -1);
                    row(c, 4, tr(Lang.BACK), "", "\u2039", -1);
                }
            } else {
                row(c, 0, tr(Lang.INTERNET), now, null, dht);
                if (!showHow) {
                    row(c, 1, tr(Lang.ROOM), tr(Lang.ROOM_NOTE), code.isEmpty() ? tr(Lang.EVERYONE) : code, -1);
                    final String id = idNow();
                    row(c, 2, tr(Lang.MY_NAME), tr(Lang.MY_NAME_NOTE), !id.equals(idStarted) ? "ntv_" + id : myName.isEmpty() ? "\u2026" : myName, -1);
                    row(c, 3, tr(Lang.NAME_TAGS), tr(Lang.NAME_TAGS_NOTE), null, ThorBridge.getInt("thor_names", 1));
                    row(c, 4, tr(Lang.MORE_NET), stuck ? tr(Lang.STUCK) : tr(Lang.MORE_NET_NOTE), "\u203a", -1);
                }
            }
            postInvalidateDelayed(2000);   /* (the links, as the game rewrites them) */
        } else if (page == PAGE_TWEAKS) {   /* Tweaks: what changes the game itself (packs/PCSF00021/hooks.c) */
            row(c, 0, tr(Lang.SKIP_INTRO), tr(Lang.SKIP_INTRO_NOTE), null, ThorBridge.getInt("thor_skip_intro", 0));
            row(c, 1, tr(Lang.SKIP), tr(Lang.SKIP_NOTE), null, ThorBridge.getInt("thor_skip", 0));
            row(c, 2, tr(Lang.UNLOCK), tr(Lang.UNLOCK_NOTE), null, ThorBridge.getInt("thor_unlock_all", 0));
            row(c, 3, tr(Lang.MOON), tr(Lang.MOON_NOTE), tr(ThorBridge.getInt("thor_moon", 0) != 0 ? Lang.UNLOCKED : Lang.UNLOCK_IT), -1);
            row(c, 4, tr(Lang.CRASH_REPORT), reportSaid != null ? reportSaid : tr(Lang.CRASH_NOTE), tr(Lang.SAVE), -1);
        } else if (page == 0) {   /* Help (L2 and R2 are always on: nothing to switch here, only what they do) */
            k.helpCard(c, helps[0], 0, "L2", null, tr(Lang.H_L2), tr(Lang.H_L2_A), tr(Lang.H_L2_B));
            k.helpCard(c, helps[1], 0, "R2", null, tr(Lang.H_TILT), tr(Lang.H_TILT_A), tr(Lang.H_TILT_B));
            k.helpCard(c, helps[2], 3, "L2", "R2", tr(Lang.H_SHAKE), tr(Lang.H_SHAKE_A), tr(Lang.H_SHAKE_B));
            k.helpCard(c, helps[3], 1, null, null, tr(Lang.H_FELT), tr(Lang.H_FELT_A), tr(Lang.H_FELT_B));
            k.helpCard(c, helps[4], 2, "SELECT", "START", tr(Lang.SETTINGS), tr(Lang.H_MENU_A), tr(Lang.H_MENU_B));
        }
        if (needRestart()) k.tag(c, restart.centerX(), restart.centerY(), restart.width(), restart.height(), drawerPress == RESTART ? 0 : -2, drawerPress == RESTART ? Craft.RED_DARK : Craft.RED, 0xFFFFFFFF, tr(Lang.RESTART), null);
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
    private static final int[] TAB_NAMES = {Lang.TAB_GENERAL, Lang.TAB_PICTURE, Lang.COMMUNITY, Lang.TAB_ONLINE, Lang.TAB_HELP};
    private static final int[] ROWS = {5, 4, 0, 5, 0};   /* (how many rows each tab has that are buttons) */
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
        if (kbSwallow) { if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) kbSwallow = false; return true; }   /* (the rest of the touch that closed our keyboard: not the drawer's) */
        if (kbSeq >= 0) return keyboardTouch(e, a, idx);
        if (drawer) return drawerTouch(e, a);
        switch (a) {
            case MotionEvent.ACTION_DOWN: case MotionEvent.ACTION_POINTER_DOWN: {
                float x = e.getX(idx), y = e.getY(idx);
                for (int b = 0; b < bx.length; b++) if (Math.hypot(x - bx[b], y - btnY) < btnR * 1.25f) { btnDown = b; invalidate(); return true; }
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
                    if (a == MotionEvent.ACTION_UP && Math.hypot(e.getX(idx) - bx[b], e.getY(idx) - btnY) < btnR * 1.5f) openDrawer(true, OPENS[b]);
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
        if (page == PAGE_ADJUST) return adjustTouch(e, a);
        if (page == PAGE_COLOR && colorTouch(e, a, x, y)) { invalidate(); return true; }
        RectF[] rows = page == PAGE_LANG ? langs : tags;
        int hit = -1; for (int i = 0; i < (page == PAGE_LANG ? rows.length : page == PAGE_LOOK ? 5 : page == PAGE_TWEAKS ? 5 : page == PAGE_COLOR ? 0 : community() ? 1 + Math.min(levelRows(), Math.max(0, levels.size() - levelsAt)) + (levels.size() > 4 ? 1 : 0) : ROWS[tab]); i++) if (rows[i].contains(x, y)) hit = i;   /* (the Help cards aren't buttons) */
        if (needRestart() && restart.contains(x, y)) hit = RESTART;
        if (page == 0) for (int i = 0; i < tabs.length; i++) if (tabs[i].contains(x, y)) hit = TAB + i;
        if (a == MotionEvent.ACTION_DOWN) drawerPress = hit;
        else if (a == MotionEvent.ACTION_UP) {
            if (hit == RESTART && drawerPress == RESTART) restart();
            else if (hit >= TAB && hit == drawerPress) { tab = hit - TAB; onlineMore = false; showHow = false; if (community()) { levelsSaid = null; loadLevels(); } }
            else if (hit >= 0 && hit == drawerPress && page == PAGE_LANG) { lang = hit; ThorBridge.setString("game_language", Lang.KEYS[hit]); }
            else if (hit >= 0 && hit == drawerPress && page == PAGE_LOOK) chooseLook(hit);
            else if (hit >= 0 && hit == drawerPress && page == PAGE_TWEAKS) chooseTweak(hit);
            else if (hit >= 0 && hit == drawerPress && community()) chooseLevel(hit);
            else if (hit >= 0 && hit == drawerPress) choose(hit);
            else if (hit < 0 && y > btnY - btnR * 1.3f && x > btnX - 230 * k.dp) { if (page == PAGE_COLOR) page = PAGE_LOOK; else if (page != entry) page = entry; else openDrawer(false, 0); }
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
            case 30: case 31: case 32: case 33: case 34: online(i); break;
        }
    }
    private void online(int i) {   /* the Online tab's rows (the steps over rows 1-4: a touch anywhere hides them) */
        if (showHow && i > 0) { showHow = false; return; }
        if (!onlineMore) switch (i) {
            case 0: showHow = false; flip("online_dht", 0); break;   /* (at once: the game's discovery reads it every second) */
            case 1: roomKeyboard(K_ROOM); break;
            case 2: roomKeyboard(K_NAME); break;
            case 3: flip("thor_names", 1); break;
            case 4: onlineMore = true; break;
        } else switch (i) {
            case 0: break;
            case 1: roomKeyboard(K_FRIEND); break;
            case 2: flip("online_upnp", 1); break;
            case 3: showHow = true; break;
            case 4: onlineMore = false; break;
        }
    }
    private static String friends() { String v; try { v = ThorBridge.getString("online_peers", ""); } catch (UnsatisfiedLinkError e) { v = ""; } return v == null ? "" : v; }
    /* a friend's address that is this player's own (typed by the first PC tester, 2026-12-18: nobody can answer there) */
    private boolean ownAddress(String fr) {
        final String mine = netPub.split(":")[0]; if (mine.isEmpty()) return false;
        for (String p : fr.split("[, ]+")) if (p.split(":")[0].equals(mine)) return true;
        return false;
    }
    /* the Community page: the first row imports, a level's row exports it, the last (with more than four) turns the page */
    private void chooseLevel(int i) {
        if (i == 0) { levelsSaid = null; saving = false; if (ThorBottom.importLevel != null) { remember(); ThorBottom.levelsChanged = levelsBack; ThorBottom.importLevel.run(); } return; }
        if (levels.size() > 4 && i == 4) { levelsAt += 3; if (levelsAt >= levels.size()) levelsAt = 0; return; }
        final int at = levelsAt + i - 1; if (at >= levels.size()) return;
        Community.Level l = levels.get(at); levelsSaid = null;
        if (ThorBottom.exportLevel != null) { saving = true; remember(); ThorBottom.levelsChanged = levelsBack; ThorBottom.exportLevel.accept(l.id, l.name.isEmpty() ? "level " + l.id : l.name); }
    }
    /* the game's tweaks; the Moon asks first (it stays in the save) and, once unlocked, stays so */
    private void chooseTweak(int i) {
        switch (i) {
            case 0: flip("thor_skip_intro", 0); break;
            case 1: flip("thor_skip", 0); break;
            case 2: flip("thor_unlock_all", 0); break;
            case 3: if (ThorBridge.getInt("thor_moon", 0) == 0) asking = true; break;
            case 4:   /* the logs, and what Android says ended the game the last times, into a file the player picks (NativActivity) */
                reportSaid = null;
                if (ThorBottom.saveReport != null) { remember(); ThorBottom.reportDone = reportBack; ThorBottom.saveReport.run(); }
                break;
        }
    }
    /* the touch pad's look: shapes on/off, a picture chosen (the system's picker on the top screen) or taken away, the
     * button's colour round the list, the pad's name on/off */
    private void chooseLook(int i) {
        switch (i) {
            case 0: prefs.edit().putBoolean("pad_symbols", !Craft.SYMBOLS).apply(); break;
            case 1: case 2: {   /* a picture: placed again (or changed, or taken away) on its own page; none yet: the picker */
                String which = i == 1 ? "pad" : "board";
                if ((i == 1 ? Craft.PAD_PIC : boardPic) != null) { startAdjust(which, false); return; }
                pick(which);
                return;
            }
            case 3: page = PAGE_COLOR; return;
            case 4: prefs.edit().putBoolean("pad_label", !prefs.getBoolean("pad_label", true)).apply(); break;
        }
        look(); drawBoard();
    }
    private void pick(String which) { pickedFor = which; remember(); if (ThorBottom.pickPicture != null) ThorBottom.pickPicture.accept(which); }
    private final java.util.function.Consumer<Boolean> reportBack = ok -> { reportSaid = tr(ok ? Lang.REPORT_SAVED : Lang.DIDNT_WORK); invalidate(); };

    /* ---- placing a picture, as a gallery app does: the bottom screen as it will be, the picture's area in a white frame (the
     * pad's alone, the rest dimmed), one finger moves it, two zoom and turn it (a turn near square snaps to it). The cross
     * puts it back as it was, the tick keeps it; between them, choose another or take it away. */
    private float lastX, lastY, pinchD, pinchZ, pinchA, pinchR;
    private static final int ADJ_DONE = 400, ADJ_PICK = 401, ADJ_REMOVE = 402, ADJ_CANCEL = 403;
    private Bitmap adjBitmap() { return "pad".equals(adjusting) ? Craft.PAD_PIC : boardPic; }
    private RectF adjRect() { return "pad".equals(adjusting) ? pad : new RectF(0, 0, getWidth(), getHeight()); }
    private float adjX(boolean ok) { return ok ? btnX : getWidth() - btnX; }
    private void drawAdjust(Canvas c) {
        if (adjusting == null || adjBitmap() == null || adjF == null) { adjusting = null; page = PAGE_LOOK; drawDrawer(c); return; }
        paintBoard(c, getWidth(), getHeight());
        boolean isPad = "pad".equals(adjusting); float in = 3 * k.dp;
        if (isPad) {
            c.save(); android.graphics.Path p = new android.graphics.Path(); p.addRoundRect(pad, 26 * k.dp, 26 * k.dp, android.graphics.Path.Direction.CW);
            c.clipOutPath(p); c.drawColor(0xB0000000); c.restore();
        } else { k.fill.setStyle(android.graphics.Paint.Style.FILL); k.fill.setColor(0x66000000); c.drawRoundRect(pad, 26 * k.dp, 26 * k.dp, k.fill); }
        RectF fr = isPad ? new RectF(pad.left - in, pad.top - in, pad.right + in, pad.bottom + in) : new RectF(in, in, getWidth() - in, getHeight() - in);
        k.line.setPathEffect(null); k.line.setColor(0xFFFFFFFF); k.line.setAlpha(235); k.line.setStrokeWidth(2.5f * k.dp);
        c.drawRoundRect(fr, (isPad ? 26 : 8) * k.dp + in, (isPad ? 26 : 8) * k.dp + in, k.line); k.line.setAlpha(255);
        String hint = tr(Lang.PLACE_HINT);
        k.text.setTextAlign(android.graphics.Paint.Align.CENTER); k.fit(hint, 16 * k.dp, getWidth() - 120 * k.dp);
        float hw = k.text.measureText(hint) + 40 * k.dp, hy = 22 * k.dp + 24 * k.dp;
        k.fill.setStyle(android.graphics.Paint.Style.FILL); k.fill.setColor(0xC0000000);
        c.drawRoundRect(getWidth() / 2f - hw / 2, hy - 20 * k.dp, getWidth() / 2f + hw / 2, hy + 20 * k.dp, 20 * k.dp, 20 * k.dp, k.fill);
        k.text.setColor(0xFFFFFFFF); c.drawText(hint, getWidth() / 2f, k.middle(hy), k.text);
        /* the cross and the tick, round, as a gallery's; the two words between them */
        float r = btnR * .92f;
        roundIcon(c, adjX(false), btnY, r, drawerPress == ADJ_CANCEL, false);
        roundIcon(c, adjX(true), btnY, r, drawerPress == ADJ_DONE, true);
        smallTag(c, adjPick, tr(Lang.CHOOSE_PIC), drawerPress == ADJ_PICK);
        smallTag(c, adjRemove, tr(Lang.REMOVE), drawerPress == ADJ_REMOVE);
    }
    private void roundIcon(Canvas c, float cx, float cy, float r, boolean pressed, boolean ok) {
        k.fill.setStyle(android.graphics.Paint.Style.FILL);
        k.fill.setColor(0x55000000); c.drawCircle(cx, cy + 3 * k.dp, r, k.fill);
        k.fill.setColor(ok ? (pressed ? 0xFFDADADF : 0xFFFFFFFF) : (pressed ? 0xF0303036 : 0xE01C1C20)); c.drawCircle(cx, cy, r, k.fill);
        if (!ok) { k.line.setPathEffect(null); k.line.setColor(0x66FFFFFF); k.line.setStrokeWidth(1.2f * k.dp); c.drawCircle(cx, cy, r, k.line); }
        k.line.setPathEffect(null); k.line.setColor(ok ? 0xFF111114 : 0xFFFFFFFF); k.line.setAlpha(255); k.line.setStrokeWidth(3.6f * k.dp);
        k.line.setStrokeCap(android.graphics.Paint.Cap.ROUND); k.line.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        float a = r * .36f;
        if (ok) { android.graphics.Path p = new android.graphics.Path(); p.moveTo(cx - a, cy + a * .05f); p.lineTo(cx - a * .25f, cy + a * .75f); p.lineTo(cx + a * 1.05f, cy - a * .7f); c.drawPath(p, k.line); }
        else { c.drawLine(cx - a, cy - a, cx + a, cy + a, k.line); c.drawLine(cx - a, cy + a, cx + a, cy - a, k.line); }
        k.line.setStrokeCap(android.graphics.Paint.Cap.BUTT);
    }
    private void smallTag(Canvas c, RectF r, String s, boolean pressed) {
        k.fill.setStyle(android.graphics.Paint.Style.FILL); k.fill.setColor(pressed ? 0xF0303036 : 0xC8000000); c.drawRoundRect(r, r.height() / 2, r.height() / 2, k.fill);
        k.line.setPathEffect(null); k.line.setColor(0x55FFFFFF); k.line.setStrokeWidth(1 * k.dp); c.drawRoundRect(r, r.height() / 2, r.height() / 2, k.line);
        k.text.setTextAlign(android.graphics.Paint.Align.CENTER); k.text.setColor(0xFFFFFFFF); k.fit(s, 15 * k.dp, r.width() - 20 * k.dp); c.drawText(s, r.centerX(), k.middle(r.centerY()), k.text);
    }
    private int adjHit(float x, float y) {
        float r = btnR * 1.15f;
        if (Math.hypot(x - adjX(true), y - btnY) < r) return ADJ_DONE;
        if (Math.hypot(x - adjX(false), y - btnY) < r) return ADJ_CANCEL;
        return adjPick.contains(x, y) ? ADJ_PICK : adjRemove.contains(x, y) ? ADJ_REMOVE : -1;
    }
    private boolean adjustTouch(MotionEvent e, int a) {
        Bitmap b = adjBitmap(); float[] f = adjF; if (b == null || f == null) { adjusting = null; page = PAGE_LOOK; invalidate(); return true; }
        int n = e.getPointerCount();
        float mx = 0, my = 0; int used = 0;   /* (the fingers' middle, leaving out one being lifted) */
        for (int i = 0; i < n && used < 2; i++) { if (a == MotionEvent.ACTION_POINTER_UP && i == e.getActionIndex()) continue; mx += e.getX(i); my += e.getY(i); used++; }
        if (used > 0) { mx /= used; my /= used; }
        switch (a) {
            case MotionEvent.ACTION_DOWN:
                drawerPress = adjHit(e.getX(), e.getY()); lastX = mx; lastY = my; pinchD = 0; break;
            case MotionEvent.ACTION_POINTER_DOWN: case MotionEvent.ACTION_POINTER_UP:
                lastX = mx; lastY = my; pinchD = used >= 2 ? spread(e, a) : 0; pinchZ = f[0]; pinchA = angle(e, a); pinchR = f[3]; break;
            case MotionEvent.ACTION_MOVE: {
                if (drawerPress >= 0) break;
                if (pinchD > 0 && used >= 2) {
                    f[0] = Math.max(1, Math.min(5, pinchZ * spread(e, a) / pinchD));
                    float d = angle(e, a) - pinchA; while (d > 180) d -= 360; while (d < -180) d += 360;
                    float t = pinchR + d; while (t > 180) t -= 360; while (t <= -180) t += 360;
                    float sq = Math.round(t / 90f) * 90f; if (Math.abs(t - sq) < 5) t = sq == -180 ? 180 : sq;
                    f[3] = t;
                }
                RectF r = adjRect(), at = Craft.placed(b, r, f); float[] bx = Craft.box(r, f[3]);
                double tr = Math.toRadians(f[3]); float dx = mx - lastX, dy = my - lastY;
                float ix = (float) (dx * Math.cos(tr) + dy * Math.sin(tr)), iy = (float) (-dx * Math.sin(tr) + dy * Math.cos(tr));   /* (the move, as the turned picture sees it) */
                float ow = at.width() - bx[0], oh = at.height() - bx[1];
                if (ow > 1) f[1] = clamp(f[1] - ix / ow, 0, 1);
                if (oh > 1) f[2] = clamp(f[2] - iy / oh, 0, 1);
                lastX = mx; lastY = my; break;
            }
            case MotionEvent.ACTION_UP: {
                int hit = adjHit(e.getX(), e.getY());
                if (hit >= 0 && hit == drawerPress) {
                    if (hit == ADJ_DONE) endAdjust(true);
                    else if (hit == ADJ_CANCEL) endAdjust(false);
                    else if (hit == ADJ_PICK) pick(adjusting);
                    else { String w = adjusting; pictureFile(w).delete(); pictureFile(w + ".new").delete(); forgetFrame(w); adjusting = null; adjNew = false; look(); drawBoard(); page = PAGE_LOOK; }
                }
                drawerPress = -1; break;
            }
            case MotionEvent.ACTION_CANCEL: drawerPress = -1; break;
        }
        invalidate();
        return true;
    }
    private static float spread(MotionEvent e, int a) {   /* how far apart the first two fingers still down are */
        float[] p = two(e, a); return p == null ? 0 : (float) Math.max(1, Math.hypot(p[0] - p[2], p[1] - p[3]));
    }
    private static float angle(MotionEvent e, int a) {   /* the line between them, in degrees */
        float[] p = two(e, a); return p == null ? 0 : (float) Math.toDegrees(Math.atan2(p[3] - p[1], p[2] - p[0]));
    }
    private static float[] two(MotionEvent e, int a) {
        float[] p = new float[4]; int used = 0;
        for (int i = 0; i < e.getPointerCount() && used < 2; i++) { if (a == MotionEvent.ACTION_POINTER_UP && i == e.getActionIndex()) continue; p[used * 2] = e.getX(i); p[used * 2 + 1] = e.getY(i); used++; }
        return used < 2 ? null : p;
    }

    /* ---- the buttons' colour: how the bottom row looks with it, the theme's own or one of eleven, and any other from the
     * rainbow and how light or deep it is */
    private static int hueColor(float h, float t) {
        int pure = android.graphics.Color.HSVToColor(new float[] {h, .78f, .93f});
        return t < .5f ? Craft.mix(pure, 0xFFFFFFFF, (.5f - t) / .5f * .8f) : Craft.mix(pure, 0xFF000000, (t - .5f) / .5f * .78f);
    }
    private static float hueOf(int col) { float[] hsv = new float[3]; android.graphics.Color.colorToHSV(col, hsv); return hsv[0]; }
    private void setCog(int col, float h, float t) {
        Craft.COG = col; cogHue = h; cogTone = t;
        prefs.edit().putInt("cog_rgb", col).putFloat("cog_h", h).putFloat("cog_t", t).apply();
    }
    /* where swatch i of row r (0, 1) is: the first row starts with the theme's own, twice as wide */
    private static final int SW_ROW = 6;
    private float swatchR(RectF r) { return Math.min(r.height() * .32f, 21 * k.dp); }
    private float swatchX(RectF r, int i) { float u = (r.width() - 24 * k.dp) / SW_ROW; return r.left + 12 * k.dp + u * (i + .5f); }
    private RectF bar(RectF r, boolean caption) { float y = caption ? r.bottom - 26 * k.dp : r.centerY(); return new RectF(r.left + 24 * k.dp, y - 8 * k.dp, r.right - 24 * k.dp, y + 8 * k.dp); }
    private void drawColors(Canvas c) {
        RectF pv = tags[0];   /* the bottom row as it will look, on the board */
        k.fill.setStyle(android.graphics.Paint.Style.FILL); k.fill.setColor(Craft.CARDBOARD); c.drawRoundRect(pv, 14 * k.dp, 14 * k.dp, k.fill);
        k.line.setPathEffect(null); k.line.setColor(Craft.PAPER_EDGE); k.line.setAlpha(255); k.line.setStrokeWidth(1 * k.dp); c.drawRoundRect(pv, 14 * k.dp, 14 * k.dp, k.line);
        float br = Math.min(pv.height() * .40f, btnR), sp = br * 2 + 22 * k.dp;
        for (int i = 0; i < ICONS.length; i++) k.button(c, pv.centerX() + (i - (ICONS.length - 1) / 2f) * sp, pv.centerY() - 2 * k.dp, br, false, false, ICONS[i]);
        for (int row = 0; row < 2; row++) {
            RectF r = tags[1 + row];
            k.panel(c, r);
            for (int i = 0; i < SW_ROW; i++) {
                int idx = row * SW_ROW + i; if (idx >= Craft.COGS.length) break;
                float sx = swatchX(r, i), sy = r.centerY(), sr = swatchR(r); int col = Craft.COGS[idx];
                k.fill.setStyle(android.graphics.Paint.Style.FILL);
                if (col == 0) {   /* the theme's own: its word in a pill */
                    k.fill.setColor(Craft.FLAT ? Craft.OFF : Craft.RED); c.drawRoundRect(sx - sr * 1.5f, sy - sr, sx + sr * 1.5f, sy + sr, sr, sr, k.fill);
                    k.text.setTextAlign(android.graphics.Paint.Align.CENTER); k.text.setColor(Craft.FLAT ? Craft.INK : 0xFFFFFFFF); k.fit(tr(Lang.COLOR_THEME), 14 * k.dp, sr * 2.6f);
                    c.drawText(tr(Lang.COLOR_THEME), sx, k.middle(sy), k.text);
                } else {
                    k.fill.setColor(col); c.drawCircle(sx, sy, sr, k.fill);
                    k.line.setColor(Craft.INK); k.line.setAlpha(60); k.line.setStrokeWidth(1 * k.dp); c.drawCircle(sx, sy, sr - .5f * k.dp, k.line); k.line.setAlpha(255);
                }
                if (col == Craft.COG) {
                    k.line.setColor(Craft.INK); k.line.setStrokeWidth(2.2f * k.dp);
                    if (col == 0) c.drawRoundRect(sx - sr * 1.5f - 5 * k.dp, sy - sr - 5 * k.dp, sx + sr * 1.5f + 5 * k.dp, sy + sr + 5 * k.dp, sr + 5 * k.dp, sr + 5 * k.dp, k.line);
                    else c.drawCircle(sx, sy, sr + 5 * k.dp, k.line);
                }
            }
        }
        RectF r3 = tags[3], r4 = tags[4];
        k.panel(c, r3); k.panel(c, r4);
        k.text.setTextSize(22 * k.dp); float title = k.text.measureText(tr(Lang.COG));
        k.text.setTextAlign(android.graphics.Paint.Align.RIGHT); k.text.setColor(Craft.LABEL); k.fit(tr(Lang.COLOR_ANY), 13.5f * k.dp, tags[0].width() - title - 30 * k.dp);
        c.drawText(tr(Lang.COLOR_ANY), tags[0].right - 4 * k.dp, k.middle(tabBar.centerY()), k.text); k.text.setTextAlign(android.graphics.Paint.Align.CENTER);
        RectF hb = bar(r3, false), tb = bar(r4, false);
        int[] hues = new int[13]; for (int i = 0; i < 13; i++) hues[i] = hueColor(i * 30, .5f);
        k.fill.setShader(new android.graphics.LinearGradient(hb.left, 0, hb.right, 0, hues, null, android.graphics.Shader.TileMode.CLAMP)); c.drawRoundRect(hb, 8 * k.dp, 8 * k.dp, k.fill);
        k.fill.setShader(new android.graphics.LinearGradient(tb.left, 0, tb.right, 0, new int[] {hueColor(cogHue, 0), hueColor(cogHue, .5f), hueColor(cogHue, 1)}, null, android.graphics.Shader.TileMode.CLAMP)); c.drawRoundRect(tb, 8 * k.dp, 8 * k.dp, k.fill);
        k.fill.setShader(null);
        boolean mine = Craft.COG != 0 && Craft.COG == hueColor(cogHue, cogTone);   /* (a swatch chosen: the knobs only say where the rainbow is) */
        knob(c, hb.left + hb.width() * cogHue / 360f, hb.centerY(), hueColor(cogHue, .5f), mine);
        knob(c, tb.left + tb.width() * cogTone, tb.centerY(), hueColor(cogHue, cogTone), mine);
    }
    private void knob(Canvas c, float x, float y, int col, boolean on) {
        k.fill.setStyle(android.graphics.Paint.Style.FILL);
        if (!on) { k.line.setPathEffect(null); k.line.setColor(0xFFFFFFFF); k.line.setAlpha(200); k.line.setStrokeWidth(3 * k.dp); c.drawCircle(x, y, 13 * k.dp, k.line); k.line.setAlpha(255); return; }
        k.fill.setColor(0x55000000); c.drawCircle(x, y + 2 * k.dp, 15 * k.dp, k.fill);
        k.fill.setColor(0xFFFFFFFF); c.drawCircle(x, y, 15 * k.dp, k.fill);
        k.fill.setColor(col); c.drawCircle(x, y, 11 * k.dp, k.fill);
    }
    /* a swatch on release; the two bars follow the finger as it slides */
    private boolean colorTouch(MotionEvent e, int a, float x, float y) {
        if (a == MotionEvent.ACTION_DOWN) slide = tags[3].contains(x, y) ? 1 : tags[4].contains(x, y) ? 2 : 0;
        if (slide != 0) {
            RectF b = bar(slide == 1 ? tags[3] : tags[4], false); float t = clamp((x - b.left) / b.width(), 0, 1);
            if (slide == 1) setCog(hueColor(t * 360, cogTone), t * 360, cogTone); else setCog(hueColor(cogHue, t), cogHue, t);
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) slide = 0;
            return true;
        }
        int row = tags[1].contains(x, y) ? 0 : tags[2].contains(x, y) ? 1 : -1;
        if (row < 0) return false;
        if (a == MotionEvent.ACTION_DOWN) drawerPress = 1 + row;
        else if (a == MotionEvent.ACTION_UP) {
            if (drawerPress == 1 + row) {
                float u = (tags[1].width() - 24 * k.dp) / SW_ROW; int i = Math.max(0, Math.min(SW_ROW - 1, (int) ((x - tags[1].left - 12 * k.dp) / u))), idx = row * SW_ROW + i;
                if (idx < Craft.COGS.length) { int col = Craft.COGS[idx]; setCog(col, col == 0 ? cogHue : hueOf(col), .5f); }
            }
            drawerPress = -1;
        }
        return true;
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
        if (!open && adjusting != null) endAdjust(false);
        drawer = open; page = entry = open ? to : 0; asking = false;
        if (open && to == PAGE_COMMUNITY) { levelsSaid = null; loadLevels(); }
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
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow(); ThorBottom.pictureChanged = pictureIn; post(menuPoll); if (theme == Craft.THEME_ADAPTIVE) post(lookUp);
        if (ThorBottom.levelsChanged != null) ThorBottom.levelsChanged = levelsBack;
        if (ThorBottom.reportDone != null) ThorBottom.reportDone = reportBack;
        if (reopen >= 0) { int p = reopen; reopen = -1; openDrawer(true, reopenEntry); page = p; tab = reopenTab; if (community() || reopenEntry == PAGE_COMMUNITY) loadLevels(); }
    }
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
    private boolean numeric() { return kbType == 2 || kbType == 3 || kbType == 4; }   /* (4: an address, ours: digits . : ,) */
    private int nextPage() { return kbType == 1 ? (kbPage == 0 ? 2 : 0) : (kbPage + 1) % 4; }

    /* the room code (Online tab) typed on the same keyboard: ours, not the game's (no sceImeDialog behind it) */
    private static final int KB_LOCAL = Integer.MAX_VALUE;
    private boolean kbSwallow;
    private static final int K_ROOM = 0, K_NAME = 1, K_FRIEND = 2; private int kbFor;
    private void roomKeyboard(int what) {
        kbFor = what; kbSeq = KB_LOCAL; kbType = what == K_FRIEND ? 4 : 1; kbMax = what == K_NAME ? 10 : what == K_FRIEND ? 64 : 16; kbPass = false;
        kbTitle = tr(what == K_NAME ? Lang.NAME_TYPE : what == K_FRIEND ? Lang.FRIEND_TYPE : Lang.ROOM_TYPE);
        kb.setLength(0); kb.append(what == K_NAME ? idNow() : what == K_FRIEND ? friends() : roomCode()); kbPage = 0; kbShift = false; kbBuilt = -1; java.util.Arrays.fill(kbDown, -1); invalidate();
    }
    private void imePoll() {
        String s; try { s = ThorBridge.ime(); } catch (UnsatisfiedLinkError e) { return; }
        if (s == null) { if (kbSeq >= 0 && kbSeq != KB_LOCAL) { kbSeq = -1; invalidate(); } return; }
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
            String[] n = {"123", "456", "789", kbType == 4 ? ".0:" : kbType == 3 ? "-0," : "-0."};
            for (int r = 0; r < 4; r++) for (char ch : n[r].toCharArray()) rows.get(r).add(new Key(K_CHAR, String.valueOf(ch), 1));
            if (kbType == 3) rows.get(3).add(new Key(K_CHAR, ".", 1)); else if (kbType == 4) rows.get(3).add(new Key(K_CHAR, ",", 1));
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
    private void changed() { if (kbSeq != KB_LOCAL) try { ThorBridge.imeText(kbSeq, kb.toString()); } catch (UnsatisfiedLinkError ignored) {} invalidate(); }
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
                if (kbSeq == KB_LOCAL) {   /* the room code: letters and digits, upper case (server.c reads it the same way) */
                    if (ok && kbFor == K_FRIEND) {   /* a friend's address: host[:port][,...] (discovery.c live_tick reads it at once) */
                        StringBuilder v = new StringBuilder(); for (char ch : kb.toString().toCharArray()) if ((ch >= '0' && ch <= '9') || ch == '.' || ch == ':' || ch == ',') v.append(ch);
                        ThorBridge.setString("online_peers", v.toString());
                    } else if (ok && kbFor == K_NAME) {   /* the name: letters, digits, - and _ (np.c keeps the same), from the game's next start */
                        StringBuilder v = new StringBuilder(); for (char ch : kb.toString().toCharArray()) if ((Character.isLetterOrDigit(ch) || ch == '-' || ch == '_') && ch < 0x80 && v.length() < 10) v.append(ch);
                        ThorBridge.setString("online_id", v.toString());
                    } else if (ok) { StringBuilder v = new StringBuilder(); for (char ch : kb.toString().toCharArray()) if (Character.isLetterOrDigit(ch) && ch < 0x80) v.append(Character.toUpperCase(ch)); ThorBridge.setString("lbp_room", v.toString()); }
                    kbSeq = -1; kbSwallow = true; java.util.Arrays.fill(kbDown, -1); break;
                }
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
