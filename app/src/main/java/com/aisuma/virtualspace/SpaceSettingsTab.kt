package com.aisuma.virtualspace

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aisuma.virtualspace.space.SpaceConfig
import com.aisuma.virtualspace.space.SpaceEngine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ZONES = listOf(
    "" to "Ikuti HP",
    "Asia/Jakarta" to "WIB (Jakarta)",
    "Asia/Makassar" to "WITA (Makassar)",
    "Asia/Jayapura" to "WIT (Jayapura)",
    "Asia/Singapore" to "Singapura / Kuala Lumpur",
    "Asia/Bangkok" to "Bangkok",
    "Asia/Riyadh" to "Arab Saudi",
    "Asia/Dubai" to "Dubai",
    "Asia/Kolkata" to "India",
    "Asia/Shanghai" to "Tiongkok",
    "Asia/Tokyo" to "Tokyo",
    "Asia/Seoul" to "Seoul",
    "Australia/Sydney" to "Sydney",
    "Europe/London" to "London",
    "Europe/Berlin" to "Berlin / Paris",
    "America/New_York" to "New York",
    "America/Los_Angeles" to "Los Angeles",
    "UTC" to "UTC",
)

private data class Place(val name: String, val lat: Double, val lng: Double)

private val PLACES = listOf(
    Place("Jakarta (Monas)", -6.175392, 106.827153),
    Place("Bandung", -6.917464, 107.619125),
    Place("Surabaya", -7.257472, 112.752090),
    Place("Yogyakarta", -7.795580, 110.369492),
    Place("Denpasar", -8.670458, 115.212631),
    Place("Medan", 3.595196, 98.672226),
    Place("Makassar", -5.147665, 119.432732),
    Place("Singapura", 1.352083, 103.819836),
    Place("Mekkah", 21.422487, 39.826206),
    Place("Tokyo", 35.676192, 139.650311),
)

private fun zoneOf(id: String): TimeZone = if (id.isEmpty()) TimeZone.getDefault() else TimeZone.getTimeZone(id)

private fun wifiConnected(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
    return cm.allNetworks.any { n ->
        cm.getNetworkCapabilities(n)?.let {
            it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } == true
    }
}

