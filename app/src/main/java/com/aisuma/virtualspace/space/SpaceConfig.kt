package com.aisuma.virtualspace.space

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Pengaturan Virtual Space: jam, zona waktu, lokasi, dan jaringan.
 * Disimpan sebagai file JSON agar bisa dibaca oleh proses app virtual (uid sama, proses berbeda).
 */
data class SpaceConfig(
    /** false = jam mengikuti HP. */
    val manualClock: Boolean = false,
    /** Selisih jam virtual terhadap jam HP, milidetik. */
    val clockOffsetMs: Long = 0L,
    /** Kosong = zona waktu mengikuti HP. */
    val timeZoneId: String = "",
    val fakeLocation: Boolean = false,
    val latitude: Double = -6.175392,
    val longitude: Double = 106.827153,
    val locationName: String = "Jakarta (Monas)",
    /** true = lalu lintas app virtual diarahkan ke WiFi saat WiFi tersambung. */
    val followWifi: Boolean = true,
) {
    fun toJson(): String = JSONObject()
        .put("manualClock", manualClock)
        .put("clockOffsetMs", clockOffsetMs)
        .put("timeZoneId", timeZoneId)
        .put("fakeLocation", fakeLocation)
        .put("latitude", latitude)
        .put("longitude", longitude)
        .put("locationName", locationName)
        .put("followWifi", followWifi)
        .toString()

    /** Offset efektif yang dipakai hook jam. */
    val effectiveOffsetMs: Long get() = if (manualClock) clockOffsetMs else 0L

    companion object {
        private const val FILE = "space_config.json"

        private fun file(context: Context) = File(context.filesDir, FILE)

        fun load(context: Context): SpaceConfig = try {
            val f = file(context)
            if (!f.exists()) SpaceConfig() else fromJson(f.readText())
        } catch (_: Exception) {
            SpaceConfig()
        }

        fun save(context: Context, config: SpaceConfig) {
            val f = file(context)
            val tmp = File(f.parentFile, "$FILE.tmp")
            tmp.writeText(config.toJson())
            tmp.renameTo(f)
        }

        fun fromJson(text: String): SpaceConfig {
            val o = JSONObject(text)
            val d = SpaceConfig()
            return SpaceConfig(
                manualClock = o.optBoolean("manualClock", d.manualClock),
                clockOffsetMs = o.optLong("clockOffsetMs", d.clockOffsetMs),
                timeZoneId = o.optString("timeZoneId", d.timeZoneId),
                fakeLocation = o.optBoolean("fakeLocation", d.fakeLocation),
                latitude = o.optDouble("latitude", d.latitude),
                longitude = o.optDouble("longitude", d.longitude),
                locationName = o.optString("locationName", d.locationName),
                followWifi = o.optBoolean("followWifi", d.followWifi),
            )
        }
    }
}
