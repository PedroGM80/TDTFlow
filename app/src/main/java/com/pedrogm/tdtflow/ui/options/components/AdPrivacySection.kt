package com.pedrogm.tdtflow.ui.options.components

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pedrogm.tdtflow.R
import com.pedrogm.tdtflow.ads.LocalAdsController

/** Botón para cambiar el consentimiento de anuncios (solo si la ley lo exige). */
@Composable
internal fun AdPrivacySection() {
    val controller = LocalAdsController.current ?: return
    val activity = LocalActivity.current ?: return
    val required by controller.privacyOptionsRequired.collectAsStateWithLifecycle()
    if (!required) return

    HorizontalDivider(modifier = Modifier.padding(vertical = dimensionResource(R.dimen.spacing_medium)))
    TextButton(onClick = { controller.showPrivacyOptions(activity) }) {
        Text(stringResource(R.string.options_ad_privacy))
    }
}
