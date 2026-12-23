package com.pedrogm.tdtflow.ui.options.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.pedrogm.tdtflow.R
import com.pedrogm.tdtflow.util.OtherApps
import com.pedrogm.tdtflow.util.openStorePage

/** Enlaces a las otras apps de TeckelSoft. */
@Composable
internal fun MoreAppsSection() {
    val context = LocalContext.current
    Column {
        Text(
            text = stringResource(R.string.options_more_apps),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = dimensionResource(R.dimen.spacing_small))
        )
        OtherApps.all.forEach { app ->
            Text(
                text = app.name,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { context.openStorePage(app) }
                    .padding(vertical = dimensionResource(R.dimen.spacing_small))
            )
        }
    }
}
