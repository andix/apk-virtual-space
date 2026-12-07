package top.niunaijun.blackbox.proxy;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Virtual Space: perantara dialog izin untuk app virtual.
 *
 * Host memakai targetSdk 28, sehingga izin baru (READ_MEDIA_*, POST_NOTIFICATIONS, BLUETOOTH_*,
 * NEARBY_WIFI_DEVICES, ...) yang diminta app modern langsung ditolak sistem. Activity ini
 * menerjemahkannya ke izin lama yang setara, memintanya atas nama host, lalu mengembalikan
 * hasil dengan nama izin asli ke app virtual.
 */
public class PermissionProxyActivity extends Activity {
    public static final String ACTION_REQUEST_PERMISSIONS = "android.content.pm.action.REQUEST_PERMISSIONS";
    private static final String EXTRA_NAMES = "android.content.pm.extra.REQUEST_PERMISSIONS_NAMES";
    private static final String EXTRA_RESULTS = "android.content.pm.extra.REQUEST_PERMISSIONS_RESULTS";
    private static final String GRANTED_ALWAYS = "";

    private String[] mOriginal = new String[0];

    /** Izin host yang mewakili izin {@code p}; {@link #GRANTED_ALWAYS} = otomatis diberikan untuk targetSdk 28. */
    static String map(String p) {
        if (p == null) return GRANTED_ALWAYS;
        switch (p) {
            case "android.permission.READ_MEDIA_IMAGES":
            case "android.permission.READ_MEDIA_VIDEO":
            case "android.permission.READ_MEDIA_AUDIO":
            case "android.permission.READ_MEDIA_VISUAL_USER_SELECTED":
            case "android.permission.ACCESS_MEDIA_LOCATION":
                return "android.permission.READ_EXTERNAL_STORAGE";
            case "android.permission.NEARBY_WIFI_DEVICES":
            case "android.permission.BLUETOOTH_SCAN":
            case "android.permission.ACCESS_BACKGROUND_LOCATION":
                return "android.permission.ACCESS_FINE_LOCATION";
            case "android.permission.BODY_SENSORS_BACKGROUND":
                return "android.permission.BODY_SENSORS";
            case "android.permission.READ_PHONE_NUMBERS":
                return "android.permission.READ_PHONE_STATE";
            case "android.permission.POST_NOTIFICATIONS":
            case "android.permission.BLUETOOTH_CONNECT":
            case "android.permission.BLUETOOTH_ADVERTISE":
            case "android.permission.UWB_RANGING":
                return GRANTED_ALWAYS;
            default:
                return p;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String[] names = getIntent().getStringArrayExtra(EXTRA_NAMES);
        android.util.Log.i("PermissionProxy", "minta: " + java.util.Arrays.toString(names));
        mOriginal = names == null ? new String[0] : names;

        LinkedHashSet<String> need = new LinkedHashSet<>();
        for (String p : mOriginal) {
            String m = map(p);
            if (!m.isEmpty() && checkSelfPermission(m) != PackageManager.PERMISSION_GRANTED) need.add(m);
        }
        if (need.isEmpty() || savedInstanceState != null) {
            if (need.isEmpty()) finishWithResult();
            return;
        }
        requestPermissions(need.toArray(new String[0]), 1);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        finishWithResult();
    }

    private int resultOf(String original) {
        String m = map(original);
        if (m.isEmpty()) {
            if ("android.permission.POST_NOTIFICATIONS".equals(original) && Build.VERSION.SDK_INT >= 24) {
                NotificationManager nm = getSystemService(NotificationManager.class);
                return nm == null || nm.areNotificationsEnabled()
                        ? PackageManager.PERMISSION_GRANTED : PackageManager.PERMISSION_DENIED;
            }
            return PackageManager.PERMISSION_GRANTED;
        }
        return checkSelfPermission(m);
    }

    private void finishWithResult() {
        int[] results = new int[mOriginal.length];
        for (int i = 0; i < mOriginal.length; i++) results[i] = resultOf(mOriginal[i]);
        Intent data = new Intent(ACTION_REQUEST_PERMISSIONS);
        data.putExtra(EXTRA_NAMES, mOriginal);
        data.putExtra(EXTRA_RESULTS, results);
        setResult(RESULT_OK, data);
        finish();
        overridePendingTransition(0, 0);
    }
}
