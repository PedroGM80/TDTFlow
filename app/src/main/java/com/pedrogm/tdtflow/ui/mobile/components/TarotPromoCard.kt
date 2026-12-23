package com.pedrogm.tdtflow.ui.mobile.components

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.pedrogm.tdtflow.R
import com.pedrogm.tdtflow.util.OtherApps
import com.pedrogm.tdtflow.util.openStorePage

private const val PREFS_NAME = "promo"
private const val KEY_TAROT_DISMISSED = "tarot_dismissed"

/** Tarjeta que recomienda Tarot Gitano; una vez cerrada no vuelve a salir. */
@Composable
internal fun TarotPromoCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    var dismissed by remember { mutableStateOf(prefs.getBoolean(KEY_TAROT_DISMISSED, false)) }
    if (dismissed) return

    Card(
        onClick = { context.openStorePage(OtherApps.tarot) },
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = dimensionResource(R.dimen.spacing_medium),
                vertical = dimensionResource(R.dimen.spacing_tiny)
            )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(dimensionResource(R.dimen.spacing_medium))
            ) {
                Text(stringResource(R.string.promo_tarot_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.promo_tarot_text), style = MaterialTheme.typography.bodySmall)
            }
            IconButton(
                onClick = {
                    prefs.edit { putBoolean(KEY_TAROT_DISMISSED, true) }
                    dismissed = true
                }
            ) {
                Icon(Lucide.X, contentDescription = stringResource(R.string.promo_dismiss))
            }
        }
    }
}
