package org.projectnativ.thor;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.Random;

/* The bottom screen's handmade look, drawn rather than loaded: cardboard, felt, running stitches, sewing buttons and paper
 * tags. Every texture is seeded, so the screen looks the same each time it is drawn. */
final class Craft {
    static final int CARDBOARD = 0xFFC9A77A, CARDBOARD_DARK = 0xFFB08B5C, CARDBOARD_FLECK = 0xFFA27D50;
    static final int FELT = 0xFF2F7D8C, FELT_LIGHT = 0xFF3F95A6, FELT_DARK = 0xFF256876;
    static final int THREAD = 0xFFF3E6CF, PAPER = 0xFFF3E6CF, PAPER_EDGE = 0xFF7A5A3A, INK = 0xFF4A3320;
    static final int RED = 0xFFE8553A, RED_DARK = 0xFFB83E27, SUN = 0xFFFFE08A;

    final float dp;
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Typeface hand = Typeface.create("casual", Typeface.BOLD);

    Craft(float dp) {
        this.dp = dp;
        line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
        text.setTypeface(hand); text.setTextAlign(Paint.Align.CENTER);
    }

    void cardboard(Canvas c, float w, float h) {
        c.drawColor(CARDBOARD);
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

    /* a felt patch: its colour, a nap of short curved fibres, and a running stitch just inside the edge */
    void felt(Canvas c, RectF r, float radius) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(FELT_DARK); c.drawRoundRect(r.left + 2 * dp, r.top + 4 * dp, r.right + 2 * dp, r.bottom + 4 * dp, radius, radius, fill);   /* its thickness on the board */
        fill.setColor(FELT); c.drawRoundRect(r, radius, radius, fill);
        Random rnd = new Random(11);
        line.setPathEffect(null); line.setStrokeWidth(1.3f * dp);
        Path p = new Path();
        c.save(); Path clip = new Path(); clip.addRoundRect(r, radius, radius, Path.Direction.CW); c.clipPath(clip);
        for (int i = 0; i < 900; i++) {
            float x = r.left + rnd.nextFloat() * r.width(), y = r.top + rnd.nextFloat() * r.height(), l = (4 + rnd.nextFloat() * 9) * dp, a = rnd.nextFloat() * 6.283f;
            p.reset(); p.moveTo(x, y); p.quadTo(x + (float) Math.cos(a + .6f) * l * .6f, y + (float) Math.sin(a + .6f) * l * .6f, x + (float) Math.cos(a) * l, y + (float) Math.sin(a) * l);
            line.setColor(rnd.nextInt(3) == 0 ? FELT_DARK : FELT_LIGHT); line.setAlpha(70 + rnd.nextInt(90)); c.drawPath(p, line);
        }
        c.restore(); line.setAlpha(255);
        float in = 14 * dp;
        stitch(c, new RectF(r.left + in, r.top + in, r.right - in, r.bottom - in), radius - in * .6f, THREAD);
    }

    void stitch(Canvas c, RectF r, float radius, int color) {
        line.setColor(color); line.setStrokeWidth(3.2f * dp); line.setPathEffect(new DashPathEffect(new float[] {11 * dp, 8 * dp}, 0));
        c.drawRoundRect(r, radius, radius, line);
        line.setPathEffect(null);
    }

