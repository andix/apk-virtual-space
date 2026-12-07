package com.aisuma.virtualspace

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

class MainActivity : ComponentActivity() {

    private var updateDownloaded by mutableStateOf(false)

    private val updateLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }

    private lateinit var updater: InAppUpdater

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        updater = InAppUpdater(this, updateLauncher) { updateDownloaded = true }
        val consent = ConsentManager(this)

        setContent {
            AppTheme {
                var showSplash by rememberSaveable { mutableStateOf(true) }
                if (showSplash) {
                    SplashScreen(consent) { showSplash = false }
                } else {
                    val snackbar = remember { SnackbarHostState() }
                    LaunchedEffect(Unit) { updater.check() }
                    LaunchedEffect(updateDownloaded) {
                        if (updateDownloaded) {
                            val result = snackbar.showSnackbar(
                                message = "Pembaruan siap dipasang",
                                actionLabel = "Mulai ulang",
                                duration = SnackbarDuration.Indefinite,
                            )
                            if (result == SnackbarResult.ActionPerformed) updater.install()
                        }
                    }
                    HomeScreen(consent, snackbar)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updater.resume()
    }

    override fun onDestroy() {
        updater.close()
        super.onDestroy()
    }
}
