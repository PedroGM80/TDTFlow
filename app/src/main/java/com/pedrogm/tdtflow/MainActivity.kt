package com.pedrogm.tdtflow

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.compose.runtime.CompositionLocalProvider
import com.pedrogm.tdtflow.ads.AdsController
import com.pedrogm.tdtflow.ads.LocalAdsController
import com.pedrogm.tdtflow.analytics.FormFactor
import com.pedrogm.tdtflow.analytics.Telemetry
import com.pedrogm.tdtflow.navigation.AppNavGraph
import com.pedrogm.tdtflow.ui.TdtViewModel
import com.pedrogm.tdtflow.ui.options.OptionsMenuViewModel
import com.pedrogm.tdtflow.ui.util.keepScreenOnWhile
import com.pedrogm.tdtflow.player.PlayerState
import com.pedrogm.tdtflow.util.ReviewPrompter
import com.pedrogm.tdtflow.util.ShareLinks
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
@androidx.annotation.OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {

    private val viewModel: TdtViewModel by viewModels()
    private val optionsViewModel: OptionsMenuViewModel by viewModels()

    @Inject
    lateinit var adsController: AdsController

    @Inject lateinit var telemetry: Telemetry

    @Inject lateinit var interstitialAds: com.pedrogm.tdtflow.ads.InterstitialAds

    /** Cuándo se fue la app a segundo plano: al volver tras un rato cuenta como un uso nuevo. */
    private var stoppedAtMs = 0L

    private val isInPip = mutableStateOf(false)

    /** PiP only makes sense for local video: never for radio or while casting. */
    private var canEnterPip = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uiMode = resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        // Some TV boxes (e.g. Xiaomi Mi Box with certain launchers) don't report TV ui mode,
        // so also check for the leanback feature.
        val isTv = uiMode == Configuration.UI_MODE_TYPE_TELEVISION ||
            packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        if (isTv) {
            startActivity(Intent(this, TvActivity::class.java))
            finish()
            return
        }
        telemetry.setFormFactor(
            if (resources.configuration.smallestScreenWidthDp >= 600) FormFactor.TABLET else FormFactor.PHONE
        )
        enableEdgeToEdge()
        observePipEligibility()
        observeReviewMoments()
        keepScreenOnWhile(viewModel.uiState.map { it.isWatchingVideo })
        adsController.gather(this, lifecycleScope)
        observeChannelChangesForAds()
        if (savedInstanceState == null) openSharedChannel(intent)
        setContent {
            CompositionLocalProvider(LocalAdsController provides adsController) {
                com.pedrogm.tdtflow.ui.components.TeckelSoftSplashHost {
                    com.pedrogm.tdtflow.ui.components.TdtAppScaffold(optionsViewModel = optionsViewModel) {
                        AppNavGraph(
                            viewModel = viewModel,
                            optionsViewModel = optionsViewModel,
                            onExit = {
                                viewModel.onIntent(com.pedrogm.tdtflow.ui.TdtIntent.StopPlayback)
                                finishAndRemoveTask()
                            },
                            isInPictureInPicture = isInPip.value,
                            onScreenView = telemetry::logScreen
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openSharedChannel(intent)
    }

    /** Reproduce el canal de un enlace compartido (tdtflow://channel?c=<nombre>). */
    private fun openSharedChannel(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != ShareLinks.DEEP_LINK_SCHEME || data.host != ShareLinks.DEEP_LINK_HOST) return
        val name = data.getQueryParameter(ShareLinks.CHANNEL_PARAM)?.takeIf { it.isNotBlank() } ?: return
        viewModel.onIntent(com.pedrogm.tdtflow.ui.TdtIntent.OpenChannelByName(name))
    }

    /** Cuenta los canales que llegan a reproducirse y pide la valoración al cerrar el reproductor. */
    private fun observeReviewMoments() {
        val reviewPrompter = ReviewPrompter(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                var lastCountedUrl: String? = null
                var hadChannel = false
                viewModel.uiState
                    .map { it.currentChannel?.url to (it.playerState == PlayerState.PLAYING) }
                    .distinctUntilChanged()
                    .collect { (url, isPlaying) ->
                        if (isPlaying && url != lastCountedUrl) {
                            lastCountedUrl = url
                            reviewPrompter.onChannelPlaying()
                        }
                        if (url == null && hadChannel) reviewPrompter.onPlayerClosed()
                        hadChannel = url != null
                        if (url == null) lastCountedUrl = null
                    }
            }
        }
    }

    /**
     * Intersticial al cambiar de un canal a otro (pausa natural). Nunca al abrir el primer canal,
     * en imagen en imagen ni mientras se envía a la tele. Las reglas de frecuencia están en
     * InterstitialPolicy (días de gracia, minutos de gracia por uso, uno cada 10 min, 4 al día).
     */
    private fun observeChannelChangesForAds() {
        lifecycleScope.launch {
            adsController.adsReady.collect { ready -> if (ready) interstitialAds.enable() }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                var previousUrl: String? = null
                viewModel.uiState
                    .map { it.currentChannel?.url }
                    .distinctUntilChanged()
                    .collect { url ->
                        val switched = previousUrl != null && url != null && url != previousUrl
                        previousUrl = url
                        val casting = viewModel.player?.isCastActiveFlow?.value == true
                        if (switched && !isInPip.value && !casting) {
                            interstitialAds.onChannelChanged(
                                activity = this@MainActivity,
                                onPause = { viewModel.player?.pause() },
                                onResume = { viewModel.player?.resume() },
                            )
                        }
                    }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (stoppedAtMs > 0L && System.currentTimeMillis() - stoppedAtMs > NEW_SESSION_AFTER_MS) {
            interstitialAds.onSessionStart()
        }
    }

    override fun onStop() {
        super.onStop()
        stoppedAtMs = System.currentTimeMillis()
    }

    private fun observePipEligibility() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState
                    .map { state ->
                        val channel = state.currentChannel
                        channel != null && !channel.isRadio &&
                            viewModel.player?.isCastActiveFlow?.value != true
                    }
                    .distinctUntilChanged()
                    .collect { eligible ->
                        canEnterPip = eligible
                        // On Android 12+ the system enters PiP automatically on Home/gesture
                        // only while auto-enter is enabled, so keep it in sync with playback.
                        setPictureInPictureParams(buildPipParams(autoEnter = eligible))
                    }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildPipParams(autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Android 8–11 have no auto-enter: enter PiP manually when leaving with video playing.
        if (canEnterPip && Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            enterPictureInPictureMode(buildPipParams(autoEnter = false))
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPip.value = isInPictureInPictureMode
    }

    private companion object {
        /** Volver tras más de 30 min fuera cuenta como un uso nuevo de la app. */
        const val NEW_SESSION_AFTER_MS = 30L * 60 * 1000
    }
}
