package com.pedrogm.tdtflow.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.pedrogm.tdtflow.R
import com.pedrogm.tdtflow.analytics.NoOpTelemetry
import com.pedrogm.tdtflow.analytics.Telemetry
import com.pedrogm.tdtflow.domain.ChannelFilterLogic
import com.pedrogm.tdtflow.domain.model.Channel
import com.pedrogm.tdtflow.domain.model.ChannelCategory
import com.pedrogm.tdtflow.domain.tracker.BrokenChannelTracker
import com.pedrogm.tdtflow.domain.usecase.GetChannelsUseCase
import com.pedrogm.tdtflow.player.PlayerState
import com.pedrogm.tdtflow.player.TdtPlayer
import com.pedrogm.tdtflow.util.Constants
import com.pedrogm.tdtflow.util.TimeConstants
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
@UnstableApi
class TdtViewModel(
    private val getChannelsUseCase: GetChannelsUseCase,
    private val brokenChannelTracker: BrokenChannelTracker,
    private val loadError: (Throwable) -> String,
    /** Traduce el error técnico del reproductor a un mensaje para el usuario. */
    private val playbackError: (String) -> String = { it },
    /** Factory receives the ViewModel's coroutine scope so PlayerController can launch jobs. */
    private val playerControllerFactory: (CoroutineScope) -> PlayerController,
    private val telemetry: Telemetry = NoOpTelemetry,
    ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val searchDebounceMs: Long = TimeConstants.SEARCH_DEBOUNCE_MS
) : ViewModel() {

    @Inject constructor(
        getChannelsUseCase: GetChannelsUseCase,
        brokenChannelTracker: BrokenChannelTracker,
        tdtPlayer: TdtPlayer,
        telemetry: Telemetry,
        @ApplicationContext context: Context
    ) : this(
        getChannelsUseCase = getChannelsUseCase,
        brokenChannelTracker = brokenChannelTracker,
        loadError = { e ->
            context.getString(R.string.error_loading_channels, e.localizedMessage ?: context.getString(R.string.unknown_error))
        },
        playbackError = { context.getString(R.string.channel_not_available) },
        playerControllerFactory = { scope ->
            PlayerController(
                playerFactory = { tdtPlayer },
                brokenChannelTracker = brokenChannelTracker,
                context = context,
                scope = scope
            )
        },
        telemetry = telemetry
    )

    // PlayerController is created here so it receives the live viewModelScope
    private val playerController: PlayerController = playerControllerFactory(viewModelScope)

    // ── Flujos fuente ───────────────────────────────────────────────

    private val _channels = MutableStateFlow<List<Channel>>(emptyList())
    private val _selectedCategory = MutableStateFlow<ChannelCategory?>(null)
    private val _searchQuery = MutableStateFlow(Constants.EMPTY_STRING)
    private val _isLoading = MutableStateFlow(true)
    private val _error = MutableStateFlow<String?>(null)
    private val _showBrokenChannels = MutableStateFlow(false)

    private var loadJob: Job? = null

    /** Canal pedido por un enlace compartido antes de que la lista termine de cargar. */
    private var pendingChannelName: String? = null

    // ── Flow derivado: búsqueda con debounce ────────────────────────

    @OptIn(FlowPreview::class)
    private val debouncedQuery: Flow<String> = _searchQuery
        .debounce { query ->
            // No delay for empty query (initial state) to avoid showing "No channels found" flicker
            if (query.isEmpty()) 0L else searchDebounceMs
        }
        .distinctUntilChanged()

    // ── Flow derivado: canales filtrados ─────────────────────────────

    private val _filteredChannels: StateFlow<List<Channel>> = combine(
        _channels,
        _selectedCategory,
        debouncedQuery,
        brokenChannelTracker.brokenUrls,
        _showBrokenChannels
    ) { channels, category, query, brokenUrls, showBroken ->
        ChannelFilterLogic.applyFilters(
            channels = channels,
            category = category,
            query = query,
            brokenUrls = brokenUrls,
            showBroken = showBroken
        )
    }
        .flowOn(ioDispatcher)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(TimeConstants.FLOW_SUBSCRIPTION_TIMEOUT_MS),
            initialValue = emptyList()
        )

    // ── Estado UI combinado ─────────────────────────────────────────

    val uiState: StateFlow<TdtUiState> = combine(
        _filteredChannels,
        playerController.currentChannel,
        _selectedCategory,
        _searchQuery,
        _isLoading,
        _channels,
        _error,
        brokenChannelTracker.brokenUrls,
        _showBrokenChannels,
        playerController.playerState
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val filtered = args[0] as List<Channel>
        val current = args[1] as Channel?
        val category = args[2] as ChannelCategory?
        val query = args[3] as String
        val loading = args[4] as Boolean
        @Suppress("UNCHECKED_CAST")
        val channels = args[5] as List<Channel>
        val error = args[6] as String?
        @Suppress("UNCHECKED_CAST")
        val brokenUrls = args[7] as Set<String>
        val showBroken = args[8] as Boolean
        val playerState = args[9] as PlayerState

        TdtUiState(
            channels = channels,
            filteredChannels = filtered,
            currentChannel = current,
            selectedCategory = category,
            searchQuery = query,
            isLoading = loading,
            isPlaying = current != null,
            error = error,
            brokenChannelsCount = brokenUrls.size,
            showBrokenChannels = showBroken,
            playerState = playerState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(TimeConstants.FLOW_SUBSCRIPTION_TIMEOUT_MS),
        initialValue = TdtUiState()
    )

    /** Exposed so the UI can bind the ExoPlayer surface. */
    val player: TdtPlayer? get() = playerController.player

    // Flows filtrados para recomposición selectiva
    val currentChannel: StateFlow<Channel?> = playerController.currentChannel
    val playerState: StateFlow<PlayerState> = playerController.playerState

    init {
        loadChannels()
        // Forward player errors into the shared _error state
        playerController.playerError
            .filterNotNull()
            .onEach {
                _error.value = playbackError(it)
                telemetry.logPlaybackError(playerController.currentChannel.value, it)
            }
            .launchIn(viewModelScope)
        playerController.currentChannel
            .onEach { telemetry.setCurrentChannel(it) }
            .launchIn(viewModelScope)
        debouncedQuery
            .filter { it.trim().length >= MIN_SEARCH_LENGTH_TO_LOG }
            .onEach { telemetry.logSearch(it.trim()) }
            .launchIn(viewModelScope)
    }

    // ── Punto de entrada MVI ────────────────────────────────────────

    fun onIntent(intent: TdtIntent) {
        when (intent) {
            is TdtIntent.SelectChannel -> selectChannel(intent.channel)
            is TdtIntent.OpenChannelByName -> openChannelByName(intent.name)
            is TdtIntent.FilterByCategory -> filterByCategory(intent.category)
            is TdtIntent.Search -> search(intent.query)
            is TdtIntent.StopPlayback -> playerController.stop()
            is TdtIntent.DismissError -> dismissError()
            is TdtIntent.Retry -> retry()
            is TdtIntent.ToggleShowBrokenChannels -> toggleShowBrokenChannels()
            is TdtIntent.RevalidateChannels -> revalidateChannels()
            is TdtIntent.RetryBrokenChannel -> retryBrokenChannel(intent.channel)
            is TdtIntent.PausePlayer -> playerController.pause()
            is TdtIntent.SeekRelative -> playerController.seekRelative(intent.offsetMs)
            is TdtIntent.NextChannel -> navigateChannel(1)
            is TdtIntent.PreviousChannel -> navigateChannel(-1)
        }
    }

    // ── Acciones ────────────────────────────────────────────────────

    private fun loadChannels() {
        brokenChannelTracker.clearIfExpired()
        loadJob?.cancel()
        loadJob = getChannelsUseCase()
            .onStart {
                _isLoading.value = true
                _error.value = null
            }
            .catch { e ->
                _error.value = loadError(e)
            }
            .onCompletion {
                _isLoading.value = false
            }
            .onEach { channels ->
                _channels.value = channels
                playPendingChannel()
            }
            .launchIn(viewModelScope)
    }

    private fun selectChannel(channel: Channel) {
        _error.value = null
        brokenChannelTracker.clearIfExpired()
        playerController.selectChannel(channel)
        telemetry.logChannelPlay(channel, isCasting = playerController.player?.isCastActiveFlow?.value == true)
    }

    private fun openChannelByName(name: String) {
        pendingChannelName = name
        playPendingChannel()
    }

    private fun playPendingChannel() {
        val name = pendingChannelName ?: return
        val channel = _channels.value.findByName(name) ?: return
        pendingChannelName = null
        selectChannel(channel)
    }

    private fun filterByCategory(category: ChannelCategory?) {
        _selectedCategory.value = category
    }

    private fun search(query: String) {
        _searchQuery.value = query
    }

    private fun dismissError() {
        _error.value = null
    }

    private fun retry() {
        loadChannels()
    }

    private fun toggleShowBrokenChannels() {
        _showBrokenChannels.update { !it }
    }

    private fun revalidateChannels() {
        brokenChannelTracker.clearAll()
        _showBrokenChannels.value = false
    }

    private fun retryBrokenChannel(channel: Channel) {
        brokenChannelTracker.unmarkAsBroken(channel.url)
    }

    private fun navigateChannel(delta: Int) {
        val state = uiState.value
        val current = state.currentChannel ?: return
        state.channels.adjacentTo(current, state.filteredChannels, delta)?.let(::selectChannel)
    }

    override fun onCleared() {
        loadJob?.cancel()
        playerController.release()
    }

    private companion object {
        const val MIN_SEARCH_LENGTH_TO_LOG = 2
    }
}

internal fun List<Channel>.findByName(name: String): Channel? =
    firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

/**
 * Canal contiguo a [current] dentro de [visible]. Si [current] ya no está en [visible]
 * (al fallar se marca como roto y se oculta), se parte de su posición en la lista completa,
 * para que cambiar de canal siga funcionando después de un error.
 */
internal fun List<Channel>.adjacentTo(current: Channel, visible: List<Channel>, delta: Int): Channel? {
    val visibleIndex = visible.indexOfFirst { it.url == current.url }
    if (visibleIndex != -1) return visible[(visibleIndex + delta).mod(visible.size)]

    val origin = indexOfFirst { it.url == current.url }
    if (origin == -1) return visible.firstOrNull()

    val visibleUrls = visible.mapTo(HashSet()) { it.url }
    return (1 until size).asSequence()
        .map { step -> this[(origin + delta * step).mod(size)] }
        .firstOrNull { it.url in visibleUrls }
}
