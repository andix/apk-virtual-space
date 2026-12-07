package com.aisuma.virtualspace

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import android.graphics.drawable.Drawable
import com.aisuma.virtualspace.space.HostApp
import com.aisuma.virtualspace.space.SpaceEngine
import com.aisuma.virtualspace.space.VirtualApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppIcon(drawable: Drawable?, size: Int) {
    val bmp = remember(drawable) {
        drawable?.let { runCatching { it.toBitmap(size * 3, size * 3).asImageBitmap() }.getOrNull() }
    }
    if (bmp != null) {
        Image(bmp, contentDescription = null, modifier = Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)))
    } else {
        Box(Modifier.size(size.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppsTab(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<VirtualApp>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf<String?>(null) }
    var addMenu by remember { mutableStateOf(false) }
    var pickHost by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<VirtualApp?>(null) }

    LaunchedEffect(reload) {
        apps = withContext(Dispatchers.IO) { runCatching { SpaceEngine.installedApps() }.getOrDefault(emptyList()) }
    }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    fun runBusy(label: String, block: suspend () -> Unit) {
        scope.launch {
            busy = label
            try { block() } finally { busy = null; reload++ }
        }
    }

    val pickApk = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runBusy("Memasang APK…") {
            val r = withContext(Dispatchers.IO) { SpaceEngine.installFromUri(context, uri) }
            toast(r.fold({ "Terpasang di Virtual Space: $it" }, { "Gagal memasang: ${it.message}" }))
        }
    }

    Box(modifier.fillMaxSize()) {
        val list = apps
        when {
            list == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            list.isEmpty() -> Column(
                Modifier.align(Alignment.Center).padding(36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Ruang virtual masih kosong", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tambahkan app dari file APK atau salin app yang sudah ada di HP. " +
                        "App di sini terpisah dari app di HP: datanya sendiri, tidak bentrok, dan bisa dipasang dua kali.",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(96.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(list, key = { it.packageName }) { app ->
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = {
                                    runBusy("Membuka ${app.label}…") {
                                        val ok = withContext(Dispatchers.IO) { SpaceEngine.launch(app.packageName) }
                                        if (!ok) toast("${app.label} tidak bisa dibuka")
                                    }
                                },
                                onLongClick = { selected = app },
                            )
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AppIcon(app.icon, 56)
                        Text(
                            app.label,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { addMenu = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Tambah app") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    if (addMenu) AlertDialog(
        onDismissRequest = { addMenu = false },
        title = { Text("Tambah app") },
        text = {
            Column {
                MenuRow("Pilih file APK", "Pasang APK dari penyimpanan HP ke dalam ruang virtual") {
                    addMenu = false
                    pickApk.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
                }
                HorizontalDivider()
                MenuRow("Salin app dari HP", "Buat salinan app yang sudah terpasang, dengan data terpisah") {
                    addMenu = false
                    pickHost = true
                }
            }
        },
        confirmButton = { TextButton(onClick = { addMenu = false }) { Text("Tutup") } },
    )

    if (pickHost) HostAppPicker(onDismiss = { pickHost = false }) { host ->
        pickHost = false
        runBusy("Menyalin ${host.label}…") {
            val r = withContext(Dispatchers.IO) { SpaceEngine.cloneHostApp(context, host.packageName) }
            toast(r.fold({ "${host.label} siap dipakai di Virtual Space" }, { "Gagal: ${it.message}" }))
        }
    }

    selected?.let { app ->
        AlertDialog(
            onDismissRequest = { selected = null },
            icon = { AppIcon(app.icon, 48) },
            title = { Text(app.label) },
            text = {
                Column {
                    MenuRow("Buka", null) {
                        selected = null
                        runBusy("Membuka ${app.label}…") { withContext(Dispatchers.IO) { SpaceEngine.launch(app.packageName) } }
                    }
                    MenuRow("Hentikan", "Tutup paksa app ini di ruang virtual") {
                        selected = null
                        runBusy("Menghentikan…") { withContext(Dispatchers.IO) { SpaceEngine.stop(app.packageName) } }
                    }
                    MenuRow("Hapus data", "Kembalikan app seperti baru dipasang") {
                        selected = null
                        runBusy("Menghapus data…") { withContext(Dispatchers.IO) { SpaceEngine.clearData(app.packageName) } }
                    }
                    MenuRow("Hapus dari Virtual Space", "App di HP tidak ikut terhapus") {
                        selected = null
                        runBusy("Menghapus ${app.label}…") { withContext(Dispatchers.IO) { SpaceEngine.uninstall(app.packageName) } }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("Tutup") } },
        )
    }

    busy?.let { label ->
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(32.dp))
                    Spacer(Modifier.width(24.dp))
                    Text(label)
                }
            },
        )
    }
}

@Composable
private fun MenuRow(title: String, subtitle: String?, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun HostAppPicker(onDismiss: () -> Unit, onPick: (HostApp) -> Unit) {
    val context = LocalContext.current
    var list by remember { mutableStateOf<List<HostApp>?>(null) }
    LaunchedEffect(Unit) {
        list = withContext(Dispatchers.IO) { runCatching { SpaceEngine.hostApps(context) }.getOrDefault(emptyList()) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih app di HP") },
        text = {
            val l = list
            if (l == null) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else if (l.isEmpty()) {
                Text("Tidak ada app yang bisa disalin.")
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(l, key = { it.packageName }) { app ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onPick(app) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(app.icon, 40)
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
