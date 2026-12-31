package com.pedrogm.tdtflow.ads

import android.app.Activity
import android.content.Context
import androidx.core.content.edit
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.pedrogm.tdtflow.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Intersticial en la pausa natural de cambiar de canal (solo móvil; en Android TV no hay
 * anuncios). Se precarga uno cuando el SDK está listo; [InterstitialPolicy] decide si toca.
 * Llamar en el hilo principal.
 */
@Singleton
class InterstitialAds @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private var ad: InterstitialAd? = null
    private var loading = false
    private var enabled = false
    private var sessionStartedAtMs = System.currentTimeMillis()

    private val installedAtMs: Long by lazy {
        runCatching {
            appContext.packageManager.getPackageInfo(appContext.packageName, 0).firstInstallTime
        }.getOrDefault(System.currentTimeMillis())
    }

    /** Llamado cuando hay consentimiento y el SDK está iniciado. */
    fun enable() {
        enabled = true
        load()
    }

    /** Empieza un uso de la app: los primeros minutos van siempre sin anuncio. */
    fun onSessionStart() {
        sessionStartedAtMs = System.currentTimeMillis()
    }

    private fun load() {
        if (!enabled || ad != null || loading) return
        loading = true
        InterstitialAd.load(
            appContext,
            BuildConfig.ADMOB_INTERSTITIAL_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(loaded: InterstitialAd) {
                    ad = loaded
                    loading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    ad = null
                    loading = false
                }
            },
        )
    }

    /**
     * El usuario ha cambiado de canal. Si toca y hay anuncio cargado, lo muestra con la tele en
     * pausa ([onPause]) y la reanuda al cerrarlo ([onResume]).
     */
    fun onChannelChanged(activity: Activity, onPause: () -> Unit, onResume: () -> Unit) {
        val current = ad
        if (current == null) {
            load()
            return
        }
        val now = System.currentTimeMillis()
        // Día local como número (sin java.time: la app funciona desde Android 7).
        val today = ((now + TimeZone.getDefault().getOffset(now)) / DAY_MS).toString()
        val shownToday = if (prefs.getString(KEY_DAY, "") == today) prefs.getInt(KEY_DAY_COUNT, 0) else 0
        val show = InterstitialPolicy.shouldShow(
            nowMs = now,
            installedAtMs = installedAtMs,
            sessionStartedAtMs = sessionStartedAtMs,
            lastShownAtMs = prefs.getLong(KEY_LAST_SHOWN, 0L),
            shownToday = shownToday,
        )
        if (!show) {
            load()
            return
        }
        ad = null
        prefs.edit {
            putLong(KEY_LAST_SHOWN, now)
            putString(KEY_DAY, today)
            putInt(KEY_DAY_COUNT, shownToday + 1)
        }
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() = onPause()

            override fun onAdDismissedFullScreenContent() {
                onResume()
                load()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                onResume()
                load()
            }
        }
        current.show(activity)
    }

    private companion object {
        const val PREFS = "interstitial_ads"
        const val KEY_LAST_SHOWN = "last_shown"
        const val KEY_DAY = "day"
        const val KEY_DAY_COUNT = "day_count"
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
