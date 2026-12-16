package org.projectnativ.thor;

import android.graphics.Canvas;
import android.graphics.CornerPathEffect;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import java.util.Random;

/* The bottom screen's look, drawn rather than loaded, in two styles. Craft (the Automatic theme): cardboard, a coloured
 * pad, running stitches, a sewing button and paper tags. Flat (Black Piano, White): one plain surface, hairlines, a plain
 * typeface and nothing that asks to be looked at. Every texture is seeded, so the screen looks the same each time. */
final class Craft {
    /* the colours: the theme's (palette), all of them set at once */
    static int CARDBOARD, CARDBOARD_DARK, CARDBOARD_FLECK, FELT, FELT_LIGHT, FELT_DARK, THREAD, PAPER, PAPER_EDGE, INK,
        BG, TAB_OFF, OFF, LABEL, ACCENT, ACCENT_DARK, RED, RED_DARK, SYM, SYM_SHADOW, GLOW, ON_ACCENT;
    static boolean FLAT, POP;
    /* the player's choices for the pad (FeltPadView's "Touch pad look"): its shapes shown, the settings button's colour
     * (0: the theme's), and their own picture inside the pad (null: none) */
    static boolean SYMBOLS = true;
    static int COG;
    static android.graphics.Bitmap PAD_PIC;
    static float[] PAD_FRAME = {1, .5f, .5f, 0};   /* how the player placed it: zoom (1 = just fills), where it sits (0-1 across what overflows), turn (degrees) */
    /* the buttons' colours offered on their page (0: the theme's own); any other comes from the rainbow */
    static final int[] COGS = {0, 0xFFE8553A, 0xFFF29A38, 0xFFF2CC3A, 0xFF6DBE5A, 0xFF33B5A8, 0xFF3C8DE0, 0xFF8A62C9, 0xFFE86AA8, 0xFFFFFFFF, 0xFF8E8E96, 0xFF26262B};
    static int[] POPC;   /* Pop: its four party colours */
    static int PLACE;   /* Pop: where the player is (ThorBridge.place()): 0 a level, 1 the Pod, 2 the Pod's computer, 3 loading */
    static final int SUN = 0xFFFFE08A;

    /* The themes (the numbers are the ones saved; 1 was Classic, which is Automatic now).
     * Automatic: the flat look, dark, lit by what is on the top screen (ambient(), AMB). BASE is the craft look the first
     * start's screens keep (ImportActivity).
     * Black Piano: true black all over -- an OLED's pixels off, so the screen runs into the Thor's own black -- with the pad
     * a hairline, its shapes barely there, light grey words and a white accent.
     * White: the same, the other way round. */
    static final int THEME_ADAPTIVE = 0, THEME_PIANO = 2, THEME_WHITE = 3;
    static final int[] BASE = {0xFFC9A77A, 0xFFB08B5C, 0xFFA27D50, 0xFF2F7D8C, 0xFF3F95A6, 0xFF256876, 0xFFF3E6CF, 0xFFF3E6CF, 0xFF7A5A3A, 0xFF4A3320,
        0xFF4A3724, 0xFF614A34, 0xFFCDBB9C, 0xFFF3E6CF, 0xFF2F7D8C, 0xFF256876, 0xFFE8553A, 0xFFB83E27, 0xFF55A9B9, 0xFF1F5A66, 0xFFFFFFFF, 0xFFFFFFFF};
    /* (flat: FELT_LIGHT is the pad's rim, THREAD a switch's knob when off, PAPER a card and PAPER_EDGE its hairline) */
    static final int[] PIANO = {0xFF000000, 0xFF000000, 0xFF000000, 0xFF000000, 0xFF1D1D21, 0xFF000000, 0xFF8E8E96, 0xFF0F0F11, 0xFF202024, 0xFFEDEDF1,
        0xFF000000, 0xFF0F0F11, 0xFF2A2A2F, 0xFFA8A8B0, 0xFFEDEDF1, 0xFFB9B9C0, 0xFFE5484D, 0xFFB0363A, 0xFF26262B, 0xFF000000, 0xFFFFFFFF, 0xFF000000};
    static final int[] WHITE = {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFE2E2E7, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF4F4F7, 0xFFE8E8ED, 0xFF1B1B1F,
        0xFFFFFFFF, 0xFFF1F1F4, 0xFFD5D5DB, 0xFF5A5A62, 0xFF1B1B1F, 0xFF3A3A40, 0xFFE5484D, 0xFFB0363A, 0xFFE0E0E5, 0xFFFFFFFF, 0xFF1B1B1F, 0xFFFFFFFF};
    static { palette(BASE); }
    static void palette(int[] p) { palette(p, false); }
    static void palette(int[] p, boolean flat) {
        CARDBOARD = p[0]; CARDBOARD_DARK = p[1]; CARDBOARD_FLECK = p[2]; FELT = p[3]; FELT_LIGHT = p[4]; FELT_DARK = p[5];
        THREAD = p[6]; PAPER = p[7]; PAPER_EDGE = p[8]; INK = p[9]; BG = p[10]; TAB_OFF = p[11]; OFF = p[12]; LABEL = p[13];
        ACCENT = p[14]; ACCENT_DARK = p[15]; RED = p[16]; RED_DARK = p[17]; SYM = p[18]; SYM_SHADOW = p[19]; GLOW = p[20]; ON_ACCENT = p[21];
        FLAT = flat; POP = false; AMB = null;
    }
    /* what reads on a colour: near-black on a light one, white on a dark one */
    static int on(int col) { int r = (col >> 16) & 255, g = (col >> 8) & 255, b = col & 255; return 0.299 * r + 0.587 * g + 0.114 * b > 165 ? 0xFF1B1B1F : 0xFFFFFFFF; }
    private static int hsv(float h, float s, float v) {
        h = ((h % 360) + 360) % 360; s = Math.max(0, Math.min(1, s)); v = Math.max(0, Math.min(1, v));
        return android.graphics.Color.HSVToColor(new float[] {h, s, v});
    }
    /* Automatic: the flat look lit by the game. For a picture of hue h (degrees), colourfulness c and brightness v (0-1):
     * everything stays dark -- the bottom screen never outshines the game -- and takes the level's hue: a near-black board
     * and cards with a breath of it, words a pale tint, and the accent the level's own colour, bright. A grey picture gives
     * plain greys. Over that the pad carries the light itself (AMB, felt()). */
    static int[] ambient(float h, float c, float v) {
        final float s = c < 0.06f ? 0 : Math.max(0.35f, Math.min(0.75f, 0.30f + c * 1.6f));
        final int board = hsv(h, s * .9f, .05f), card = hsv(h, s * .7f, .10f);
        return new int[] {
            board, board, board, hsv(h, s, .075f), hsv(h, s * .8f, .21f), board,
            hsv(h, s * .3f, .58f), card, hsv(h, s * .6f, .18f), 0xFFF1F1F4,
            board, card, hsv(h, s * .5f, .23f), hsv(h, s * .2f, .74f), hsv(h, Math.min(.5f, s * .75f), .94f), hsv(h, s * .6f, .70f),
            0xFFE5484D, 0xFFB0363A, 0x24FFFFFF, 0xFF000000, 0xFFFFFFFF, 0xFF0A0A0C};
    }
    /* Automatic, as it is: Pop -- a party made by hand. Bright, never formal: a board in the level's own colour scattered
     * with big paper shapes, everything on it a sticker (a thick dark outline, a hard shadow, a little crooked), the hand's
     * letters, and four party colours (POPC) set against the level's hue. The board is as light as the place is -- a dark level gives a dark board, a sunny one a bright one;
     * a grey picture gives sky blue. The pad is dyed by the game's light (AMB). */
    static int[] pop(float h, float c, float v) {
        if (c < 0.06f) h = 200;
        final float bv = Math.max(.17f, Math.min(.86f, .20f + .78f * v));   /* (as light as the place is: a dark level, a dark board) */
        final int bg = hsv(h, .60f, bv), ink = hsv(h, .55f, .15f);
        final boolean light = 0.299f * ((bg >> 16) & 255) + 0.587f * ((bg >> 8) & 255) + 0.114f * (bg & 255) > 165;
        return new int[] {
            bg, hsv(h, .46f, Math.min(1, bv + .12f)), bg, hsv(h, .72f, bv * .66f), bg, ink,
            0xFFFFFFFF, 0xFFFFFBF2, ink, ink,
            hsv(h, .62f, bv * .84f), hsv(h, .28f, Math.min(1, bv + .24f)), 0xFFDCD6C8, light ? ink : 0xFFFFFFFF, hsv(h + 150, .62f, 1f), ink,
            hsv(h + 180, .70f, 1f), ink, 0x66FFFFFF, ink, 0xFFFFFFFF, ink};
    }
    static int[] confetti(float h, float c) {
        if (c < 0.06f) h = 200;
        return new int[] {hsv(h + 180, .66f, 1f), hsv(h + 60, .60f, 1f), hsv(h + 240, .55f, 1f), hsv(h + 120, .60f, 1f)};
    }
    /* a sticker: its hard shadow straight below (unless it's pressed into it), its colour, its dark outline */
    void hard(Canvas c, RectF r, float rad, int color, boolean shadow, float stroke) {
        fill.setStyle(Paint.Style.FILL);
        if (shadow) { fill.setColor(INK); c.drawRoundRect(r.left, r.top + 4 * dp, r.right, r.bottom + 4 * dp, rad, rad, fill); }
        fill.setColor(color); c.drawRoundRect(r, rad, rad, fill);
        line.setPathEffect(null); line.setColor(INK); line.setAlpha(255); line.setStrokeWidth(stroke); c.drawRoundRect(r, rad, rad, line);
    }

