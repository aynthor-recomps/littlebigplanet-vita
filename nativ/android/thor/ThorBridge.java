package org.projectnativ.thor;

/* The runtime's side of the AYN Thor layer (runtime/platform/thor_bridge.c, in libmain). */
public final class ThorBridge {
    private ThorBridge() {}
    /* a finger on the felt pad: the Vita's rear panel, x and y 0-1 across it */
    public static native void rearTouch(int id, float x, float y, boolean down);
    public static native int getInt(String key, int def);
    public static native void setInt(String key, int value);
    public static native String getString(String key, String def);
    public static native void setString(String key, String value);
    public static native float getFloat(String key, float def);
    public static native void setFloat(String key, float value);
    public static native void setRenderScale(int n);
    public static native int renderScale();
    public static native void setFps(boolean on);
    public static native boolean fps();
    public static native void setAway(boolean on);   /* the app is off the screen */
    public static void away(boolean on) { if (ready()) setAway(on); }
    public static native int menu();   /* how many times Select + Start asked for the settings */
    public static native void motion(boolean gyro, float x, float y, float z, long ns);   /* (ThorMotion) */
    public static native void setPaused(boolean on);
    public static native int place();   /* where the player is: 0 a level, 1 the Pod, 2 the Pod's computer (planets, menus), 3 loading */
    /* the top screen's surface (NativActivity): Adaptive reads its colours */
    public static volatile android.view.SurfaceView top;
    public static native void trigger(int k, float v);
    /* the game's text-input dialog, typed on the bottom screen's keyboard: null while none is up, else
     * "seq\ttype\tmaxlen\tmultiline\tpassword\ttitle\ttext"; the text as it is typed; then OK (with it) or cancel */
    public static native String ime();
    public static native void imeText(int seq, String text);
    public static native void imeAnswer(int seq, boolean ok, String text);   /* L2 (0), R2 (1): 0-1, as the app reads them (NativActivity) */

    /* the calls before libmain is loaded (or on a build without it) do nothing rather than crash the app */
    static boolean ready() {
        try { getInt("thor_l2_rear", 1); return true; } catch (UnsatisfiedLinkError e) { return false; }
    }
}
