package com.pedrogm.tdtflow.ads

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.pedrogm.tdtflow.BuildConfig

/** Null en TV y en tests: sin controlador no hay anuncios. */
val LocalAdsController = staticCompositionLocalOf<AdsController?> { null }

/**
 * Banner adaptativo fijo en la parte de abajo. Nunca tapa el vídeo y desaparece
 * en Picture-in-Picture. No hay intersticiales ni anuncios a pantalla completa.
 */
@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    val controller = LocalAdsController.current ?: return
    val ready by controller.adsReady.collectAsStateWithLifecycle()
    if (!ready || rememberIsInPipMode()) return

    BoxWithConstraints(modifier = modifier.fillMaxWidth().navigationBarsPadding()) {
        val widthDp = maxWidth.value.toInt()
        val lifecycleOwner = LocalLifecycleOwner.current
        var adView by remember { mutableStateOf<AdView?>(null) }

        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { context ->
                AdView(context).apply {
                    adUnitId = BuildConfig.ADMOB_BANNER_ID
                    setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
                    loadAd(AdRequest.Builder().build())
                }.also { adView = it }
            },
        )

        DisposableEffect(lifecycleOwner, adView) {
            val view = adView
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> view?.resume()
                    Lifecycle.Event.ON_PAUSE -> view?.pause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                view?.destroy()
            }
        }
    }
}

@Composable
private fun rememberIsInPipMode(): Boolean {
    val activity = LocalActivity.current as? ComponentActivity ?: return false
    var inPip by remember { mutableStateOf(activity.isInPictureInPictureMode) }
    DisposableEffect(activity) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { inPip = it.isInPictureInPictureMode }
        activity.addOnPictureInPictureModeChangedListener(listener)
        onDispose { activity.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return inPip
}