    /* Automatic's light: the colours of the left, middle and right of the top screen, and how strong (0-1). The pad shows
     * them along its top edge -- the edge under the top screen -- fading down, as if the game's picture shone onto it. */
    static int[] AMB; static float AMB_K;
    /* partway from one palette to another */
    static int[] mix(int[] a, int[] b, float t) {
        int[] o = new int[a.length];
        for (int i = 0; i < a.length; i++) o[i] = mix(a[i], b[i], t);
        return o;
    }
    static int mix(int a, int b, float t) {
        int r = 0xFF000000;
        for (int sh = 0; sh < 24; sh += 8) r |= Math.round(((a >> sh) & 255) * (1 - t) + ((b >> sh) & 255) * t) << sh;
        return r;
    }

    final float dp;
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Typeface hand = Typeface.create("casual", Typeface.BOLD), plain = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final Path path = new Path(), clip = new Path();
    private RadialGradient halo; private int haloOf;

    Craft(float dp) {
        this.dp = dp;
        line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
        text.setTypeface(hand); text.setTextAlign(Paint.Align.CENTER);
    }

    void cardboard(Canvas c, float w, float h) {
        c.drawColor(CARDBOARD);
        if (FLAT) return;
        if (POP) {   /* big paper shapes and dots, thrown over the board */
            Random r = new Random(11);
            line.setPathEffect(null); line.setColor(CARDBOARD_DARK); line.setAlpha(255); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
            for (int i = 0; i < 38; i++) {
                float x = r.nextFloat() * w, y = r.nextFloat() * h, s = (11 + r.nextFloat() * 20) * dp;
                line.setStrokeWidth(s * .30f); c.save(); c.rotate(r.nextFloat() * 90 - 45, x, y); shape(c, i, x, y, s); c.restore();
            }
            fill.setStyle(Paint.Style.FILL); fill.setColor(CARDBOARD_DARK);
            for (int i = 0; i < 46; i++) c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, (2.5f + r.nextFloat() * 4.5f) * dp, fill);
            line.setStrokeCap(Paint.Cap.BUTT);
            return;
        }
        Random r = new Random(7);
        fill.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 260; i++) {   /* the fibres and flecks of a cut box */
            fill.setColor(r.nextBoolean() ? CARDBOARD_FLECK : CARDBOARD_DARK); fill.setAlpha(60 + r.nextInt(80));
            c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, (0.6f + r.nextFloat() * 1.6f) * dp, fill);
        }
        line.setColor(CARDBOARD_DARK); line.setAlpha(70); line.setStrokeWidth(1.2f * dp); line.setPathEffect(null);
        for (int i = 0; i < 40; i++) { float x = r.nextFloat() * w, y = r.nextFloat() * h; c.drawLine(x, y, x + (8 + r.nextFloat() * 18) * dp, y + (r.nextFloat() - .5f) * 3 * dp, line); }
        fill.setAlpha(255); line.setAlpha(255);
    }

    /* the pad's shapes: how far in from its edge they start, their pitch, size and line (dp) */
    private static final float PAD_M = 10, PAD_STEP = 14, PAD_SIZE = 3.1f, PAD_LINE = 1.0f;

    /* the touch pad, as the Vita's back is: one smooth surface set a little into the board with a fine rim, one flat colour,
     * and its four shapes in close rows all over it. Flat: the board's own colour inside a hairline. */
    void felt(Canvas c, RectF r, float radius) {
        fill.setStyle(Paint.Style.FILL);
        if (PAD_PIC != null) {   /* the player's picture, filling the pad (cut to it), the shapes over it if they're on, the theme's rim */
            if (POP) { fill.setColor(INK); c.drawRoundRect(r.left, r.top + 5 * dp, r.right, r.bottom + 5 * dp, radius, radius, fill); }
            else if (!FLAT) { fill.setColor(FELT_DARK); c.drawRoundRect(r.left, r.top + 2 * dp, r.right, r.bottom + 2 * dp, radius, radius, fill); }
            c.save(); clip.reset(); clip.addRoundRect(r, radius, radius, Path.Direction.CW); c.clipPath(clip);
            cover(c, PAD_PIC, r, PAD_FRAME);
            shade(c, r, 0, FLAT ? .32f : .28f);
            if (SYMBOLS) {   /* the shapes in the picture's own colours, lighter, half see-through: pressed into it, not printed over it */
                float pm = PAD_M * dp; RectF sr = new RectF(r.left + pm, r.top + pm, r.right - pm, r.bottom - pm);
                android.graphics.Bitmap t = tint(PAD_PIC);
                android.graphics.BitmapShader sh = new android.graphics.BitmapShader(t, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
                android.graphics.Matrix m = new android.graphics.Matrix(); m.setRectToRect(new RectF(0, 0, t.getWidth(), t.getHeight()), placed(PAD_PIC, r, PAD_FRAME), android.graphics.Matrix.ScaleToFit.FILL);
                m.postRotate(turn(PAD_FRAME), r.centerX(), r.centerY()); sh.setLocalMatrix(m);
                line.setPathEffect(null); line.setStrokeWidth(PAD_LINE * 1.15f * dp); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
                line.setColor(0xFFFFFFFF); line.setShader(sh); line.setAlpha(FLAT ? 120 : 140);
                grid(c, sr, PAD_STEP * dp, PAD_SIZE * dp, 0);
                line.setShader(null); line.setAlpha(255); line.setStrokeCap(Paint.Cap.BUTT);
            }
            c.restore();
            line.setPathEffect(null); line.setAlpha(255);
            if (POP) { line.setColor(INK); line.setStrokeWidth(3.4f * dp); } else if (FLAT) { line.setColor(FELT_LIGHT); line.setStrokeWidth(1.2f * dp); } else { line.setColor(FELT_DARK); line.setStrokeWidth(1.4f * dp); }
            c.drawRoundRect(r, radius, radius, line);
            return;
        }
        if (POP) {   /* a patch of cloth: a sticker's shadow and outline, dyed by the game's light, sewn on with white thread */
            fill.setColor(INK); c.drawRoundRect(r.left, r.top + 5 * dp, r.right, r.bottom + 5 * dp, radius, radius, fill);
            fill.setColor(FELT); c.drawRoundRect(r, radius, radius, fill);
            c.save(); clip.reset(); clip.addRoundRect(r, radius, radius, Path.Direction.CW); c.clipPath(clip);
            if (AMB != null) {
                fill.setColor(0xFF000000); fill.setShader(new LinearGradient(r.left, 0, r.right, 0, AMB, null, Shader.TileMode.CLAMP)); fill.setAlpha(Math.round(255 * Math.min(.8f, AMB_K * 1.5f)));
                c.drawRect(r, fill);
                fill.setAlpha(255); fill.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[] {FELT & 0x00FFFFFF, (FELT & 0x00FFFFFF) | 0x50000000, (FELT & 0x00FFFFFF) | 0xA8000000}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
                c.drawRect(r, fill); fill.setShader(null);
            }
            emblem(c, r);
            float pm = PAD_M * dp;
            if (SYMBOLS) symbols(c, new RectF(r.left + pm, r.top + pm, r.right - pm, r.bottom - pm), PAD_STEP * dp, PAD_SIZE * dp, PAD_LINE * 1.3f * dp);
            c.restore();
            line.setPathEffect(null); line.setColor(INK); line.setAlpha(255); line.setStrokeWidth(3.4f * dp); c.drawRoundRect(r, radius, radius, line);
            line.setColor(THREAD); line.setAlpha(210); line.setStrokeWidth(2.4f * dp); line.setStrokeCap(Paint.Cap.ROUND); line.setPathEffect(new DashPathEffect(new float[] {9 * dp, 8 * dp}, 0));
            c.drawRoundRect(r.left + 6.5f * dp, r.top + 6.5f * dp, r.right - 6.5f * dp, r.bottom - 6.5f * dp, radius - 5 * dp, radius - 5 * dp, line);
            line.setPathEffect(null); line.setAlpha(255); line.setStrokeCap(Paint.Cap.BUTT);
            return;
        }
        if (!FLAT) { fill.setColor(FELT_DARK); c.drawRoundRect(r.left, r.top + 2 * dp, r.right, r.bottom + 2 * dp, radius, radius, fill); }   /* (its edge, under it) */
        fill.setColor(FELT); c.drawRoundRect(r, radius, radius, fill);
        c.save(); clip.reset(); clip.addRoundRect(r, radius, radius, Path.Direction.CW); c.clipPath(clip);
        if (FLAT && AMB != null) {   /* the game's light: its colours side to side, then the pad's own colour coming back over them towards the bottom */
            fill.setColor(0xFF000000); fill.setShader(new LinearGradient(r.left, 0, r.right, 0, AMB, null, Shader.TileMode.CLAMP)); fill.setAlpha(Math.round(255 * AMB_K));
            c.drawRect(r, fill);
            fill.setAlpha(255); fill.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[] {FELT & 0x00FFFFFF, (FELT & 0x00FFFFFF) | 0x9A000000, FELT}, new float[] {0, .38f, .86f}, Shader.TileMode.CLAMP));
            c.drawRect(r, fill); fill.setShader(null);
        }
        float m = PAD_M * dp;
        if (SYMBOLS) symbols(c, new RectF(r.left + m, r.top + m, r.right - m, r.bottom - m), PAD_STEP * dp, PAD_SIZE * dp, PAD_LINE * dp);
        c.restore();
        line.setPathEffect(null);
        if (FLAT) {
            line.setStrokeWidth(1.2f * dp); line.setColor(FELT_LIGHT); line.setAlpha(255);
            c.drawRoundRect(r.left + .6f * dp, r.top + .6f * dp, r.right - .6f * dp, r.bottom - .6f * dp, radius, radius, line);
            return;
        }
        line.setStrokeWidth(1.4f * dp);
        line.setColor(FELT_DARK); line.setAlpha(255); c.drawRoundRect(r.left + .7f * dp, r.top + .7f * dp, r.right - .7f * dp, r.bottom - .7f * dp, radius, radius, line);   /* (the rim: a dark line, a light one just inside) */
        line.setColor(SYM); line.setAlpha(70); c.drawRoundRect(r.left + 2.1f * dp, r.top + 2.1f * dp, r.right - 2.1f * dp, r.bottom - 2.1f * dp, radius - 1.4f * dp, radius - 1.4f * dp, line);
        line.setAlpha(255);
    }

    /* Pop: the place's mark, big and faint in the middle of the pad, a little askew -- a star for the Pod (home), a ringed
     * planet for the Pod's computer (the planets, the menus); a level has none (its colours say where it is) */
    private void emblem(Canvas c, RectF r) {
        if (PLACE != 1 && PLACE != 2) return;
        float cx = r.centerX(), cy = r.centerY(), R = Math.min(r.width(), r.height()) * .30f;
        line.setPathEffect(null); line.setColor(0xFFFFFFFF); line.setAlpha(52); line.setStrokeWidth(R * .15f); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
        c.save();
        if (PLACE == 1) {
            c.rotate(-9, cx, cy); path.reset();
            for (int i = 0; i < 10; i++) {
                double a = Math.toRadians(-90 + i * 36); float q = i % 2 == 0 ? R : R * .52f, x = cx + (float) Math.cos(a) * q, y = cy + (float) Math.sin(a) * q;
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            path.close(); line.setPathEffect(new CornerPathEffect(R * .12f)); c.drawPath(path, line); line.setPathEffect(null);
        } else {
            c.rotate(-18, cx, cy);
            c.drawCircle(cx, cy, R * .62f, line);
            c.drawArc(new RectF(cx - R * 1.25f, cy - R * .30f, cx + R * 1.25f, cy + R * .30f), -28, 236, false, line);   /* (its ring, behind it at the top) */
        }
        c.restore(); line.setAlpha(255); line.setStrokeCap(Paint.Cap.BUTT);
    }
    /* Pop, while the game loads: a wave of the party's colours crossing the pad's shapes, left to right, over and over
     * (t seconds) -- something calm to watch that says "it's coming" */
    void wave(Canvas c, RectF pad, float radius, float t) {
        float m = PAD_M * dp, l = pad.left + m, top = pad.top + m, w = pad.width() - 2 * m, h = pad.height() - 2 * m, step = PAD_STEP * dp;
        int cols = Math.max(1, (int) (w / step)), rows = Math.max(1, (int) (h / step));
        float sx = w / cols, sy = h / rows, span = 5.5f, at = ((t * .42f) % 1f) * (cols + 2 * span) - span;
        c.save(); clip.reset(); clip.addRoundRect(pad, radius, radius, Path.Direction.CW); c.clipPath(clip);
        line.setPathEffect(null); line.setStrokeCap(Paint.Cap.ROUND);
        for (int i = Math.max(0, (int) (at - span)); i <= Math.min(cols - 1, (int) (at + span) + 1); i++) for (int j = 0; j < rows; j++) {
            float k = 1 - Math.abs(i + (j - rows / 2f) * .35f - at) / span; if (k <= 0) continue;   /* (the wave leans, like a flag) */
            line.setColor(POP ? POPC[(i + j) & 3] : GLOW); line.setAlpha(Math.round(k * k * 235)); line.setStrokeWidth((PAD_LINE * 1.3f + 1.1f * k) * dp);
            shape(c, i + j, l + (i + .5f) * sx, top + (j + .5f) * sy, PAD_SIZE * dp * (1 + .7f * k * k));
        }
        line.setAlpha(255); line.setStrokeCap(Paint.Cap.BUTT);
        c.restore();
    }

    /* one of the four: triangle, circle, cross, square */
    private void shape(Canvas c, int kind, float x, float y, float size) {
        switch (kind & 3) {
            case 0: path.reset(); path.moveTo(x, y - size); path.lineTo(x + size * .95f, y + size * .7f); path.lineTo(x - size * .95f, y + size * .7f); path.close(); c.drawPath(path, line); break;
            case 1: c.drawCircle(x, y, size * .85f, line); break;
            case 2: { float a = size * .72f; c.drawLine(x - a, y - a, x + a, y + a, line); c.drawLine(x - a, y + a, x + a, y - a, line); break; }
            default: { float a = size * .70f; c.drawRect(x - a, y - a, x + a, y + a, line); break; }
        }
    }

    /* a picture filling r, cut to it (the middle kept) */
    void cover(Canvas c, android.graphics.Bitmap b, RectF r) { cover(c, b, r, null); }
    /* ... placed as the player left it: f = {zoom, x, y}, x and y how far along what overflows the picture is moved (0.5 the middle) */
    private final Paint pic = new Paint(Paint.FILTER_BITMAP_FLAG);
    void cover(Canvas c, android.graphics.Bitmap b, RectF r, float[] f) {
        c.save(); c.clipRect(r); c.rotate(turn(f), r.centerX(), r.centerY()); c.drawBitmap(b, null, placed(b, r, f), pic); c.restore();
    }
    static float turn(float[] f) { return f != null && f.length > 3 ? f[3] : 0; }
    /* what the picture must cover, turned with it: r's bounds as seen from the turned picture (width, height) */
    static float[] box(RectF r, float deg) {
        double a = Math.toRadians(deg); float co = (float) Math.abs(Math.cos(a)), si = (float) Math.abs(Math.sin(a));
        return new float[] {r.width() * co + r.height() * si, r.width() * si + r.height() * co};
    }
    /* where the picture goes, in the turned frame (turned about r's middle) */
    static RectF placed(android.graphics.Bitmap b, RectF r, float[] f) {
        float z = f != null ? Math.max(1, f[0]) : 1, fx = f != null ? f[1] : .5f, fy = f != null ? f[2] : .5f; float[] bx = box(r, turn(f));
        float s = Math.max(bx[0] / b.getWidth(), bx[1] / b.getHeight()) * z, w = b.getWidth() * s, h = b.getHeight() * s;
        float l = r.centerX() - bx[0] / 2 - (w - bx[0]) * fx, t = r.centerY() - bx[1] / 2 - (h - bx[1]) * fy;
        return new RectF(l, t, l + w, t + h);
    }

    /* a key of the bottom screen's keyboard: a card with its letter, the accent for OK */
    void key(Canvas c, RectF r, boolean pressed, String label, boolean accent, float size) {
        float d = card(c, r, pressed, accent ? ACCENT : PAPER, !accent);
        text.setTextAlign(Paint.Align.CENTER); text.setColor(accent ? ON_ACCENT : INK); fit(label, size, r.width() - 10 * dp);
        c.drawText(label, r.centerX(), middle(r.centerY() + d), text);
    }
    /* the text field above it: the text, its caret, and how much of the game's limit it takes */
    void field(Canvas c, RectF r, String s, boolean caret, String count) {
        card(c, r, false, PAPER, true);
        text.setTextAlign(Paint.Align.LEFT); text.setColor(INK); text.setTextSize(22 * dp);
        float room = r.width() - 40 * dp - 70 * dp; String shown = s;
        while (shown.length() > 0 && text.measureText(shown) > room) shown = shown.substring(1);   /* (a long text: its end) */
        float x = r.left + 18 * dp, y = middle(r.centerY());
        c.drawText(shown, x, y, text);
        if (caret) { float cx = x + text.measureText(shown) + 2 * dp; line.setPathEffect(null); line.setColor(INK); line.setAlpha(255); line.setStrokeWidth(2 * dp); c.drawLine(cx, r.centerY() - 13 * dp, cx, r.centerY() + 13 * dp, line); }
        text.setTextAlign(Paint.Align.RIGHT); text.setTextSize(13 * dp); if (FLAT) text.setColor(LABEL); else text.setAlpha(160);
        c.drawText(count, r.right - 16 * dp, y, text); text.setAlpha(255); text.setTextAlign(Paint.Align.CENTER);
    }

    /* the Vita's back: its four shapes in close rows, each row one along from the last (as the real one's run in
     * diagonals). Craft: pressed in -- a dark edge above, a light one below. Flat: one fine line. */
    void symbols(Canvas c, RectF r, float step, float size, float stroke) {
        line.setPathEffect(null); line.setStrokeWidth(stroke); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
        final boolean one = FLAT || POP;
        for (int pass = one ? 1 : 0; pass < 2; pass++) {
            line.setColor(pass == 0 ? SYM_SHADOW : SYM); if (!one) line.setAlpha(pass == 0 ? 150 : 175);
            grid(c, r, step, size, one ? 0 : pass == 0 ? -0.7f * stroke : 0.35f * stroke);
        }
        line.setAlpha(255); line.setStrokeCap(Paint.Cap.BUTT);
    }
    /* the shapes in their rows over r, in the line's paint as it is */
    private void grid(Canvas c, RectF r, float step, float size, float d) {
        int cols = Math.max(1, (int) (r.width() / step)), rows = Math.max(1, (int) (r.height() / step));
        float sx = r.width() / cols, sy = r.height() / rows;
        for (int j = 0; j < rows; j++) for (int i = 0; i < cols; i++) shape(c, i + j, r.left + (i + .5f) * sx, r.top + (j + .5f) * sy + d, size);
    }
    /* the player's picture, small and lighter: each shape takes the colour of the spot it's on */
    private android.graphics.Bitmap tinted, tintOf;
    private android.graphics.Bitmap tint(android.graphics.Bitmap b) {
        if (tintOf == b && tinted != null) return tinted;
        float s = Math.min(1f, 160f / Math.max(b.getWidth(), b.getHeight()));
        android.graphics.Bitmap t = android.graphics.Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * s)), Math.max(1, Math.round(b.getHeight() * s)), true).copy(android.graphics.Bitmap.Config.ARGB_8888, true);
        int n = t.getWidth() * t.getHeight(); int[] px = new int[n]; t.getPixels(px, 0, t.getWidth(), 0, 0, t.getWidth(), t.getHeight());
        float[] hsv = new float[3];
        for (int i = 0; i < n; i++) { android.graphics.Color.colorToHSV(px[i], hsv); hsv[1] *= .8f; hsv[2] = .62f + .38f * hsv[2]; px[i] = android.graphics.Color.HSVToColor(hsv); }
        t.setPixels(px, 0, t.getWidth(), 0, 0, t.getWidth(), t.getHeight());
        tinted = t; tintOf = b; return t;
    }

    /* a finger on the pad: no mark of its own -- the pad's shapes around it light up, most under the finger and none a
     * thumb's width away, over the faintest halo. a: how much of it (0-1), as it comes and goes. */
    void glow(Canvas c, RectF pad, float radius, float x, float y, float a) {
        if (a <= 0) return;
        final float R = 76 * dp; final boolean dark = (GLOW & 255) < 128;
        c.save(); clip.reset(); clip.addRoundRect(pad, radius, radius, Path.Direction.CW); c.clipPath(clip);
        if (halo == null || haloOf != GLOW) {
            haloOf = GLOW; int rgb = GLOW & 0x00FFFFFF;
            halo = new RadialGradient(0, 0, 1, new int[] {0xFF000000 | rgb, 0x50000000 | rgb, rgb}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP);
        }
        c.save(); c.translate(x, y); c.scale(R, R);
        fill.setStyle(Paint.Style.FILL); fill.setColor(0xFF000000); fill.setShader(halo); fill.setAlpha(Math.round(a * (dark ? 16 : FLAT ? 30 : POP ? 70 : 44)));
        if (!SYMBOLS) fill.setAlpha(Math.round(a * (PAD_PIC != null ? 120 : dark ? 60 : 110)));   /* (no shapes to light: the halo says it alone) */
        c.drawCircle(0, 0, 1, fill); fill.setShader(null); fill.setAlpha(255);
        c.restore();
        if (!SYMBOLS) { c.restore(); return; }
        float m = PAD_M * dp, l = pad.left + m, t = pad.top + m, w = pad.width() - 2 * m, h = pad.height() - 2 * m, step = PAD_STEP * dp;
        int cols = Math.max(1, (int) (w / step)), rows = Math.max(1, (int) (h / step));
        float sx = w / cols, sy = h / rows;
        int i0 = Math.max(0, (int) ((x - R - l) / sx)), i1 = Math.min(cols - 1, (int) ((x + R - l) / sx)), j0 = Math.max(0, (int) ((y - R - t) / sy)), j1 = Math.min(rows - 1, (int) ((y + R - t) / sy));
        line.setPathEffect(null); line.setStrokeWidth(PAD_LINE * 1.15f * dp); line.setStrokeCap(Paint.Cap.ROUND); line.setColor(GLOW);
        for (int j = j0; j <= j1; j++) for (int i = i0; i <= i1; i++) {
            float px = l + (i + .5f) * sx, py = t + (j + .5f) * sy, k = 1 - (float) Math.hypot(px - x, py - y) / R;
            if (k <= 0) continue;
            if (POP) {   /* a party under the finger: the shapes swell and take the four colours */
                line.setColor(POPC[(i + j) & 3]); line.setAlpha(Math.round(a * Math.min(1, k * 1.7f) * 255)); line.setStrokeWidth((PAD_LINE * 1.3f + 1.5f * k * a) * dp);
                shape(c, i + j, px, py, PAD_SIZE * dp * (1 + 1.0f * k * k * a));
                continue;
            }
            line.setAlpha(Math.round(a * k * k * (dark ? 170 : 225)));
            shape(c, i + j, px, py, PAD_SIZE * dp);
        }
        line.setAlpha(255); line.setStrokeCap(Paint.Cap.BUTT);
        c.restore();
    }

    void stitch(Canvas c, RectF r, float radius, int color) {
        line.setColor(color); line.setStrokeWidth(3.2f * dp); line.setPathEffect(new DashPathEffect(new float[] {11 * dp, 8 * dp}, 0));
        c.drawRoundRect(r, radius, radius, line);
        line.setPathEffect(null);
    }

    /* a cog of eight teeth, ro to their tips, with its hole */
    private void icon(Canvas c, int icon, float cx, float cy, float ro, int color, int hole) {
        if (icon == ICON_COG) { cog(c, cx, cy, ro, color, hole); return; }
        line.setPathEffect(null); line.setColor(color); line.setAlpha(255); line.setStrokeCap(Paint.Cap.ROUND);
        fill.setStyle(Paint.Style.FILL); fill.setColor(color);
        if (icon == ICON_GLOBE) {   /* the Community: a planet, its equator and a meridian */
            line.setStrokeWidth(ro * .17f);
            c.drawCircle(cx, cy, ro * .92f, line);
            c.drawOval(new RectF(cx - ro * .4f, cy - ro * .92f, cx + ro * .4f, cy + ro * .92f), line);
            c.drawLine(cx - ro * .92f, cy, cx + ro * .92f, cy, line);
            line.setStrokeCap(Paint.Cap.BUTT);
            return;
        }
        if (icon == ICON_PAD) {   /* a little pad with a finger's spot on it */
            line.setStrokeWidth(ro * .2f); RectF r = new RectF(cx - ro, cy - ro * .74f, cx + ro, cy + ro * .74f);
            c.drawRoundRect(r, ro * .3f, ro * .3f, line);
            c.drawCircle(cx + ro * .2f, cy + ro * .05f, ro * .24f, fill);
            fill.setAlpha(110); c.drawCircle(cx + ro * .2f, cy + ro * .05f, ro * .44f, fill); fill.setAlpha(255);
        } else {   /* three sliders, each with its knob */
            line.setStrokeWidth(ro * .17f); final float[] at = {.45f, -.4f, .15f};
            for (int i = 0; i < 3; i++) {
                float y = cy + (i - 1) * ro * .66f, kx = cx + at[i] * ro;
                c.drawLine(cx - ro, y, cx + ro, y, line);
                c.drawCircle(kx, y, ro * .26f, fill); fill.setColor(hole); c.drawCircle(kx, y, ro * .11f, fill); fill.setColor(color);
            }
        }
        line.setStrokeCap(Paint.Cap.BUTT);
    }
    /* a player's picture made quieter, so the pad's light, its shapes and the words over it still read: the theme's own
     * ground over it (black on Black Piano, white on White, the game's dark tint on Automatic), always the same amount */
    void shade(Canvas c, RectF r, float radius, float amount) {
        fill.setStyle(Paint.Style.FILL); fill.setColor((BG & 0x00FFFFFF) | (Math.round(255 * amount) << 24));
        if (radius > 0) c.drawRoundRect(r, radius, radius, fill); else c.drawRect(r, fill);
    }
    private void cog(Canvas c, float cx, float cy, float ro, int color, int hole) {
        float ri = ro * .75f; path.reset();
        final double[] at = {-13, -8.5, 8.5, 13};
        for (int i = 0; i < 8; i++) for (int k = 0; k < 4; k++) {
            double ang = Math.toRadians(i * 45 + at[k]); float r = k == 1 || k == 2 ? ro : ri;
            float px = cx + (float) Math.cos(ang) * r, py = cy + (float) Math.sin(ang) * r;
            if (i == 0 && k == 0) path.moveTo(px, py); else path.lineTo(px, py);
        }
        path.close();
        fill.setStyle(Paint.Style.FILL); fill.setColor(color); fill.setPathEffect(new CornerPathEffect(ro * .07f)); c.drawPath(path, fill); fill.setPathEffect(null);
        fill.setColor(hole); c.drawCircle(cx, cy, ro * .34f, fill);
    }
    /* the arrow back */
    private void arrow(Canvas c, float cx, float cy, float a, float width, int color) {
        line.setPathEffect(null); line.setColor(color); line.setAlpha(255); line.setStrokeWidth(width); line.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(cx + a * 1.15f, cy, cx - a * 1.15f, cy, line); c.drawLine(cx - a * 1.15f, cy, cx - a * .1f, cy - a, line); c.drawLine(cx - a * 1.15f, cy, cx - a * .1f, cy + a, line);
        line.setStrokeCap(Paint.Cap.BUTT);
    }

    /* the settings button, with a cog on it, or a back arrow while the settings are open. Craft: a red felt button with a
     * stitched rim. Flat: a small quiet disc in a hairline, its cog in the words' grey -- there to be found, not seen. */
    void button(Canvas c, float cx, float cy, float rad, boolean pressed, boolean open) { button(c, cx, cy, rad, pressed, open, ICON_COG); }
    /* the bottom row's buttons: the settings' cog, the touch pad's look, the game's tweaks (each in the button's colour) */
    static final int ICON_COG = 0, ICON_PAD = 1, ICON_TWEAKS = 2, ICON_GLOBE = 3;
    void button(Canvas c, float cx, float cy, float rad, boolean pressed, boolean open, int icon) {
        fill.setStyle(Paint.Style.FILL);
        final int red = COG != 0 ? COG : RED, redDark = COG != 0 ? mix(COG, 0xFF000000, .3f) : RED_DARK, onRed = COG != 0 ? on(COG) : INK;
        if (FLAT) {
            /* Black Piano and White stay out of the game's way: a quiet disc of the theme's own grey, its mark a little
             * stronger; a colour the player chose comes muted, half the theme's card */
            float r = rad * .76f; final int mine = COG != 0 ? mix(COG, PAPER, .55f) : 0;
            int face = mine != 0 ? (pressed ? mix(mine, INK, .15f) : mine) : pressed ? OFF : TAB_OFF, mark = mine != 0 ? mix(on(mine), mine, .25f) : pressed ? INK : LABEL;
            fill.setColor(face); c.drawCircle(cx, cy, r, fill);
            line.setPathEffect(null); line.setColor(mine != 0 ? mix(mine, INK, .12f) : pressed ? OFF : PAPER_EDGE); line.setAlpha(255); line.setStrokeWidth(1.2f * dp); c.drawCircle(cx, cy, r, line);
            if (open) arrow(c, cx, cy, r * .36f, r * .12f, mark); else icon(c, icon, cx, cy, r * .50f, mark, face);
            return;
        }
        if (POP) {   /* a sticker of a button: white rim, the party's colour, a cog a little askew */
            if (pressed) cy += 4 * dp; else { fill.setColor(INK); c.drawCircle(cx, cy + 4.5f * dp, rad, fill); }
            fill.setColor(PAPER); c.drawCircle(cx, cy, rad, fill);
            line.setPathEffect(null); line.setColor(INK); line.setAlpha(255); line.setStrokeWidth(3 * dp); c.drawCircle(cx, cy, rad, line);
            fill.setColor(red); c.drawCircle(cx, cy, rad * .76f, fill);
            line.setStrokeWidth(2.4f * dp); c.drawCircle(cx, cy, rad * .76f, line);
            c.save(); c.rotate(-14, cx, cy);
            if (open) arrow(c, cx, cy, rad * .30f, rad * .15f, onRed); else icon(c, icon, cx, cy, rad * .50f, onRed, red);
            c.restore();
            return;
        }
        fill.setColor(redDark); c.drawCircle(cx + 2 * dp, cy + (pressed ? 1 : 4) * dp, rad, fill);
        float y = cy + (pressed ? 3 * dp : 0);
        fill.setColor(red); c.drawCircle(cx, y, rad, fill);
        line.setColor(THREAD); line.setAlpha(170); line.setStrokeWidth(1.8f * dp); line.setPathEffect(new DashPathEffect(new float[] {5 * dp, 4 * dp}, 0));
        c.drawCircle(cx, y, rad * .86f, line); line.setPathEffect(null); line.setAlpha(255);
        if (open) arrow(c, cx, y, rad * .34f, rad * .17f, COG != 0 ? on(COG) : THREAD); else icon(c, icon, cx, y, rad * .56f, COG != 0 ? on(COG) : THREAD, red);
    }

    /* a paper tag, a little crooked, with its words. Flat: a plain button, straight. */
    void tag(Canvas c, float cx, float cy, float w, float h, float deg, int paper, int ink, String title, String value) {
        RectF r = new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        fill.setStyle(Paint.Style.FILL);
        if (FLAT) {
            fill.setColor(paper); c.drawRoundRect(r, 13 * dp, 13 * dp, fill);
            text.setTextAlign(Paint.Align.CENTER); text.setColor(ink); fit(title, 16 * dp, w - 28 * dp); c.drawText(title, cx, middle(cy), text);
            return;
        }
        if (POP) {   /* a sticker label, crooked */
            c.save(); c.rotate(deg, cx, cy);
            hard(c, r, h / 2, paper, deg != 0, 3 * dp);
            text.setTextAlign(Paint.Align.CENTER); text.setColor(INK); fit(title, 18 * dp, w - 32 * dp); c.drawText(title, cx, middle(cy), text);
            c.restore();
            return;
        }
        c.save(); c.rotate(deg, cx, cy);
        fill.setColor(0x33000000); c.drawRoundRect(r.left + 2 * dp, r.top + 4 * dp, r.right + 2 * dp, r.bottom + 4 * dp, 8 * dp, 8 * dp, fill);
        fill.setColor(paper); c.drawRoundRect(r, 8 * dp, 8 * dp, fill);
        line.setColor(paper == PAPER || paper == SUN ? PAPER_EDGE : THREAD); line.setAlpha(200); line.setStrokeWidth(2 * dp);
        line.setPathEffect(new DashPathEffect(new float[] {7 * dp, 6 * dp}, 0));
        c.drawRoundRect(new RectF(r.left + 6 * dp, r.top + 6 * dp, r.right - 6 * dp, r.bottom - 6 * dp), 5 * dp, 5 * dp, line);
        line.setPathEffect(null); line.setAlpha(255);
        fill.setColor(0x55FFFFFF); c.drawRect(cx - 22 * dp, r.top - 7 * dp, cx + 22 * dp, r.top + 9 * dp, fill);   /* a strip of tape */
        text.setColor(ink);
        if (value == null) { fit(title, 17 * dp, w - 28 * dp); c.drawText(title, cx, cy + 6 * dp, text); }
        else {
            text.setTextSize(13 * dp); text.setAlpha(190); c.drawText(title, cx, cy - 8 * dp, text);
            text.setAlpha(255); text.setTextSize(20 * dp); c.drawText(value, cx, cy + 18 * dp, text);
        }
        c.restore();
    }

    /* a language's letters. Craft: the hand, which has no Cyrillic nor all of Polish (a word of both looks broken). Flat: plain. */
    void letters(int lang) { text.setTypeface(FLAT ? plain : Lang.KEYS[lang].equals("russian") || Lang.KEYS[lang].equals("polish") ? Typeface.DEFAULT_BOLD : hand); }
    /* the text's size: that one, or what makes the words fit the room */
    void fit(String s, float size, float room) {
        text.setTextSize(size); float w = text.measureText(s); if (w > room && w > 0) text.setTextSize(size * Math.max(.5f, room / w));
    }
    /* the baseline that puts the text's middle at y */
    float middle(float y) { Paint.FontMetrics m = text.getFontMetrics(); return y - (m.ascent + m.descent) / 2; }

    /* what a row, a choice or a card is drawn on; the shift down its content takes while pressed. Craft: paper over its
     * shadow, sinking as it's pressed. Flat: a quiet panel in a hairline, a shade lighter while pressed. */
    private float card(Canvas c, RectF r, boolean pressed, int color, boolean edge) {
        fill.setStyle(Paint.Style.FILL);
        if (FLAT) {
            fill.setColor(pressed ? mix(color, OFF, .55f) : color); c.drawRoundRect(r, 14 * dp, 14 * dp, fill);
            if (edge) { line.setPathEffect(null); line.setColor(PAPER_EDGE); line.setAlpha(255); line.setStrokeWidth(1 * dp); c.drawRoundRect(r.left + .5f * dp, r.top + .5f * dp, r.right - .5f * dp, r.bottom - .5f * dp, 14 * dp, 14 * dp, line); }
            return 0;
        }
        if (POP) {
            float d = pressed ? 4 * dp : 0;
            hard(c, new RectF(r.left, r.top + d, r.right, r.bottom + d), 14 * dp, color, !pressed, 2.4f * dp);
            return d;
        }
        float d = pressed ? 2 * dp : 0;
        if (!pressed) { fill.setColor(0x44000000); c.drawRoundRect(r.left + 2 * dp, r.top + 4 * dp, r.right + 2 * dp, r.bottom + 4 * dp, 10 * dp, 10 * dp, fill); }
        fill.setColor(color); c.drawRoundRect(r.left, r.top + d, r.right, r.bottom + d, 10 * dp, 10 * dp, fill);
        return d;
    }

    /* a row's panel with nothing on it yet (the colour page's swatches and bars go on it) */
    void panel(Canvas c, RectF r) { card(c, r, false, PAPER, true); }

    /* one of a list's choices: a label, the accent when it's the one chosen */
    void pick(Canvas c, RectF r, boolean pressed, boolean on, String s) {
        float d = card(c, r, pressed && !on, on ? ACCENT : PAPER, !on);
        RectF b = new RectF(r.left, r.top + d, r.right, r.bottom + d);
        if (on && !FLAT && !POP) stitchThin(c, new RectF(b.left + 5 * dp, b.top + 5 * dp, b.right - 5 * dp, b.bottom - 5 * dp));
        text.setTextAlign(Paint.Align.CENTER); text.setColor(on ? ON_ACCENT : INK); fit(s, 18 * dp, r.width() - 24 * dp); c.drawText(s, b.centerX(), middle(b.centerY()), text);
    }
    private void stitchThin(Canvas c, RectF r) {
        line.setColor(THREAD); line.setAlpha(200); line.setStrokeWidth(1.8f * dp); line.setPathEffect(new DashPathEffect(new float[] {7 * dp, 6 * dp}, 0));
        c.drawRoundRect(r, 7 * dp, 7 * dp, line); line.setPathEffect(null); line.setAlpha(255);
    }

    /* the themes' swatches on their row: where the i-th of three is, and how big */
    static final float SWATCH = 12.5f, SWATCH_GAP = 15;   /* (radius and the room between two, dp) */
    float swatchX(RectF r, int i) { return r.right - (16 + SWATCH + 4) * dp - (2 - i) * (2 * SWATCH + SWATCH_GAP) * dp; }

    /* a settings row: its name and what it does on the left, its state on the right -- a switch (on 0 or 1), a value, or
     * the themes' three swatches with the chosen one ringed (swatch 0-2) */
    void row(Canvas c, RectF r, boolean pressed, String title, String note, String value, int on, int swatch) {
        float d = card(c, r, pressed, PAPER, true), x = r.left + 16 * dp, y = r.centerY() + d;
        RectF b = new RectF(r.left, r.top + d, r.right, r.bottom + d);
        text.setTextAlign(Paint.Align.LEFT); float room = b.right - 24 * dp - x;   /* (what the state leaves; a longer language's words shrink to it) */
        if (swatch >= 0) room = swatchX(b, 0) - (SWATCH + 14) * dp - x;
        else if (on >= 0) room -= 50 * dp; else { text.setTextSize(15 * dp); room -= Math.max(50 * dp, text.measureText(value) + 24 * dp); }
        text.setColor(INK); fit(title, 17 * dp, room); c.drawText(title, x, y - 2 * dp, text);
        if (FLAT) text.setColor(LABEL); else text.setAlpha(170);
        fit(note, 12.5f * dp, room); c.drawText(note, x, y + 16 * dp, text); text.setAlpha(255);
        fill.setStyle(Paint.Style.FILL);
        if (swatch >= 0) {
            for (int i = 0; i < 3; i++) {
                float sx = swatchX(b, i), sr = SWATCH * dp;
                if (i == 0) {   /* Automatic: the colours a level may give it */
                    fill.setColor(0xFF000000); fill.setShader(new SweepGradient(sx, y, new int[] {0xFF3F95A6, 0xFF7BB661, 0xFFE9B44C, 0xFFE8553A, 0xFF8A62C9, 0xFF3F95A6}, null));
                    c.drawCircle(sx, y, sr, fill); fill.setShader(null);
                } else {
                    fill.setColor(i == 1 ? 0xFF000000 : 0xFFFFFFFF); c.drawCircle(sx, y, sr, fill);
                    line.setPathEffect(null); line.setColor(i == 1 ? 0xFF4A4A52 : 0xFFC4C4CC); line.setAlpha(255); line.setStrokeWidth(1.2f * dp); c.drawCircle(sx, y, sr - .6f * dp, line);
                }
                if (i == swatch) { line.setPathEffect(null); line.setColor(INK); line.setAlpha(255); line.setStrokeWidth(1.8f * dp); c.drawCircle(sx, y, sr + 3.6f * dp, line); }
            }
        } else if (on >= 0) {
            float w = 46 * dp, h = 26 * dp, l = b.right - 16 * dp - w, t = y - h / 2;
            fill.setColor(on == 1 ? ACCENT : OFF); c.drawRoundRect(l, t, l + w, t + h, h / 2, h / 2, fill);
            if (POP) { line.setPathEffect(null); line.setColor(INK); line.setAlpha(255); line.setStrokeWidth(2.2f * dp); c.drawRoundRect(l, t, l + w, t + h, h / 2, h / 2, line); }
            fill.setColor(POP ? PAPER : on == 1 ? ON_ACCENT : FLAT ? THREAD : 0xFFFFFFFF); c.drawCircle(on == 1 ? l + w - h / 2 : l + h / 2, y, h / 2 - 3 * dp, fill);
            if (POP) c.drawCircle(on == 1 ? l + w - h / 2 : l + h / 2, y, h / 2 - 3 * dp, line);
        } else {
            text.setTextAlign(Paint.Align.CENTER); text.setTextSize(15 * dp);
            float w = Math.max(50 * dp, text.measureText(value) + 24 * dp), h = 30 * dp, l = b.right - 16 * dp - w, t = y - h / 2;
            fill.setColor(dim ? mix(PAPER, OFF, .5f) : FLAT ? OFF : ACCENT); c.drawRoundRect(l, t, l + w, t + h, h / 2, h / 2, fill);
            if (POP && !dim) { line.setPathEffect(null); line.setColor(INK); line.setAlpha(255); line.setStrokeWidth(2.2f * dp); c.drawRoundRect(l, t, l + w, t + h, h / 2, h / 2, line); }
            text.setColor(dim ? LABEL : FLAT ? INK : ON_ACCENT); if (dim) text.setAlpha(140); c.drawText(value, l + w / 2, middle(y), text); text.setAlpha(255);
        }
        text.setTextAlign(Paint.Align.CENTER);
    }

    boolean dim;   /* row(): its button drawn as not available yet (a reason in its note) */

    /* steps: a panel with a title and numbered lines, each wrapped to the panel's width (all of it smaller when it won't fit) */
    void steps(Canvas c, RectF r, String title, String[] lines) {
        card(c, r, false, PAPER, true);
        float size = 14 * dp, pad = 16 * dp, w = r.width() - 2 * pad;
        java.util.ArrayList<String> out = new java.util.ArrayList<>(); java.util.ArrayList<Boolean> first = new java.util.ArrayList<>();
        for (int tries = 0; tries < 6; tries++) {
            out.clear(); first.clear(); text.setTextSize(size);
            for (int i = 0; i < lines.length; i++) {
                String rest = (i + 1) + ".  " + lines[i]; boolean f = true;
                while (!rest.isEmpty()) {
                    int n = text.breakText(rest, true, f ? w : w - 18 * dp, null);
                    if (n < rest.length()) { int sp = rest.lastIndexOf(' ', n); if (sp > 0) n = sp; }
                    out.add(rest.substring(0, n).trim()); first.add(f); rest = rest.substring(n).trim(); f = false;
                }
            }
            if (24 * dp + size * 1.9f + out.size() * size * 1.38f <= r.height() - 8 * dp) break;
            size *= .92f;
        }
        text.setTextAlign(Paint.Align.LEFT); text.setColor(INK); text.setTextSize(size * 1.15f);
        float y = r.top + pad + size * 1.1f; c.drawText(title, r.left + pad, y, text); y += size * 1.75f;
        text.setTextSize(size); if (FLAT) text.setColor(LABEL); else text.setAlpha(190);
        for (int i = 0; i < out.size(); i++) { c.drawText(out.get(i), r.left + pad + (first.get(i) ? 0 : 18 * dp), y, text); y += size * 1.38f; }
        text.setAlpha(255); text.setTextAlign(Paint.Align.CENTER);
    }

    /* a help card: a panel like a row, a badge on the left (what to press) and its name and two lines of what it does.
     * kind: 0 a button's name (label), 1 a piece of the touch pad with a finger on it, 2 two buttons pressed together (label, label2),
     * 3 two held together to shake (label, label2) */
    void helpCard(Canvas c, RectF r, int kind, String label, String label2, String title, String a, String b) {
        final float u = dp * Math.min(1f, r.height() / (66 * dp));   /* (a short card: all of it a little smaller, nothing cut) */
        card(c, r, false, PAPER, true);
        final int hi = FLAT ? OFF : ACCENT, hiDark = FLAT ? OFF : ACCENT_DARK, mark = FLAT ? LABEL : ACCENT;
        float col = 96 * dp, bx = r.left + 12 * dp + col / 2, by = r.centerY();
        fill.setStyle(Paint.Style.FILL);
        if (kind == 1) {   /* a piece of the pad, with a finger's touch on it */
            RectF f = new RectF(bx - 34 * u, by - 22 * u, bx + 34 * u, by + 22 * u);
            if (!FLAT) { fill.setColor(hiDark); c.drawRoundRect(f.left, f.top + 2 * dp, f.right, f.bottom + 2 * dp, 9 * u, 9 * u, fill); }
            fill.setColor(hi); c.drawRoundRect(f, 9 * u, 9 * u, fill);
            final int s0 = SYM, s1 = SYM_SHADOW; SYM = FLAT ? LABEL : 0xFFFFFFFF; SYM_SHADOW = hiDark;
            symbols(c, new RectF(f.left + 4 * u, f.top + 4 * u, f.right - 4 * u, f.bottom - 4 * u), 12 * u, 2.6f * u, 0.9f * u);
            SYM = s0; SYM_SHADOW = s1;
            fill.setColor(FLAT ? (INK & 0x00FFFFFF) | 0x33000000 : 0x55FFFFFF); c.drawCircle(bx + 6 * u, by, 11 * u, fill);
            line.setPathEffect(null); line.setColor(FLAT ? INK : 0xFFFFFFFF); line.setAlpha(255); line.setStrokeWidth((FLAT ? 1.6f : 2.2f) * dp); c.drawCircle(bx + 6 * u, by, 11 * u, line);
        } else if (kind == 2) {
            pill(c, bx, by - 13 * u, 84 * dp, 22 * u, label, 11 * u);
            pill(c, bx, by + 13 * u, 84 * dp, 22 * u, label2, 11 * u);
        } else if (kind == 3) {   /* two buttons side by side, and the Vita shaking above them */
            pill(c, bx - 23 * dp, by + 9 * u, 40 * dp, 26 * u, label, 13 * u);
            pill(c, bx + 23 * dp, by + 9 * u, 40 * dp, 26 * u, label2, 13 * u);
            line.setPathEffect(null); line.setColor(mark); line.setAlpha(255); line.setStrokeWidth((FLAT ? 2 : 2.5f) * dp); line.setStrokeCap(Paint.Cap.ROUND);
            for (int i = -1; i <= 1; i += 2) {
                float cx = bx + i * 30 * dp, cy = by - 15 * u;
                c.drawLine(cx - 4 * dp * i, cy - 7 * u, cx, cy, line); c.drawLine(cx, cy, cx - 4 * dp * i, cy + 7 * u, line);
            }
            line.setStrokeCap(Paint.Cap.BUTT);
            fill.setColor(mark); RectF v = new RectF(bx - 17 * dp, by - 23 * u, bx + 17 * dp, by - 7 * u); c.drawRoundRect(v, 8 * u, 8 * u, fill);
            fill.setColor(PAPER); c.drawRoundRect(new RectF(v.left + 8 * dp, v.top + 3 * u, v.right - 8 * dp, v.bottom - 3 * u), 2 * dp, 2 * dp, fill);
        } else pill(c, bx, by, 66 * dp, 40 * u, label, 20 * u);
        float x = r.left + 12 * dp + col + 10 * dp, room = r.right - 14 * dp - x, top = r.centerY() - 30 * u;
        text.setTextAlign(Paint.Align.LEFT); text.setColor(INK);
        fit(title, 17 * u, room); c.drawText(title, x, top + 20 * u, text);
        fit(a, 13 * u, room); float sa = text.getTextSize(); fit(b, 13 * u, room); text.setTextSize(Math.min(sa, text.getTextSize()));   /* (both lines the same size) */
        if (FLAT) text.setColor(LABEL); else text.setAlpha(185);
        c.drawText(a, x, top + 39 * u, text); c.drawText(b, x, top + 56 * u, text); text.setAlpha(255);
        text.setTextAlign(Paint.Align.CENTER);
    }
    /* a button's name, as the controller has it */
    private void pill(Canvas c, float cx, float cy, float w, float h, String s, float size) {
        RectF p = new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        fill.setStyle(Paint.Style.FILL);
        if (!FLAT) { fill.setColor(ACCENT_DARK); c.drawRoundRect(p.left + 1 * dp, p.top + 3 * dp, p.right + 1 * dp, p.bottom + 3 * dp, h / 2, h / 2, fill); }
        fill.setColor(FLAT ? OFF : ACCENT); c.drawRoundRect(p, h / 2, h / 2, fill);
        text.setTextAlign(Paint.Align.CENTER); text.setColor(FLAT ? INK : ON_ACCENT); fit(s, size, w - 14 * dp);
        c.drawText(s, cx, middle(cy), text);
    }
}
