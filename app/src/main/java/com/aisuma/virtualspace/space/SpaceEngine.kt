package com.aisuma.virtualspace.space

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.Log
import java.io.File
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.entity.location.BLocation
import top.niunaijun.blackbox.fake.frameworks.BLocationManager

data class VirtualApp(val packageName: String, val label: String, val icon: Drawable?)

data class HostApp(val packageName: String, val label: String, val icon: Drawable?)

/** Pembungkus tipis untuk engine BlackBox. Semua fungsi di sini dijalankan di thread latar. */
object SpaceEngine {
    private const val TAG = "SpaceEngine"
    const val USER_ID = 0

    private val core get() = BlackBoxCore.get()

    private fun ensureUser() {
        if (core.users.none { it.id == USER_ID }) core.createUser(USER_ID)
    }

    fun installedApps(): List<VirtualApp> {
        ensureUser()
        val pm = BlackBoxCore.getPackageManager()
        return core.getInstalledApplications(0, USER_ID).map { ai: ApplicationInfo ->
            VirtualApp(
                ai.packageName,
                runCatching { ai.loadLabel(pm).toString() }.getOrDefault(ai.packageName),
                runCatching { ai.loadIcon(pm) }.getOrNull(),
            )
        }.sortedBy { it.label.lowercase() }
    }

    /** App yang terpasang di HP dan bisa diklon ke dalam ruang virtual. */
    fun hostApps(context: Context): List<HostApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val inside = core.getInstalledApplications(0, USER_ID).map { it.packageName }.toSet()
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName && it.packageName !in inside }
            .map { HostApp(it.packageName, it.loadLabel(pm).toString(), runCatching { it.loadIcon(pm) }.getOrNull()) }
            .sortedBy { it.label.lowercase() }
    }

    /** Pasang APK dari file pilihan pengguna. Mengembalikan pesan hasil. */
    fun installFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        ensureUser()
        val tmp = File(context.cacheDir, "install-${System.nanoTime()}.apk")
        try {
            context.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "File tidak bisa dibaca" }
                tmp.outputStream().use { input.copyTo(it) }
            }
            val label = context.packageManager.getPackageArchiveInfo(tmp.path, 0)?.applicationInfo?.let { ai ->
                ai.sourceDir = tmp.path
                ai.publicSourceDir = tmp.path
                runCatching { ai.loadLabel(context.packageManager).toString() }.getOrNull()
            }
            val r = core.installPackageAsUser(tmp, USER_ID)
            check(r.success) { r.msg ?: "Gagal memasang" }
            afterInstall(context, r.packageName)
            label ?: r.packageName ?: "app"
        } finally {
            tmp.delete()
        }
    }

    fun cloneHostApp(context: Context, packageName: String): Result<String> = runCatching {
        ensureUser()
        val r = core.installPackageAsUser(packageName, USER_ID)
        check(r.success) { r.msg ?: "Gagal menyalin app" }
        afterInstall(context, packageName)
        packageName
    }

    private fun afterInstall(context: Context, pkg: String?) {
        if (pkg != null) applyLocation(SpaceConfig.load(context), listOf(pkg))
    }

    fun launch(packageName: String): Boolean = runCatching { core.launchApk(packageName, USER_ID) }
        .onFailure { Log.e(TAG, "launch $packageName", it) }
        .getOrDefault(false)

    fun stop(packageName: String) = runCatching { core.stopPackage(packageName, USER_ID) }

    fun stopAll() = runCatching {
        core.getInstalledApplications(0, USER_ID).forEach { core.stopPackage(it.packageName, USER_ID) }
    }

    fun clearData(packageName: String) = runCatching { core.clearPackage(packageName, USER_ID) }

    fun uninstall(packageName: String) = runCatching { core.uninstallPackageAsUser(packageName, USER_ID) }

    /** Lokasi sendiri: semua app virtual memakai lokasi global yang sama. */
    fun applyLocation(config: SpaceConfig, packages: List<String>? = null) {
        runCatching {
            val lm = BLocationManager.get()
            lm.setGlobalLocation(BLocation(config.latitude, config.longitude))
            val mode = if (config.fakeLocation) BLocationManager.GLOBAL_MODE else BLocationManager.CLOSE_MODE
            val pkgs = packages ?: core.getInstalledApplications(0, USER_ID).map { it.packageName }
            pkgs.forEach { lm.setPattern(USER_ID, it, mode) }
        }.onFailure { Log.e(TAG, "applyLocation", it) }
    }
}