    /* the settings button: a red felt button with a stitched rim and a cog on it, or a back arrow while the settings are open */
    void button(Canvas c, float cx, float cy, float rad, boolean pressed, boolean open) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(RED_DARK); c.drawCircle(cx + 2 * dp, cy + (pressed ? 1 : 4) * dp, rad, fill);
        float y = cy + (pressed ? 3 * dp : 0);
        fill.setColor(RED); c.drawCircle(cx, y, rad, fill);
        line.setColor(THREAD); line.setAlpha(170); line.setStrokeWidth(1.8f * dp); line.setPathEffect(new DashPathEffect(new float[] {5 * dp, 4 * dp}, 0));
        c.drawCircle(cx, y, rad * .86f, line); line.setPathEffect(null); line.setAlpha(255);
        fill.setColor(THREAD);
        if (open) {   /* the arrow back to the game */
            float a = rad * .34f; line.setColor(THREAD); line.setStrokeWidth(rad * .17f);
            c.drawLine(cx + a * 1.15f, y, cx - a * 1.15f, y, line); c.drawLine(cx - a * 1.15f, y, cx - a * .1f, y - a, line); c.drawLine(cx - a * 1.15f, y, cx - a * .1f, y + a, line);
            return;
        }
        Path g = new Path(); float ro = rad * .56f, ri = rad * .42f;   /* eight teeth */
        for (int i = 0; i < 8; i++) for (int k = 0; k < 4; k++) {
            double ang = Math.toRadians(i * 45 + new double[] {-13, -8.5, 8.5, 13}[k]); float r = k == 1 || k == 2 ? ro : ri;
            float px = cx + (float) Math.cos(ang) * r, py = y + (float) Math.sin(ang) * r;
            if (i == 0 && k == 0) g.moveTo(px, py); else g.lineTo(px, py);
        }
        g.close(); c.drawPath(g, fill);
        fill.setColor(RED); c.drawCircle(cx, y, rad * .19f, fill);
    }

    /* a paper tag, a little crooked, with its words */
    void tag(Canvas c, float cx, float cy, float w, float h, float deg, int paper, int ink, String title, String value) {
        c.save(); c.rotate(deg, cx, cy);
        RectF r = new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        fill.setStyle(Paint.Style.FILL);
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

    /* the text's size: that one, or what makes the words fit the room */
    /* a language's letters: the hand has no Cyrillic nor all of Polish, and a word of both looks broken */
    void letters(int lang) { text.setTypeface(Lang.KEYS[lang].equals("russian") || Lang.KEYS[lang].equals("polish") ? Typeface.DEFAULT_BOLD : hand); }
    void fit(String s, float size, float room) {
        text.setTextSize(size); float w = text.measureText(s); if (w > room && w > 0) text.setTextSize(size * Math.max(.5f, room / w));
    }

    /* one of a list's choices: a paper label, felt when it's the one chosen */
    void pick(Canvas c, RectF r, boolean pressed, boolean on, String s) {
        float d = pressed ? 2 * dp : 0; RectF b = new RectF(r.left, r.top + d, r.right, r.bottom + d);
        fill.setStyle(Paint.Style.FILL);
        if (!pressed) { fill.setColor(0x44000000); c.drawRoundRect(r.left + 2 * dp, r.top + 4 * dp, r.right + 2 * dp, r.bottom + 4 * dp, 10 * dp, 10 * dp, fill); }
        fill.setColor(on ? FELT : PAPER); c.drawRoundRect(b, 10 * dp, 10 * dp, fill);
        if (on) stitchThin(c, new RectF(b.left + 5 * dp, b.top + 5 * dp, b.right - 5 * dp, b.bottom - 5 * dp));
        text.setTextAlign(Paint.Align.CENTER); text.setColor(on ? 0xFFFFFFFF : INK); fit(s, 18 * dp, r.width() - 24 * dp); c.drawText(s, b.centerX(), b.centerY() + 6 * dp, text);
    }
    private void stitchThin(Canvas c, RectF r) {
        line.setColor(THREAD); line.setAlpha(200); line.setStrokeWidth(1.8f * dp); line.setPathEffect(new DashPathEffect(new float[] {7 * dp, 6 * dp}, 0));
        c.drawRoundRect(r, 7 * dp, 7 * dp, line); line.setPathEffect(null); line.setAlpha(255);
    }

    /* a settings row: paper, its name and what it does on the left, its state on the right (a switch, or a value) */
    void row(Canvas c, RectF r, boolean pressed, String title, String note, String value, int on) {
        float d = pressed ? 2 * dp : 0, x = r.left + 16 * dp, y = r.centerY() + d;
        RectF b = new RectF(r.left, r.top + d, r.right, r.bottom + d);
        fill.setStyle(Paint.Style.FILL);
        if (!pressed) { fill.setColor(0x44000000); c.drawRoundRect(r.left + 2 * dp, r.top + 4 * dp, r.right + 2 * dp, r.bottom + 4 * dp, 10 * dp, 10 * dp, fill); }
        fill.setColor(PAPER); c.drawRoundRect(b, 10 * dp, 10 * dp, fill);
        text.setTextAlign(Paint.Align.LEFT); text.setColor(INK); float room = b.right - 24 * dp - x;   /* (what the switch or the value leaves; a longer language's words shrink to it) */
        if (on >= 0) room -= 50 * dp; else { text.setTextSize(16 * dp); room -= Math.max(50 * dp, text.measureText(value) + 22 * dp); }
        fit(title, 17 * dp, room); c.drawText(title, x, y - 2 * dp, text);
        text.setAlpha(170); fit(note, 12 * dp, room); c.drawText(note, x, y + 16 * dp, text); text.setAlpha(255);
        if (on >= 0) {
            float w = 50 * dp, h = 27 * dp, l = b.right - 14 * dp - w, t = y - h / 2;
            fill.setColor(on == 1 ? FELT : 0xFFCDBB9C); c.drawRoundRect(l, t, l + w, t + h, h / 2, h / 2, fill);
            fill.setColor(0xFFFFFFFF); c.drawCircle(on == 1 ? l + w - h / 2 : l + h / 2, y, h / 2 - 3 * dp, fill);
        } else {
            text.setTextAlign(Paint.Align.CENTER); text.setTextSize(16 * dp);
            float w = Math.max(50 * dp, text.measureText(value) + 22 * dp), h = 32 * dp, l = b.right - 14 * dp - w, t = y - h / 2;
            fill.setColor(FELT); c.drawRoundRect(l, t, l + w, t + h, h / 2, h / 2, fill);
            text.setColor(0xFFFFFFFF); c.drawText(value, l + w / 2, y + 6 * dp, text);
        }
        text.setTextAlign(Paint.Align.CENTER);
    }

    /* the mark of a finger on the pad: a stitched ring turning while it's held */
    void touchRing(Canvas c, float x, float y, float turn, float scale) {
        float rad = 34 * dp * scale;
        fill.setStyle(Paint.Style.FILL); fill.setColor(0x26FFFFFF); c.drawCircle(x, y, rad, fill);
        c.save(); c.rotate(turn, x, y);
        line.setColor(THREAD); line.setStrokeWidth(4.5f * dp); line.setPathEffect(new DashPathEffect(new float[] {12 * dp, 9 * dp}, 0));
        c.drawCircle(x, y, rad, line); line.setPathEffect(null);
        c.restore();
        fill.setColor(THREAD); c.drawCircle(x, y, 4 * dp, fill);
    }

    /* the ring a touch leaves as it lands: t 0-1 */
    void ripple(Canvas c, float x, float y, float t) {
        line.setPathEffect(null); line.setColor(THREAD); line.setAlpha((int) (200 * (1 - t))); line.setStrokeWidth(3 * dp * (1 - t) + 1);
        c.drawCircle(x, y, (20 + 70 * t) * dp, line); line.setAlpha(255);
    }
}
