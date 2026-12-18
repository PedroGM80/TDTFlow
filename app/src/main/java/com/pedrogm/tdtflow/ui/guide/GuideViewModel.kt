package com.pedrogm.tdtflow.ui.guide

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pedrogm.tdtflow.domain.model.Channel
import com.pedrogm.tdtflow.domain.model.GuideEntry
import com.pedrogm.tdtflow.domain.usecase.GetGuideUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GuideUiState(
    val isLoading: Boolean = true,
    val entries: List<GuideEntry> = emptyList(),
)

/**
 * Guía de todos los canales. Se recalcula cada minuto para que "ahora" y "a continuación"
 * avancen solos; la programación en sí viene de la caché del repositorio.
 */
@HiltViewModel
class GuideViewModel @Inject constructor(
    private val getGuide: GetGuideUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(GuideUiState())
    val uiState: StateFlow<GuideUiState> = _uiState.asStateFlow()

    private var channels: List<Channel>? = null
    private var refreshJob: Job? = null

    fun load(channels: List<Channel>) {
        if (channels == this.channels) return
        this.channels = channels
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            while (isActive) {
                val entries = try {
                    getGuide(channels, System.currentTimeMillis())
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
                _uiState.update { it.copy(isLoading = false, entries = entries) }
                delay(REFRESH_INTERVAL_MS)
            }
        }
    }

    private companion object {
        const val REFRESH_INTERVAL_MS = 60_000L
    }
}
