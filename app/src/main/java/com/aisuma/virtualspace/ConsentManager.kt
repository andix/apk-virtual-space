package com.aisuma.virtualspace

import android.app.Activity
import android.util.Log
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Persetujuan iklan (UMP) lalu inisialisasi AdMob. */
class ConsentManager(private val activity: Activity) {

    private val info = UserMessagingPlatform.getConsentInformation(activity)

    val privacyOptionsRequired: Boolean
        get() = info.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    val canRequestAds: Boolean get() = info.canRequestAds()

    /** Mengembalikan true kalau iklan boleh diminta. */
    suspend fun gather(): Boolean {
        suspendCancellableCoroutine { cont ->
            fun done() {
                if (cont.isActive) cont.resume(Unit)
            }
            info.requestConsentInfoUpdate(
                activity,
                ConsentRequestParameters.Builder().build(),
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                        error?.let { Log.w(TAG, it.message) }
                        done()
                    }
                },
                { error ->
                    Log.w(TAG, error.message)
                    done()
                },
            )
        }
        if (!info.canRequestAds()) return false
        withContext(Dispatchers.IO) { MobileAds.initialize(activity.applicationContext) }
        return true
    }

    fun showPrivacyOptions() {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            error?.let { Log.w(TAG, it.message) }
        }
    }

    private companion object {
        const val TAG = "Consent"
    }
}
