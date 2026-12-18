package com.pedrogm.tdtflow.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Lucide
import com.pedrogm.tdtflow.R
import com.pedrogm.tdtflow.domain.model.Channel
import com.pedrogm.tdtflow.domain.model.GuideEntry
import com.pedrogm.tdtflow.domain.model.Program
import com.pedrogm.tdtflow.domain.model.progress
import com.pedrogm.tdtflow.ui.components.LogoImage
import com.pedrogm.tdtflow.ui.components.ProgramScheduleDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Guía de programación de todos los canales: lo que emiten ahora y lo siguiente.
 * Al tocar un canal se abre su programación del día, desde donde se puede ver.
 * Sirve para móvil y TV: las filas son enfocables con el mando.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideScreen(
    channels: List<Channel>,
    onWatch: (Channel) -> Unit,
    onBack: () -> Unit,
    viewModel: GuideViewModel = hiltViewModel(),
) {
    LaunchedEffect(channels) { viewModel.load(channels) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedEpgId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = state.entries.firstOrNull { it.channel.epgId == selectedEpgId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.guide_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Lucide.ArrowLeft, contentDescription = stringResource(R.string.back_description))
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.entries.isEmpty() -> Text(
                    text = stringResource(R.string.guide_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center).padding(dimensionResource(R.dimen.padding_large))
                )
                else -> GuideList(state.entries, onSelect = { selectedEpgId = it.channel.epgId })
            }
        }
    }

    selected?.let { entry ->
        ProgramScheduleDialog(
            channelName = entry.channel.name,
            isLoading = false,
            schedule = entry.schedule,
            onDismiss = { selectedEpgId = null },
            onWatch = {
                selectedEpgId = null
                onWatch(entry.channel)
            }
        )
    }
}

@Composable
private fun GuideList(entries: List<GuideEntry>, onSelect: (GuideEntry) -> Unit) {
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = dimensionResource(R.dimen.padding_large),
            vertical = dimensionResource(R.dimen.spacing_small)
        ),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
    ) {
        items(entries, key = { it.channel.epgId }) { entry ->
            GuideRow(entry, timeFormat, onClick = { onSelect(entry) })
        }
    }
}

@Composable
private fun GuideRow(entry: GuideEntry, timeFormat: SimpleDateFormat, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(dimensionResource(R.dimen.radius_large))
    val background = if (focused) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(background, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(dimensionResource(R.dimen.spacing_medium))
    ) {
        LogoImage(
            logo = entry.channel.logo,
            name = entry.channel.name,
            category = entry.channel.category,
            modifier = Modifier.size(dimensionResource(R.dimen.icon_size_card_logo))
        )
        Spacer(Modifier.width(dimensionResource(R.dimen.spacing_medium)))
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.channel.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            entry.now?.let { NowLine(it, timeFormat) }
            entry.next?.let { next ->
                Text(
                    text = stringResource(
                        R.string.guide_next,
                        timeFormat.format(Date(next.startTime)),
                        next.title
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NowLine(program: Program, timeFormat: SimpleDateFormat) {
    Text(
        text = program.title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "${timeFormat.format(Date(program.startTime))} - ${timeFormat.format(Date(program.endTime))}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(dimensionResource(R.dimen.spacing_small)))
        LinearProgressIndicator(
            progress = { program.progress() },
            modifier = Modifier.weight(1f)
        )
    }
}
