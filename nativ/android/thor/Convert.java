package org.projectnativ.thor;

import android.content.Context;
import android.net.Uri;
import android.util.Log;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/* The player's own copy made into the game here, on the handheld: the same converter as on a computer
 * (converter/convert.py, in assets/kit.zip with the tools it runs), with its Python and its compiler among the app's
 * native libraries (the one place Android runs a program from). What it makes goes to files/fs/app0, where the game
 * reads it. Its work is kept until it ends, so one that stopped goes on from there. */
final class Convert {
    private Convert() {}
    private static final String TAG = "Thor";

    static boolean has(Context c) { return new File(c.getApplicationInfo().nativeLibraryDir, "libpy.so").isFile(); }
    /* a player's own file, by its name: the packages, the licence, the firmware */
    static boolean source(String name) {
        String n = name.substring(name.lastIndexOf('/') + 1).toLowerCase(java.util.Locale.ROOT);
        return n.endsWith(".pkg") || n.endsWith(".pup") || n.endsWith(".rif") || n.equals("work.bin");
    }

    static final class Stopped extends Exception { final String code, detail; Stopped(String c, String d) { super(c + " " + d); code = c; detail = d; } }
    interface Says { void at(float part, String step); }

    static File work(Context c) { return new File(c.getFilesDir(), "convert"); }
    /* its files are in: the rest goes on without the player's folder */
    static boolean begun(Context c) { return new File(work(c), "in.done").isFile(); }

    static void copyIn(Context c, Map<String, Uri> files, long total, Says says) throws Exception {
        File in = new File(work(c), "in"); ImportActivity.delete(work(c)); in.mkdirs();
        long done = 0; int k = 0; byte[] b = new byte[1 << 20];
        for (Map.Entry<String, Uri> e : files.entrySet()) {
            String n = e.getKey(); n = n.substring(n.lastIndexOf('/') + 1);
            File d = new File(in, String.valueOf(k++)); d.mkdirs();   /* (two folders may hold files of one name) */
            try (InputStream i = c.getContentResolver().openInputStream(e.getValue()); OutputStream o = new FileOutputStream(new File(d, n))) {
                for (int r; (r = i.read(b)) > 0; ) { o.write(b, 0, r); done += r; if (total > 0) says.at(.05f * done / total, "copy"); }
            }
        }
        new FileOutputStream(new File(work(c), "in.done")).close();
    }

    static void run(Context c, Says says) throws Exception {
        File kit = new File(c.getFilesDir(), "kit"), ready = new File(kit, "ready");
        String version = String.valueOf(c.getPackageManager().getPackageInfo(c.getPackageName(), 0).lastUpdateTime);
        String have = "";
        if (ready.isFile()) try (BufferedReader r = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(ready)))) { have = r.readLine(); }
        if (!version.equals(have)) {
            ImportActivity.delete(kit); unpack(c, kit);
            try (OutputStream o = new FileOutputStream(ready)) { o.write(version.getBytes("UTF-8")); }
        }
        decrypter(kit);
        String bin = c.getApplicationInfo().nativeLibraryDir; File out = new File(c.getFilesDir(), "convert/out");
        ProcessBuilder p = new ProcessBuilder(bin + "/libpy.so", kit + "/converter/convert.py", work(c) + "/in", "--out", out.getPath(), "--work", work(c) + "/work");
        Map<String, String> e = p.environment();
        e.put("LBP_ANDROID", "1"); e.put("LBP_TOOLS", kit + "/tools"); e.put("LBP_ZIG", bin + "/libzig.so"); e.put("LBP_ZIG_LIB", kit + "/zig/lib");
        e.put("LIBCAPSTONE_PATH", bin); e.put("LBP_LIBCRYPTO", bin + "/libcrypto_python.so");
        e.put("PYTHONHOME", kit + "/python"); e.put("LD_LIBRARY_PATH", bin); e.put("HOME", c.getFilesDir().getPath()); e.put("TMPDIR", c.getCacheDir().getPath());
        Process q = p.redirectErrorStream(true).start();
        String code = "failed", detail = "";
        try (BufferedReader r = new BufferedReader(new InputStreamReader(q.getInputStream(), "UTF-8"))) {
            for (String s; (s = r.readLine()) != null; ) {
                Log.i(TAG, "convert: " + s);
                String[] w = s.split(" ", 3);
                if (w[0].equals("@") && w.length == 3) says.at(.05f + .95f * Float.parseFloat(w[1]), w[2]);
                else if (w[0].equals("problem") && w.length >= 2) { code = w[1]; detail = w.length > 2 ? w[2] : ""; }
            }
        }
        int rc = q.waitFor();
        if (rc != 0) {
            if (code.equals("need")) ImportActivity.delete(work(c));   /* (another folder, from the start) */
            if (code.equals("failed") && detail.isEmpty()) code = rc == 137 || rc == 9 ? "memory" : "app";   /* (it said nothing: Android took it away for memory, or it broke) */
            throw new Stopped(code, detail.isEmpty() ? "(" + rc + ")" : detail);
        }
        File fs = new File(c.getFilesDir(), "fs"), app0 = new File(fs, "app0"); fs.mkdirs(); ImportActivity.delete(app0);
        if (!new File(out, "PCSF00021").renameTo(app0)) throw new Stopped("failed", "app0");
        ImportActivity.delete(work(c)); ImportActivity.delete(kit);
    }

    /* Nativ's decrypter, from its own repository (it isn't in this app): convert.py checks and finishes it. The one thing
     * this app ever gets from the internet, and only to convert */
    private static void decrypter(File kit) throws Exception {
        File tools = new File(kit, "tools");
        if (new File(tools, "decrypt/ready").isFile()) return;
        try {
            StringBuilder s = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(new File(tools, "decrypt.json")), "UTF-8"))) { for (String l; (l = r.readLine()) != null; ) s.append(l).append('\n'); }
            org.json.JSONObject j = new org.json.JSONObject(s.toString()); org.json.JSONArray all = j.getJSONArray("files");
            for (int i = 0; i < all.length(); i++) {
                String path = all.getJSONObject(i).getString("path");
                File f = new File(tools, path + ".get"), part = new File(tools, path + ".part"); if (f.isFile()) continue;
                f.getParentFile().mkdirs(); byte[] b = new byte[1 << 16];
                java.net.URLConnection u = new java.net.URL(j.getString("url") + path).openConnection(); u.setConnectTimeout(20000); u.setReadTimeout(30000);
                try (InputStream in = u.getInputStream(); OutputStream o = new FileOutputStream(part)) { for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n); }
                if (!part.renameTo(f)) throw new java.io.IOException(path);
            }
        } catch (java.io.IOException e) { Log.e(TAG, "decrypter", e); throw new Stopped("net", String.valueOf(e.getMessage())); }
    }

    private static void unpack(Context c, File kit) throws Exception {
        String root = kit.getCanonicalPath() + "/"; byte[] b = new byte[1 << 16];
        try (ZipInputStream z = new ZipInputStream(c.getAssets().open("kit.zip"))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                File f = new File(kit, e.getName());
                if (e.isDirectory() || !f.getCanonicalPath().startsWith(root)) continue;
                f.getParentFile().mkdirs();
                try (OutputStream o = new FileOutputStream(f)) { for (int n; (n = z.read(b)) > 0; ) o.write(b, 0, n); }
            }
        }
    }
}
