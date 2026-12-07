package com.aisuma.virtualspace

import android.app.Application
import android.content.Context
import android.util.Log
import com.aisuma.virtualspace.space.GuestHooks
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.app.configuration.AppLifecycleCallback
import top.niunaijun.blackbox.app.configuration.ClientConfiguration

/**
 * Application dijalankan di semua proses: proses utama (UI), proses server engine,
 * dan proses app virtual (:p0..). Hook jam/zona waktu/WiFi dipasang di proses app virtual.
 */
class VsApp : Application() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        val core = BlackBoxCore.get()
        try {
            core.onBeforeMainApplicationAttach(this, base)
            core.doAttachBaseContext(base, object : ClientConfiguration() {
                override fun getHostPackageName(): String = base.packageName
            })
            core.addAppLifecycleCallback(object : AppLifecycleCallback() {
                override fun beforeCreateApplication(packageName: String?, processName: String?, context: Context?, userId: Int) {
                    GuestHooks.apply(base, packageName)
                }

                // Lanjutkan membuka app walau izin "semua file" belum diberikan
                override fun onStoragePermissionNeeded(packageName: String?, userId: Int): Boolean = false
            })
            core.onAfterMainApplicationAttach(this, base)
        } catch (e: Exception) {
            Log.e(TAG, "inisialisasi engine gagal", e)
        }
    }

    override fun onCreate() {
        super.onCreate()
        try {
            BlackBoxCore.get().doCreate()
        } catch (e: Exception) {
            Log.e(TAG, "doCreate gagal", e)
        }
    }

    private companion object {
        const val TAG = "VsApp"
    }
}
