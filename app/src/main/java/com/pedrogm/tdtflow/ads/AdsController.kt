package com.pedrogm.tdtflow.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Consentimiento RGPD (UMP de Google) e inicio del SDK de anuncios.
 *
 * Solo se usa en móvil: en Android TV no se muestran anuncios. Hasta que el
 * usuario no haya respondido (o no haga falta preguntar) no se pide ningún anuncio.
 */
@Singleton
class AdsController @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val appContext = context.applicationContext
    private val consent: ConsentInformation = UserMessagingPlatform.getConsentInformation(appContext)
    private val started = AtomicBoolean(false)

    private val _adsReady = MutableStateFlow(false)

    /** true cuando ya se pueden pedir anuncios. */
    val adsReady: StateFlow<Boolean> = _adsReady.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)

    /** true si hay que ofrecer al usuario cambiar su elección de privacidad. */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    fun gather(activity: Activity, scope: CoroutineScope) {
        updatePrivacyOptions()
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    updatePrivacyOptions()
                    startIfAllowed(scope)
                }
            },
            { startIfAllowed(scope) }, // sin red: vale el consentimiento guardado
        )
        startIfAllowed(scope)
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { updatePrivacyOptions() }
    }

    private fun updatePrivacyOptions() {
        _privacyOptionsRequired.value =
            consent.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    private fun startIfAllowed(scope: CoroutineScope) {
        if (!consent.canRequestAds() || !started.compareAndSet(false, true)) return
        scope.launch {
            // Google recomienda iniciar el SDK fuera del hilo principal.
            withContext(Dispatchers.IO) { MobileAds.initialize(appContext) }
            _adsReady.value = true
        }
    }
}
