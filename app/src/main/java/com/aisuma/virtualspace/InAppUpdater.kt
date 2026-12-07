package com.aisuma.virtualspace

import android.app.Activity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * In-App Update Play. Fleksibel secara default, wajib (immediate) kalau prioritas rilis >= 4.
 * Hanya bekerja untuk app yang dipasang dari Play.
 */
class InAppUpdater(
    activity: Activity,
    private val launcher: ActivityResultLauncher<IntentSenderRequest>,
    private val onDownloaded: () -> Unit,
) {
    private val manager = AppUpdateManagerFactory.create(activity)
    private val listener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) onDownloaded()
    }
    private var checked = false

    init {
        manager.registerListener(listener)
    }

    fun check() {
        if (checked) return
        checked = true
        manager.appUpdateInfo.addOnSuccessListener { info ->
            if (info.updateAvailability() != UpdateAvailability.UPDATE_AVAILABLE) return@addOnSuccessListener
            val type = if (info.updatePriority() >= 4) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE
            if (info.isUpdateTypeAllowed(type)) start(info, type)
        }
    }

    fun resume() {
        manager.appUpdateInfo.addOnSuccessListener { info ->
            if (info.installStatus() == InstallStatus.DOWNLOADED) onDownloaded()
            if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                start(info, AppUpdateType.IMMEDIATE)
            }
        }
    }

    fun install() {
        manager.completeUpdate()
    }

    fun close() {
        manager.unregisterListener(listener)
    }

    private fun start(info: AppUpdateInfo, type: Int) {
        manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.newBuilder(type).build())
    }
}
