package org.projectnativ.thor;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/* The Community's levels on this Thor, as the game's server stand-in keeps them (packs/PCSF00021/server.c), in the save's
 * folder: savedata0/.community/slots/<id>.xml (a level as the game published it: its name, its author, the hashes of
 * everything it is made of) and savedata0/.community/r/<sha1> (those pieces, each named by its own SHA-1).
 *
 * A level travels as a .zip: slot.xml and r/<sha1> for each piece the level lists. Exported into a file the player picks
 * (the system's "save as": Downloads, a memory card, Drive); imported from one, each piece checked against its name and
 * the level given the next free number here. */
final class Community {
    static final class Level { int id; String name = "", author = "", root = ""; long time; File xml; }

    static File root(android.content.Context c) { return new File(c.getFilesDir(), "fs/savedata0/.community"); }
    private static File slots(android.content.Context c) { return new File(root(c), "slots"); }
    private static File res(android.content.Context c) { return new File(root(c), "r"); }

    /* the levels here, the newest first */
    static List<Level> list(android.content.Context c) {
        List<Level> out = new ArrayList<>();
        File[] fs = slots(c).listFiles(); if (fs == null) return out;
        for (File f : fs) {
            String n = f.getName(); if (!n.endsWith(".xml")) continue;
            try {
                Level l = new Level(); l.id = Integer.parseInt(n.substring(0, n.length() - 4)); l.xml = f;
                String x = read(f);
                l.name = unescape(tag(x, "name")); l.author = unescape(tag(x, "npHandle")); l.root = tag(x, "rootLevel");
                try { l.time = Long.parseLong(tag(x, "firstPublished")); } catch (NumberFormatException e) { l.time = f.lastModified(); }
                out.add(l);
            } catch (Exception ignored) {}
        }
        Collections.sort(out, (a, b) -> Long.compare(b.time, a.time));
        return out;
    }

    /* every piece the level names: its root, its icon, and its resources */
    private static List<String> pieces(String x) {
        LinkedHashSet<String> s = new LinkedHashSet<>();
        for (String t : new String[] {"rootLevel", "icon", "resource"}) {
            Matcher m = Pattern.compile("<" + t + "(?:\\s[^>]*)?>\\s*([0-9a-fA-F]{40})\\s*</" + t + ">").matcher(x);
            while (m.find()) s.add(m.group(1).toLowerCase(java.util.Locale.ROOT));
        }
        return new ArrayList<>(s);
    }

    /* the pieces and everything they use in turn: a binary resource ("LVLb", "PLNb"...: the type, then 'b' or 'e') from
     * revision 0x109 on keeps the table of what it uses at the offset in its bytes 8-11 -- a count, then per entry a flags
     * byte (2: a GUID follows, 4 bytes, the game's own data; 1: a SHA-1 follows, 20 bytes) and a 4-byte type, all big-endian */
    private static List<String> closure(android.content.Context c, List<String> start) {
        LinkedHashSet<String> seen = new LinkedHashSet<>(start); java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>(start);
        while (!todo.isEmpty()) {
            File f = new File(res(c), todo.poll()); if (!f.isFile() || f.length() < 12) continue;
            try {
                byte[] b = readAll(new FileInputStream(f));
                if (b[3] != 'b' && b[3] != 'e') continue;
                java.nio.ByteBuffer bb = java.nio.ByteBuffer.wrap(b);   /* (big-endian) */
                if ((bb.getInt(4) & 0xffffffffL) < 0x109) continue;
                int at = bb.getInt(8); if (at <= 0 || at + 4 > b.length) continue;
                int n = bb.getInt(at); at += 4;
                for (int i = 0; i < n && at < b.length; i++) {
                    int flags = b[at++] & 0xff;
                    if ((flags & 2) != 0) at += 4;
                    if ((flags & 1) != 0) {
                        if (at + 20 > b.length) break;
                        StringBuilder h = new StringBuilder(); for (int k = 0; k < 20; k++) h.append(String.format("%02x", b[at + k])); at += 20;
                        if (seen.add(h.toString())) todo.add(h.toString());
                    }
                    at += 4;
                }
            } catch (Exception ignored) {}
        }
        return new ArrayList<>(seen);
    }

    static void export(android.content.Context c, Level l, OutputStream to) throws IOException {
        String x = read(l.xml);
        try (ZipOutputStream z = new ZipOutputStream(to)) {
            z.putNextEntry(new ZipEntry("slot.xml")); z.write(x.getBytes(StandardCharsets.UTF_8)); z.closeEntry();
            for (String h : closure(c, pieces(x))) {
                File f = new File(res(c), h); if (!f.isFile()) continue;   /* (a piece of the game's own: every copy has it) */
                z.putNextEntry(new ZipEntry("r/" + h));
                try (InputStream in = new FileInputStream(f)) { copy(in, z); }
                z.closeEntry();
            }
        }
    }

    /* the level in the file, here: its name, or null if the file isn't one */
    static String importFrom(android.content.Context c, InputStream from) throws IOException {
        File r = res(c), s = slots(c); r.mkdirs(); s.mkdirs();
        String x = null;
        try (ZipInputStream z = new ZipInputStream(from)) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String n = e.getName();
                if (n.equals("slot.xml")) { x = new String(readAll(z), StandardCharsets.UTF_8); continue; }
                if (!n.startsWith("r/") || !n.substring(2).matches("[0-9a-fA-F]{40}")) continue;
                byte[] b = readAll(z); String h = n.substring(2).toLowerCase(java.util.Locale.ROOT);
                if (!h.equals(sha1(b))) continue;   /* (a damaged piece: left out, the level says what's missing) */
                File f = new File(r, h); if (f.isFile()) continue;
                File t = new File(r, h + ".part");
                try (OutputStream o = new FileOutputStream(t)) { o.write(b); }
                if (!t.renameTo(f)) t.delete();
            }
        }
        if (x == null || tag(x, "rootLevel").isEmpty()) return null;
        int id = 1; for (Level l : list(c)) id = Math.max(id, l.id + 1);
        x = x.replaceFirst("<id>\\s*\\d+\\s*</id>", "<id>" + id + "</id>");
        File f = new File(s, id + ".xml"), t = new File(s, id + ".part");
        try (OutputStream o = new FileOutputStream(t)) { o.write(x.getBytes(StandardCharsets.UTF_8)); }
        if (!t.renameTo(f)) { t.delete(); return null; }
        return unescape(tag(x, "name"));
    }

    static boolean remove(Level l) { return l.xml.delete(); }   /* (its pieces stay: another level may share them) */

    /* ---- */
    private static String tag(String x, String t) {
        Matcher m = Pattern.compile("<" + t + "(?:\\s[^>]*)?>([^<]*)</" + t + ">").matcher(x);
        return m.find() ? m.group(1).trim() : "";
    }
    private static String unescape(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
    }
    private static String read(File f) throws IOException { try (InputStream in = new FileInputStream(f)) { return new String(readAll(in), StandardCharsets.UTF_8); } }
    private static byte[] readAll(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); copy(in, o); return o.toByteArray();
    }
    private static void copy(InputStream in, OutputStream o) throws IOException { byte[] b = new byte[65536]; for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n); }
    private static String sha1(byte[] b) {
        try { byte[] d = MessageDigest.getInstance("SHA-1").digest(b); StringBuilder s = new StringBuilder(); for (byte x : d) s.append(String.format("%02x", x)); return s.toString(); }
        catch (Exception e) { return ""; }
    }
}
