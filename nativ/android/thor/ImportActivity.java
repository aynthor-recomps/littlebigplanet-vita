package org.projectnativ.thor;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.os.StatFs;
import android.provider.DocumentsContract;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/* The app's first screen. The game's files are the player's own (decrypted on their computer: android/export-game.py) and
 * are not in the APK; this checks they are where the game reads them (files/fs/app0) against the APK's own list
 * (assets/game_files.txt, every file and its size, the update included) and, if not, has the player pick the folder they
 * copied to the handheld, checks it the same way and copies it in. The game starts only from a complete copy.
 *
 * The published app has no list and nothing of the game (assets/game_files.txt says "pack"): the list and the game's code
 * come with the folder the converter makes (code/files.txt); or the player picks the folder with their own .pkg files, and
 * the app converts them here (Convert.java). */
public class ImportActivity extends Activity {
    private static final String TAG = "Thor";
    private static final int PICK = 1;
    private final List<String> paths = new ArrayList<>();
    private final List<Long> sizes = new ArrayList<>();
    private long total;
    private Screen screen;

    /* what the screen shows */
    private static volatile int state;   /* 0 ask, 1 copying, 2 problem, 3 done (static: a conversion goes on if Android makes this screen again) */
    private static volatile String line1 = "", line2 = "";
    private static volatile float progress;
    private boolean pack;   /* the published app */
    private static final int ABI = 1;   /* recompiler/gamepack.h */
    private int lang;   /* the words' language, and the game's as it starts: English until another is chosen here */
    private String tr(int what) { return Lang.tr(lang, what); }
    private void nextLang() { lang = (lang + 1) % Lang.NAMES.length; Lang.choose(this, lang); ask(null); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        lang = Lang.chosen(this);
        if (!readList(null)) { play(); return; }   /* (a build without a list: the old way, the game looks for itself) */
        String bad = null;
        if (pack) {
            File list = new File(getFilesDir(), "fs/app0/code/files.txt");
            if (list.isFile()) try (InputStream in = new java.io.FileInputStream(list)) {
                if (!readList(in)) bad = tr(Lang.OLD); else if (complete(new File(getFilesDir(), "fs/app0")) == null) { play(); return; }
            } catch (java.io.IOException e) { Log.e(TAG, "list", e); }
        }
        else if (complete(new File(getFilesDir(), "fs/app0")) == null || complete(external()) == null) { play(); return; }
        screen = new Screen(this);
        setContentView(screen);
        if (state == 1) return;   /* (its conversion is still going) */
        if (pack && Convert.begun(this)) { convert(null, 0); return; }   /* one that was cut short: on from there */
        ask(bad);
    }

    private File external() { File e = getExternalFilesDir(null); return new File(e != null ? e : getFilesDir(), "fs/app0"); }

    private void play() {
        Intent i = new Intent(); i.setClassName(getPackageName(), getPackageName() + ".NativActivity");
        startActivity(i); finish();
    }

