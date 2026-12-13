package org.projectnativ.thor;

import android.app.Activity;
import android.app.Presentation;
import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Display;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/* The felt pad on the Thor's second screen: an Android Presentation on whichever display isn't the game's. It follows the
 * display going away and coming back (the Thor's lid, a dock), and does nothing on a device with one screen. */
public final class ThorBottom implements DisplayManager.DisplayListener {
    private static final String TAG = "Thor";
    private final Activity activity;
    private final DisplayManager dm;
    private Presentation shown;

    /* the player's own picture for the pad ("pad") or around it ("board"): the system's picker, opened by the game's window
     * (NativActivity); the picture is kept in files/thor_<which>.jpg and the pad told when it has changed */
    public static java.util.function.Consumer<String> pickPicture;
    public static volatile Runnable pictureChanged;
    /* the Community's levels: export one (its number, its name), import one; what came of it ("+name" saved or imported,
     * "!" a file that isn't a level, null a failure) back to the bottom screen */
    public static ExportLevel exportLevel;
    public interface ExportLevel { void accept(int id, String name); }
    public static Runnable importLevel;
    /* the crash report: the game's logs and what Android says ended it, saved into a file the player picks (NativActivity);
     * whether that worked, back to the bottom screen */
    public static Runnable saveReport;
    public static volatile java.util.function.Consumer<Boolean> reportDone;
    public static volatile java.util.function.Consumer<String> levelsChanged;
    public static String exportTo(android.content.Context c, int id, java.io.OutputStream o) throws java.io.IOException {
        try (java.io.OutputStream to = o) { for (Community.Level l : Community.list(c)) if (l.id == id) { Community.export(c, l, to); return "+" + l.name; } }
        return null;
    }
    public static String importFrom(android.content.Context c, java.io.InputStream i) throws java.io.IOException {
        try (java.io.InputStream in = i) { String n = Community.importFrom(c, in); return n == null ? "!" : "+" + n; }
    }

    public ThorBottom(Activity a) {
        activity = a;
        dm = (DisplayManager) a.getSystemService(Context.DISPLAY_SERVICE);
    }

    /* the Thor Lite: Snapdragon 865 (SM8250, board "kona"); the others are 8 Gen 2 */
    public static boolean lite() {
        String soc = android.os.Build.VERSION.SDK_INT >= 31 && android.os.Build.SOC_MODEL != null ? android.os.Build.SOC_MODEL : "";
        return soc.contains("8250") || android.os.Build.BOARD.contains("kona") || android.os.Build.HARDWARE.contains("kona");
    }

    public void start() { dm.registerDisplayListener(this, new Handler(Looper.getMainLooper())); show(); }
    public void stop() { dm.unregisterDisplayListener(this); hide(); }

    private Display second() {
        int main = activity.getWindowManager().getDefaultDisplay().getDisplayId();
        for (Display d : dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)) if (d.getDisplayId() != main) return d;
        for (Display d : dm.getDisplays()) if (d.getDisplayId() != main && d.getDisplayId() != Display.DEFAULT_DISPLAY) return d;
        return null;
    }

    /* the app off the screen (Home, sleep): the lower screen goes back to the system */
    private boolean away;
    public void away(boolean on) { away = on; if (on) { hide(); if (ThorBridge.ready()) ThorBridge.setPaused(false); /* (a drawer left open goes with it) */ } else show(); }

    private void show() {
        Display d = second();
        if (d == null || away) { hide(); return; }
        if (shown != null && shown.getDisplay().getDisplayId() == d.getDisplayId()) return;
        hide();
        try {
            shown = new Pad(activity, d);
            shown.show();
            Log.i(TAG, "felt pad on display " + d.getDisplayId() + " (" + d.getName() + ")");
        } catch (Exception e) {
            Log.e(TAG, "felt pad", e);
            shown = null;
        }
    }
    private void hide() { if (shown != null) { try { shown.dismiss(); } catch (Exception ignored) {} shown = null; } }

    @Override public void onDisplayAdded(int id) { show(); }
    @Override public void onDisplayRemoved(int id) { if (shown != null && shown.getDisplay().getDisplayId() == id) shown = null; show(); }
    @Override public void onDisplayChanged(int id) {}

    private static final class Pad extends Presentation {
        Pad(Context c, Display d) { super(c, d); }
        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            Window w = getWindow();
            if (w != null) {
                w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                /* the pad mustn't take the controller's keys from the game's window */
                w.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
                w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                if (android.os.Build.VERSION.SDK_INT >= 30) {   /* the whole screen: no navigation bar under the pad */
                    w.setDecorFitsSystemWindows(false);
                    android.view.WindowInsetsController ic = w.getInsetsController();
                    if (ic != null) { ic.hide(android.view.WindowInsets.Type.systemBars()); ic.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); }
                }
                if (android.os.Build.VERSION.SDK_INT >= 28) { WindowManager.LayoutParams lp = w.getAttributes(); lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; w.setAttributes(lp); }
            }
            setContentView(new FeltPadView(getContext()));
        }
    }
}
