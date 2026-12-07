package com.aisuma.virtualspace

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/** Banner adaptif. Panggil hanya setelah ConsentManager.gather() mengembalikan true. */
@Composable
fun AdBanner(modifier: Modifier = Modifier, onFinished: () -> Unit = {}) {
    val context = LocalContext.current
    val width = LocalConfiguration.current.screenWidthDp
    val adView = remember(width) {
        AdView(context).apply {
            adUnitId = BuildConfig.ADMOB_BANNER_ID
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width))
            adListener = object : AdListener() {
                override fun onAdLoaded() = onFinished()
                override fun onAdFailedToLoad(error: LoadAdError) = onFinished()
            }
            loadAd(AdRequest.Builder().build())
        }
    }
    DisposableEffect(adView) { onDispose { adView.destroy() } }
    val height = adView.adSize?.height ?: 50
    AndroidView(factory = { adView }, modifier = modifier.fillMaxWidth().height(height.dp))
}
