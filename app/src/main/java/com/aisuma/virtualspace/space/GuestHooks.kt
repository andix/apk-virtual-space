package com.aisuma.virtualspace.space

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import java.util.TimeZone

/**
 * Dipasang di setiap proses app virtual sebelum Application app tersebut dibuat:
 * jam & zona waktu sendiri, dan jaringan yang mengikuti WiFi.
 * (Lokasi palsu ditangani engine lewat BLocationManager, lihat [SpaceEngine.applyLocation].)
 */
object GuestHooks {
    private const val TAG = "VsGuest"
    @Volatile private var applied = false
    private var wifiCallback: ConnectivityManager.NetworkCallback? = null

    fun apply(hostContext: Context, packageName: String?) {
        if (applied) return
        applied = true
        val config = SpaceConfig.load(hostContext)

        val ok = VsNative.applyClockOffset(config.effectiveOffsetMs)
        if (config.timeZoneId.isNotEmpty()) {
            TimeZone.getTimeZone(config.timeZoneId)?.let {
                TimeZone.setDefault(it)
                System.setProperty("user.timezone", it.id)
            }
        }
        if (config.followWifi) followWifi(hostContext.applicationContext ?: hostContext)
        Log.i(TAG, "pkg=$packageName offset=${config.effectiveOffsetMs} clockHook=$ok tz=${config.timeZoneId.ifEmpty { "HP" }} wifi=${config.followWifi}")
    }

    /** Ikat proses ini ke jaringan WiFi selama WiFi tersambung; kembali ke default saat WiFi lepas. */
    private fun followWifi(context: Context) {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            @Volatile private var bound: Network? = null
            override fun onAvailable(network: Network) {
                if (cm.bindProcessToNetwork(network)) bound = network
                Log.i(TAG, "terikat ke WiFi: $network")
            }
            override fun onLost(network: Network) {
                if (network == bound) {
                    cm.bindProcessToNetwork(null)
                    bound = null
                    Log.i(TAG, "WiFi lepas, kembali ke jaringan default")
                }
            }
        }
        try {
            cm.registerNetworkCallback(request, cb)
            wifiCallback = cb
        } catch (e: Exception) {
            Log.w(TAG, "gagal memantau WiFi", e)
        }
    }
}