    /* the list in (null: the app's own) */
    private boolean readList(InputStream in) {
        paths.clear(); sizes.clear(); total = 0;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in != null ? in : getAssets().open("game_files.txt"), "UTF-8"))) {
            for (String l; (l = r.readLine()) != null; ) {
                if (in == null && l.equals("pack")) return pack = true;
                if (l.startsWith("abi ")) { if (Integer.parseInt(l.substring(4).trim()) != ABI) return false; continue; }
                int sp = l.indexOf(' '); if (sp <= 0) continue;
                long s = Long.parseLong(l.substring(0, sp)); paths.add(l.substring(sp + 1)); sizes.add(s); total += s;
            }
            return !paths.isEmpty();
        } catch (Exception e) { return false; }
    }

    /* null when every listed file is in dir at its size; else what is wrong, in the player's words */
    private String complete(File dir) {
        int missing = 0; String first = null;
        for (int i = 0; i < paths.size(); i++) {
            File f = new File(dir, paths.get(i));
            if (!f.isFile() || f.length() != sizes.get(i)) { missing++; if (first == null) first = paths.get(i); }
        }
        return missing == 0 ? null : explain(missing, first);
    }
    private String explain(int missing, String first) {
        if (first != null && first.startsWith("patch0")) return tr(Lang.NO_UPDATE);
        if (missing == paths.size()) return tr(Lang.NO_GAME);
        return String.format(tr(Lang.MISSING), missing, first);
    }

    private void ask(String problem) {
        state = problem == null ? 0 : 2;
        line1 = problem == null ? tr(Lang.CHOOSE) : problem;
        line2 = problem == null ? tr(Lang.CHOOSE_NOTE) : tr(Lang.AGAIN_NOTE);
        if (screen != null) screen.postInvalidate();
    }

    void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivityForResult(i, PICK); } catch (Exception e) { ask(tr(Lang.NO_PICKER)); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri tree = data.getData();
        state = 1; line1 = tr(Lang.LOOKING); line2 = ""; progress = 0; if (screen != null) screen.postInvalidate();
        new Thread(() -> importFrom(tree), "import").start();
    }

    /* ---- the copy */
    private static final class Doc { final Uri uri; final long size; Doc(Uri u, long s) { uri = u; size = s; } }

    private void list(ContentResolver cr, Uri tree, String docId, String prefix, Map<String, Doc> out, int depth) {
        if (depth > 8) return;
        Uri kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
        try (Cursor c = cr.query(kids, new String[] {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE}, null, null, null)) {
            while (c != null && c.moveToNext()) {
                String id = c.getString(0), name = c.getString(1), mime = c.getString(2);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) list(cr, tree, id, prefix + name + "/", out, depth + 1);
                else out.put(prefix + name, new Doc(DocumentsContract.buildDocumentUriUsingTree(tree, id), c.getLong(3)));
            }
        }
    }

    private void importFrom(Uri tree) {
        ContentResolver cr = getContentResolver();
        try {
            Map<String, Doc> all = new HashMap<>();
            list(cr, tree, DocumentsContract.getTreeDocumentId(tree), "", all, 0);
            /* the game's own folder: the one picked, or the one inside it that holds data.farc */
            String base = null;
            if (pack) {   /* the converted game's folder; or the player's own files, to convert here */
                String mine = null; boolean old = false; Map<String, Uri> own = new java.util.TreeMap<>(); long size = 0; boolean pkg = false;
                for (String k : all.keySet()) {
                    if (k.equals("code/files.txt") || k.endsWith("/code/files.txt")) mine = k;
                    if (k.equals("data.farc") || k.endsWith("/data.farc")) old = true;
                    if (Convert.source(k)) { own.put(k, all.get(k).uri); size += all.get(k).size; pkg |= k.toLowerCase(java.util.Locale.ROOT).endsWith(".pkg"); }
                }
                if (mine != null) { try (InputStream in = cr.openInputStream(all.get(mine).uri)) { if (!readList(in)) { ask(tr(Lang.OLD)); return; } } }
                else if (pkg && Convert.has(this)) { convert(own, size); return; }
                else { ask(tr(old ? Lang.OLD : Lang.NO_GAME)); return; }
            }
            for (String k : all.keySet()) if (k.equals("data.farc") || k.endsWith("/data.farc")) { String b = k.substring(0, k.length() - 9); if (base == null || b.length() < base.length()) base = b; }
            if (base == null) { ask(tr(Lang.NO_GAME)); return; }
            int missing = 0; String first = null;
            for (int i = 0; i < paths.size(); i++) { Doc d = all.get(base + paths.get(i)); if (d == null || d.size != sizes.get(i)) { missing++; if (first == null) first = paths.get(i); } }
            if (missing > 0) { ask(explain(missing, first)); return; }
            File fs = new File(getFilesDir(), "fs"), part = new File(fs, "app0.part"), done = new File(fs, "app0");
            delete(part);
            long free = new StatFs(getFilesDir().getAbsolutePath()).getAvailableBytes() + size(done);
            if (free < total + (64L << 20)) { ask(String.format(tr(Lang.SPACE), total / 1e9, free / 1e9)); return; }
            delete(done); delete(Convert.work(this));
            long copied = 0; byte[] buf = new byte[1 << 20];
            for (int i = 0; i < paths.size(); i++) {
                String p = paths.get(i); File out = new File(part, p); out.getParentFile().mkdirs();
                line1 = tr(Lang.COPYING); line2 = p;
                try (InputStream in = cr.openInputStream(all.get(base + p).uri); OutputStream o = new FileOutputStream(out)) {
                    for (int n; (n = in.read(buf)) > 0; ) { o.write(buf, 0, n); copied += n; progress = (float) copied / total; if (screen != null) screen.postInvalidate(); }
                }
            }
            if (pack) try (InputStream in = cr.openInputStream(all.get(base + "code/files.txt").uri); OutputStream o = new FileOutputStream(new File(part, "code/files.txt"))) {
                for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
            }
            String bad = complete(part);
            if (bad != null) { delete(part); ask(bad); return; }
            if (!part.renameTo(done)) { ask(tr(Lang.NOT_DONE)); return; }
            state = 3; line1 = tr(Lang.READY); line2 = String.format(tr(Lang.FREE_IT), total / 1e9);
            if (screen != null) screen.postInvalidate();
        } catch (Exception e) {
            Log.e(TAG, "import", e);
            ask(tr(Lang.STOPPED) + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
        }
    }

    /* the player's own files (null: copied in already) into the game, here */
    private void convert(Map<String, Uri> own, long size) {
        state = 1; progress = 0; line1 = tr(own != null ? Lang.LOOKING : Lang.S_BUILD); line2 = tr(Lang.KEEP_OPEN);
        final Context c = getApplicationContext(); final int l = lang;
        Convert.Says says = (part, step) -> {
            progress = part; line2 = Lang.tr(l, Lang.KEEP_OPEN);
            line1 = Lang.tr(l, step.equals("copy") ? Lang.COPYING : step.equals("open") ? Lang.S_OPEN : step.equals("read") ? Lang.S_READ : Lang.S_BUILD);
        };
        new Thread(() -> {
            try {
                if (own != null) {
                    long free = new StatFs(getFilesDir().getAbsolutePath()).getAvailableBytes() + size(new File(getFilesDir(), "fs/app0")) + size(Convert.work(c));
                    double need = size / 1e9 + 7;
                    if (free < need * 1e9) { ask(String.format(tr(Lang.SPACE), need, free / 1e9)); return; }
                    Convert.copyIn(c, own, size, says);
                }
                Convert.run(c, says);
                state = 3; line1 = Lang.tr(l, Lang.READY); line2 = "";
            } catch (Convert.Stopped e) {
                ask(e.code.equals("need") ? String.format(tr(Lang.NEED), e.detail) : e.code.equals("space") ? String.format(tr(Lang.SPACE), 7.0, new StatFs(getFilesDir().getAbsolutePath()).getAvailableBytes() / 1e9) : e.code.equals("net") ? tr(Lang.NET) : tr(Lang.FAILED) + e.detail);
            } catch (Exception e) {
                Log.e(TAG, "convert", e); ask(tr(Lang.FAILED) + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
            }
        }, "convert").start();
    }

    private static long size(File f) { if (!f.exists()) return 0; if (f.isFile()) return f.length(); long s = 0; File[] k = f.listFiles(); if (k != null) for (File x : k) s += size(x); return s; }
    static void delete(File f) { File[] k = f.listFiles(); if (k != null) for (File x : k) delete(x); f.delete(); }

    /* ---- the screen: a paper card on the board, as the bottom screen */
    private static final class Screen extends View {
        private final ImportActivity a; private final Craft k; private final RectF btn = new RectF(), world = new RectF();
        Screen(ImportActivity a) { super(a); this.a = a; k = new Craft(a.getResources().getDisplayMetrics().density); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), dp = k.dp;
            k.cardboard(c, w, h); k.letters(a.lang);
            float cw = Math.min(w * .7f, 760 * dp), ch = h * .62f, cx = w / 2, cy = h * .42f;
            RectF r = new RectF(cx - cw / 2, cy - ch / 2, cx + cw / 2, cy + ch / 2);
            k.felt(c, r, 22 * dp);
            k.text.setColor(Craft.THREAD); k.text.setTextSize(30 * dp); k.text.setAlpha(255);
            c.drawText(a.tr(state == 3 ? Lang.ALL_SET : Lang.FILES), cx, r.top + 70 * dp, k.text);
            k.fit(line1, 18 * dp, cw * .9f); c.drawText(line1, cx, r.top + 130 * dp, k.text);
            k.text.setTextSize(14 * dp); k.text.setAlpha(210); c.drawText(ellipsize(line2, cw * .85f), cx, r.top + 162 * dp, k.text); k.text.setAlpha(255);
            world.setEmpty();
            if (state == 1) postInvalidateDelayed(800);   /* (from wherever the work is going on) */
            if (state == 0 || state == 2) {   /* the language, a tap to the next */
                world.set(w - 220 * dp, 16 * dp, w - 24 * dp, 62 * dp);
                k.tag(c, world.centerX(), world.centerY(), world.width(), world.height(), 2, Craft.PAPER, Craft.INK, Lang.NAMES[a.lang], null);
            }
            if (state == 1) {   /* a stitched bar filling with red felt */
                RectF bar = new RectF(r.left + 50 * dp, r.bottom - 96 * dp, r.right - 50 * dp, r.bottom - 62 * dp);
                k.fill.setStyle(Paint.Style.FILL); k.fill.setColor(Craft.FELT_DARK); c.drawRoundRect(bar, 17 * dp, 17 * dp, k.fill);
                k.fill.setColor(Craft.RED); c.drawRoundRect(new RectF(bar.left, bar.top, bar.left + Math.max(bar.height(), bar.width() * progress), bar.bottom), 17 * dp, 17 * dp, k.fill);
                k.stitch(c, bar, 17 * dp, Craft.THREAD);
                k.text.setTextSize(16 * dp); c.drawText(Math.round(progress * 100) + "%", cx, bar.bottom + 26 * dp, k.text);
                btn.setEmpty();
            } else {
                String label = a.tr(state == 3 ? Lang.PLAY : state == 2 ? Lang.CHOOSE_AGAIN : Lang.CHOOSE_FOLDER);
                btn.set(cx - 120 * dp, r.bottom + 30 * dp, cx + 120 * dp, r.bottom + 90 * dp);
                k.tag(c, btn.centerX(), btn.centerY(), btn.width(), btn.height(), 1.5f, Craft.RED, 0xFFFFFFFF, label, null);
            }
        }
        private String ellipsize(String s, float max) {
            if (s == null) return ""; if (k.text.measureText(s) <= max) return s;
            while (s.length() > 4 && k.text.measureText("…" + s) > max) s = s.substring(1);
            return "…" + s;
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP && !world.isEmpty() && world.contains(e.getX(), e.getY())) { a.nextLang(); return true; }
            if (e.getAction() == MotionEvent.ACTION_UP && !btn.isEmpty() && btn.contains(e.getX(), e.getY())) { if (state == 3) a.play(); else a.pick(); }
            return true;
        }
    }

    /* a controller works too: A (or Start) presses the button */
    @Override public boolean onKeyUp(int code, android.view.KeyEvent ev) {
        if (code == android.view.KeyEvent.KEYCODE_BUTTON_A || code == android.view.KeyEvent.KEYCODE_BUTTON_START || code == android.view.KeyEvent.KEYCODE_ENTER) {
            if (state == 3) play(); else if (state != 1) pick();
            return true;
        }
        return super.onKeyUp(code, ev);
    }
}
