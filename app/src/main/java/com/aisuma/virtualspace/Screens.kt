package com.aisuma.virtualspace

import android.os.Build
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private const val BANNER_WAIT_MS = 5000L // batas menunggu banner termuat
private const val SPLASH_MS = 2500L      // lama banner terlihat
private const val PREMIUM_SPLASH_MS = 600L

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/** Splash dengan banner di bawah. */
@Composable
fun SplashScreen(consent: ConsentManager, onDone: () -> Unit) {
    var adsReady by remember { mutableStateOf(false) }
    val banner = remember { CompletableDeferred<Unit>() }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        // premium (redeem code): tanpa iklan, splash singkat
        if (Redeem.isPremium(context)) {
            delay(PREMIUM_SPLASH_MS)
            onDone()
            return@LaunchedEffect
        }
        adsReady = consent.gather()
        if (adsReady) withTimeoutOrNull(BANNER_WAIT_MS) { banner.await() }
        delay(SPLASH_MS)
        onDone()
    }
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().navigationBarsPadding()) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Text("Virtual Space", style = MaterialTheme.typography.headlineMedium)
                CircularProgressIndicator()
            }
            if (adsReady) AdBanner(Modifier.align(Alignment.BottomCenter)) { banner.complete(Unit) }
        }
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    Apps("Aplikasi", Icons.Filled.Home),
    Space("Pengaturan ruang", Icons.Filled.Settings),
    More("Lainnya", Icons.Filled.Info),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(consent: ConsentManager, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    var premium by remember { mutableStateOf(Redeem.isPremium(context)) }
    var tab by rememberSaveable { mutableStateOf(Tab.Apps) }
    Scaffold(
        topBar = { TopAppBar(title = { Text(if (tab == Tab.Apps) "Virtual Space" else tab.label) }) },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column {
                if (!premium && consent.canRequestAds) AdBanner()
                NavigationBar {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        val m = Modifier.padding(padding)
        when (tab) {
            Tab.Apps -> AppsTab(m)
            Tab.Space -> SpaceSettingsTab(m)
            Tab.More -> MoreTab(m, premium, consent) { premium = true }
        }
    }
}

@Composable
private fun MoreTab(modifier: Modifier, premium: Boolean, consent: ConsentManager, onPremium: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Premium", style = MaterialTheme.typography.titleLarge)
                // Wajib tersedia untuk pengguna yang diminta persetujuan (mis. EEA)
                RedeemSection(premium, onPremium)
                if (!premium && consent.privacyOptionsRequired) {
                    TextButton(onClick = { consent.showPrivacyOptions() }) { Text("Pengaturan privasi iklan") }
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tentang", style = MaterialTheme.typography.titleLarge)
                Text("Virtual Space ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "App di dalam Virtual Space berjalan terpisah dari app di HP: data, akun, jam, " +
                        "dan lokasinya sendiri. App yang memakai layanan lokasi Google Play bisa tetap " +
                        "melihat lokasi asli. App hanya-32-bit belum didukung.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Engine virtualisasi berbasis BlackBox / NewBlackbox (Apache License 2.0).",
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://virtualspace.aisumaserver.web.id")))
                    }
                }) { Text("Kebijakan privasi") }
            }
        }
    }
}
