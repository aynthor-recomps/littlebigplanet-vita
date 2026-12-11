package org.projectnativ.thor;

import android.app.Activity;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Surface;

/* The Thor's own accelerometer and gyroscope as the Vita's (runtime/input/motion.c), in the Vita's axes: x right, y up the
 * screen, z out of it -- Android gives them for the panel as it is built, which may be turned from how the game shows. */
public final class ThorMotion implements SensorEventListener {
    private final Activity activity; private final SensorManager sm; private HandlerThread thread;
    public ThorMotion(Activity a) { activity = a; sm = (SensorManager) a.getSystemService(Context.SENSOR_SERVICE); }

    public void start() {
        if (sm == null || thread != null) return;
        Sensor acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), gyr = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        if (acc == null || gyr == null) return;
        thread = new HandlerThread("motion"); thread.start();
        Handler h = new Handler(thread.getLooper());
        sm.registerListener(this, acc, 10000, h); sm.registerListener(this, gyr, 10000, h);
    }
    public void stop() { if (thread == null) return; sm.unregisterListener(this); thread.quitSafely(); thread = null; }

    /* a gyroscope that reports a turn while the Thor lies still (a few degrees a second, on one that was never calibrated): what
     * it says over a second in which nothing changes is taken off from then on */
    private final float[] bias = new float[3], lo = new float[3], hi = new float[3], sum = new float[3]; private int n;
    private void still(float x, float y, float z) {
        float[] v = {x, y, z};
        for (int i = 0; i < 3; i++) { if (n == 0) { lo[i] = hi[i] = v[i]; sum[i] = 0; } lo[i] = Math.min(lo[i], v[i]); hi[i] = Math.max(hi[i], v[i]); sum[i] += v[i]; }
        n++;
        boolean moved = false; for (int i = 0; i < 3; i++) moved |= hi[i] - lo[i] > .04f || Math.abs(v[i]) > .2f;
        if (moved) n = 0; else if (n >= 100) { for (int i = 0; i < 3; i++) bias[i] = sum[i] / n; n = 0; }
    }

    private static final float LID_COS = .8192f, LID_SIN = .5736f;   /* (35 degrees) */
    private boolean ready;
    @Override public void onSensorChanged(SensorEvent e) {
        if (!ready && !(ready = ThorBridge.ready())) return;
        float x = e.values[0], y = e.values[1], z = e.values[2], rx, ry;
        if (e.sensor.getType() == Sensor.TYPE_GYROSCOPE) { still(x, y, z); x -= bias[0]; y -= bias[1]; z -= bias[2]; }
        switch (activity.getWindowManager().getDefaultDisplay().getRotation()) {
            case Surface.ROTATION_90: rx = -y; ry = x; break;
            case Surface.ROTATION_180: rx = -x; ry = -y; break;
            case Surface.ROTATION_270: rx = y; ry = -x; break;
            default: rx = x; ry = y;
        }
        /* the sensors are in the lower half, and the picture is on the lid, raised from it: what they measure turned to face as
         * the screen does, so that turning the picture like a wheel is that to the game too */
        float sy = ry * LID_COS + z * LID_SIN, sz = z * LID_COS - ry * LID_SIN;
        try { ThorBridge.motion(e.sensor.getType() == Sensor.TYPE_GYROSCOPE, rx, sy, sz, e.timestamp); } catch (UnsatisfiedLinkError x2) { ready = false; }
    }
    @Override public void onAccuracyChanged(Sensor s, int a) {}
}