private fun cameraGranted(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpaceSettingsTab(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cfg by remember { mutableStateOf(SpaceConfig.load(context)) }
    var dirty by remember { mutableStateOf(false) }
    var latText by remember { mutableStateOf(cfg.latitude.toString()) }
    var lngText by remember { mutableStateOf(cfg.longitude.toString()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var askRestart by remember { mutableStateOf(false) }
    var wifi by remember { mutableStateOf(wifiConnected(context)) }
    var camera by remember { mutableStateOf(cameraGranted(context)) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        camera = cameraGranted(context)
        if (res[Manifest.permission.CAMERA] == false) Toast.makeText(context, "Izin kamera ditolak. Bisa diubah di Pengaturan HP > Aplikasi > Virtual Space.", Toast.LENGTH_LONG).show()
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            wifi = wifiConnected(context)
            camera = cameraGranted(context)
            delay(1000)
        }
    }

    fun update(c: SpaceConfig) {
        cfg = c
        dirty = true
    }

    val zone = zoneOf(cfg.timeZoneId)
    val virtualNow = now + cfg.effectiveOffsetMs
    val fmt = remember(zone) {
        SimpleDateFormat("EEEE, d MMMM yyyy  HH:mm:ss", Locale.forLanguageTag("id-ID")).apply { timeZone = zone }
    }

    /** Set jam virtual ke waktu tertentu (dalam zona waktu ruang virtual). */
    fun setVirtual(transform: (Calendar) -> Unit) {
        val cal = Calendar.getInstance(zone).apply { timeInMillis = System.currentTimeMillis() + cfg.effectiveOffsetMs }
        transform(cal)
        update(cfg.copy(manualClock = true, clockOffsetMs = cal.timeInMillis - System.currentTimeMillis()))
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // ---------- JAM ----------
        Section("Jam & tanggal") {
            Text(fmt.format(virtualNow), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text("Zona: ${zone.id}", style = MaterialTheme.typography.bodySmall)
            SwitchRow("Ikuti jam HP", "Matikan untuk memakai jam sendiri di dalam ruang virtual", !cfg.manualClock) {
                update(cfg.copy(manualClock = !it, clockOffsetMs = if (it) 0 else cfg.clockOffsetMs))
            }
            if (cfg.manualClock) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showDate = true }) { Text("Ubah tanggal") }
                    OutlinedButton(onClick = { showTime = true }) { Text("Ubah jam") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { setVirtual { it.add(Calendar.HOUR_OF_DAY, -1) } }, label = { Text("−1 jam") })
                    AssistChip(onClick = { setVirtual { it.add(Calendar.HOUR_OF_DAY, 1) } }, label = { Text("+1 jam") })
                    AssistChip(onClick = { setVirtual { it.add(Calendar.DAY_OF_MONTH, -1) } }, label = { Text("−1 hari") })
                    AssistChip(onClick = { setVirtual { it.add(Calendar.DAY_OF_MONTH, 1) } }, label = { Text("+1 hari") })
                }
                Text("Jam virtual tetap berjalan dari waktu yang dipilih.", style = MaterialTheme.typography.bodySmall)
            }
            ZonePicker(cfg.timeZoneId) { update(cfg.copy(timeZoneId = it)) }
        }

        // ---------- LOKASI ----------
        Section("Lokasi") {
            SwitchRow("Pakai lokasi sendiri", "App virtual melihat lokasi ini, bukan lokasi HP", cfg.fakeLocation) {
                update(cfg.copy(fakeLocation = it))
            }
            if (cfg.fakeLocation) {
                Text(cfg.locationName.ifBlank { "Lokasi pilihan" }, style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PLACES.forEach { p ->
                        FilterChip(
                            selected = cfg.latitude == p.lat && cfg.longitude == p.lng,
                            onClick = {
                                latText = p.lat.toString()
                                lngText = p.lng.toString()
                                update(cfg.copy(latitude = p.lat, longitude = p.lng, locationName = p.name))
                            },
                            label = { Text(p.name) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { t ->
                            latText = t
                            t.toDoubleOrNull()?.takeIf { it in -90.0..90.0 }?.let { update(cfg.copy(latitude = it, locationName = "Koordinat manual")) }
                        },
                        label = { Text("Lintang") },
                        isError = latText.toDoubleOrNull()?.let { it !in -90.0..90.0 } ?: true,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { t ->
                            lngText = t
                            t.toDoubleOrNull()?.takeIf { it in -180.0..180.0 }?.let { update(cfg.copy(longitude = it, locationName = "Koordinat manual")) }
                        },
                        label = { Text("Bujur") },
                        isError = lngText.toDoubleOrNull()?.let { it !in -180.0..180.0 } ?: true,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                TextButton(onClick = {
                    val uri = Uri.parse("geo:${cfg.latitude},${cfg.longitude}?q=${cfg.latitude},${cfg.longitude}")
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        .onFailure { Toast.makeText(context, "Tidak ada app peta", Toast.LENGTH_SHORT).show() }
                }) { Text("Lihat di peta") }
            }
        }

        // ---------- KAMERA ----------
        Section("Kamera") {
            Text(
                "App di dalam ruang virtual memakai kamera bawaan HP (belakang dan depan) secara langsung, " +
                    "mis. untuk foto, video call, atau scan QR. Mikrofon ikut diizinkan untuk merekam video dan panggilan.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                if (camera) "Akses kamera diizinkan" else "Akses kamera belum diizinkan",
                color = if (camera) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!camera) {
                OutlinedButton(onClick = { cameraLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) }) { Text("Izinkan kamera") }
            }
        }

        // ---------- INTERNET ----------
        Section("Internet") {
            SwitchRow(
                "Koneksi mengikuti WiFi",
                "Saat WiFi tersambung, app virtual memakai WiFi walau HP sedang memakai data seluler. Tanpa WiFi, memakai koneksi HP.",
                cfg.followWifi,
            ) { update(cfg.copy(followWifi = it)) }
            Text(
                if (wifi) "WiFi tersambung" else "WiFi tidak tersambung",
                color = if (wifi) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Button(
            onClick = {
                val c = cfg
                scope.launch {
                    withContext(Dispatchers.IO) {
                        SpaceConfig.save(context, c)
                        SpaceEngine.applyLocation(c)
                    }
                    dirty = false
                    askRestart = true
                }
            },
            enabled = dirty,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (dirty) "Simpan pengaturan" else "Tersimpan") }
    }

    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                val v = Calendar.getInstance(zone).apply { timeInMillis = virtualNow }
                clear()
                set(v.get(Calendar.YEAR), v.get(Calendar.MONTH), v.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis,
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { sel ->
                        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = sel }
                        setVirtual { it.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH)) }
                    }
                    showDate = false
                }) { Text("Pakai") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Batal") } },
        ) { DatePicker(state) }
    }

    if (showTime) {
        val v = Calendar.getInstance(zone).apply { timeInMillis = virtualNow }
        val state = rememberTimePickerState(v.get(Calendar.HOUR_OF_DAY), v.get(Calendar.MINUTE), is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            title = { Text("Atur jam") },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = {
                    setVirtual {
                        it.set(Calendar.HOUR_OF_DAY, state.hour)
                        it.set(Calendar.MINUTE, state.minute)
                        it.set(Calendar.SECOND, 0)
                    }
                    showTime = false
                }) { Text("Pakai") }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Batal") } },
        )
    }

    if (askRestart) AlertDialog(
        onDismissRequest = { askRestart = false },
        title = { Text("Tersimpan") },
        text = { Text("Lokasi langsung berlaku. Jam, zona waktu, dan pengaturan WiFi berlaku saat app virtual dibuka ulang. Hentikan semua app virtual sekarang?") },
        confirmButton = {
            TextButton(onClick = {
                askRestart = false
                scope.launch { withContext(Dispatchers.IO) { SpaceEngine.stopAll() } }
            }) { Text("Hentikan semua") }
        },
        dismissButton = { TextButton(onClick = { askRestart = false }) { Text("Nanti") } },
    )
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ZonePicker(selected: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = ZONES.firstOrNull { it.first == selected }?.second ?: selected
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Zona waktu: $label")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ZONES.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    onSelect(id)
                    open = false
                })
            }
        }
    }
}
