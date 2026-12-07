package top.niunaijun.blackbox.fake.service;

import android.location.Location;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.IInterface;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.entity.location.BLocation;
import top.niunaijun.blackbox.fake.frameworks.BLocationManager;

/**
 * Virtual Space: mengirim lokasi palsu langsung ke listener di proses app virtual.
 * Android 12+ memakai registerLocationListener / getCurrentLocation dengan
 * ILocationListener.onLocationChanged(List, IRemoteCallback) yang tidak ditangani engine asli.
 */
public final class FakeLocationPusher {
    private static final String TAG = "FakeLocationPusher";
    private static final long INTERVAL_MS = 1000;
    private static Handler sHandler;
    private static final Map<IBinder, Runnable> sTasks = new HashMap<>();

    private FakeLocationPusher() {}

    private static synchronized Handler handler() {
        if (sHandler == null) {
            HandlerThread t = new HandlerThread("vs-fake-location");
            t.start();
            sHandler = new Handler(t.getLooper());
        }
        return sHandler;
    }

    static Location currentFake() {
        BLocation b = BLocationManager.get().getLocation(BActivityThread.getUserId(), BActivityThread.getAppPackageName());
        return b == null ? null : b.convert2SystemLocation();
    }

    /** Panggil method listener bernama {@code name} dengan lokasi, menyesuaikan tanda tangan per versi Android. */
    static boolean deliver(Object target, String name, Location loc) {
        for (Method m : target.getClass().getMethods()) {
            if (!m.getName().equals(name)) continue;
            Class<?>[] p = m.getParameterTypes();
            Object[] args = new Object[p.length];
            boolean ok = p.length > 0;
            for (int i = 0; i < p.length; i++) {
                if (p[i] == Location.class) args[i] = loc;
                else if (java.util.List.class.isAssignableFrom(p[i])) args[i] = Collections.singletonList(loc);
                else if (!p[i].isPrimitive()) args[i] = null;
                else { ok = false; break; }
            }
            if (!ok) continue;
            try {
                m.setAccessible(true);
                m.invoke(target, args);
                return true;
            } catch (Throwable e) {
                Log.w(TAG, "deliver " + name + " gagal: " + e);
            }
        }
        return false;
    }

    public static void start(final IInterface listener) {
        final IBinder key = listener.asBinder();
        synchronized (sTasks) {
            if (sTasks.containsKey(key)) return;
            Runnable r = new Runnable() {
                @Override public void run() {
                    synchronized (sTasks) { if (sTasks.get(key) != this) return; }
                    Location loc = currentFake();
                    if (loc != null) deliver(listener, "onLocationChanged", loc);
                    handler().postDelayed(this, INTERVAL_MS);
                }
            };
            sTasks.put(key, r);
            handler().post(r);
        }
    }

    public static boolean stop(IInterface listener) {
        if (listener == null) return false;
        synchronized (sTasks) {
            Runnable r = sTasks.remove(listener.asBinder());
            if (r != null) handler().removeCallbacks(r);
            return r != null;
        }
    }
}
