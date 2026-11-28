package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChannelItemEntity
import com.example.data.local.OttDatabase
import com.example.data.local.OttSourceType
import com.example.data.local.PlayerPreferences
import com.example.data.local.SavedSourceEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.network.LinkResolutionResult
import com.example.data.network.LinkResolver
import com.example.data.repository.OttRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PlaybackLaunchEvent {
  data class OpenNativePlayer(
    val title: String,
    val streamUrl: String,
    val userAgent: String? = null,
    val referrer: String? = null,
    val isLive: Boolean = true,
    val startPositionMs: Long = 0L,
  ) : PlaybackLaunchEvent

  data class OpenWebPortal(
    val title: String,
    val url: String,
  ) : PlaybackLaunchEvent
}

data class OttUiState(
  val urlInput: String = PlayerPreferences.DEFAULT_OTT_URL,
  val activeSource: SavedSourceEntity? = null,
  val sources: List<SavedSourceEntity> = emptyList(),
  val allChannelsForSource: List<ChannelItemEntity> = emptyList(),
  val filteredChannels: List<ChannelItemEntity> = emptyList(),
  val categories: List<String> = listOf("Semua"),
  val selectedCategory: String = "Semua",
  val searchQuery: String = "",
  val favorites: List<ChannelItemEntity> = emptyList(),
  val recents: List<ChannelItemEntity> = emptyList(),
  val isResolving: Boolean = false,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val canFallbackToWebMode: Boolean = false,
  val preferences: PlayerPreferences = PlayerPreferences(),
)

class OttViewModel(application: Application) : AndroidViewModel(application) {
  private val database = OttDatabase.getInstance(application)
  private val preferencesRepo = UserPreferencesRepository(application)
  private val linkResolver = LinkResolver()
  val repository = OttRepository(database.ottDao(), preferencesRepo, linkResolver)

  private val urlInput = MutableStateFlow(PlayerPreferences.DEFAULT_OTT_URL)
  private val selectedCategory = MutableStateFlow("Semua")
  private val searchQuery = MutableStateFlow("")
  private val isResolving = MutableStateFlow(false)
  private val statusMessage = MutableStateFlow<String?>(null)
  private val errorMessage = MutableStateFlow<String?>(null)
  private val canFallbackToWebMode = MutableStateFlow(false)

  private val _launchEvents = MutableSharedFlow<PlaybackLaunchEvent>(extraBufferCapacity = 4)
  val launchEvents: SharedFlow<PlaybackLaunchEvent> = _launchEvents.asSharedFlow()

  @OptIn(ExperimentalCoroutinesApi::class)
  private val activeSourceFlow =
    combine(repository.sources, repository.preferences) { sources, prefs ->
      sources.find { it.url == prefs.activeSourceUrl } ?: sources.firstOrNull()
    }

  @OptIn(ExperimentalCoroutinesApi::class)
  private val activeChannelsFlow =
    activeSourceFlow.flatMapLatest { source ->
      if (source == null) flowOf(emptyList()) else repository.observeChannelsBySourceId(source.id)
    }

  private val baseDataFlow =
    combine(
      repository.sources,
      activeSourceFlow,
      activeChannelsFlow,
      repository.favorites,
      repository.recents,
    ) { sources, activeSource, channels, favorites, recents ->
      BaseOttData(sources, activeSource, channels, favorites, recents)
    }

  private val filterControlFlow =
    combine(urlInput, selectedCategory, searchQuery, repository.preferences) {
      input,
      category,
      query,
      prefs ->
      FilterControls(input, category, query, prefs)
    }

  private val resolvingStatusFlow =
    combine(isResolving, statusMessage, errorMessage, canFallbackToWebMode) {
      resolving,
      status,
      error,
      webFallback ->
      ResolvingStatus(resolving, status, error, webFallback)
    }

  val uiState: StateFlow<OttUiState> =
    combine(baseDataFlow, filterControlFlow, resolvingStatusFlow) { base, filters, status ->
        val distinctCategories =
          listOf("Semua") + base.channels.map { it.groupTitle }.distinct().sorted()
        val effectiveCategory =
          if (filters.selectedCategory in distinctCategories) filters.selectedCategory else "Semua"

        val filtered =
          base.channels.filter { channel ->
            val matchesCategory =
              effectiveCategory == "Semua" || channel.groupTitle == effectiveCategory
            val matchesQuery =
              filters.searchQuery.isBlank() ||
                channel.title.contains(filters.searchQuery, ignoreCase = true) ||
                channel.groupTitle.contains(filters.searchQuery, ignoreCase = true)
            matchesCategory && matchesQuery
          }

        OttUiState(
          urlInput = filters.urlInput,
          activeSource = base.activeSource,
          sources = base.sources,
          allChannelsForSource = base.channels,
          filteredChannels = filtered,
          categories = distinctCategories,
          selectedCategory = effectiveCategory,
          searchQuery = filters.searchQuery,
          favorites = base.favorites,
          recents = base.recents,
          isResolving = status.isResolving,
          statusMessage = status.statusMessage,
          errorMessage = status.errorMessage,
          canFallbackToWebMode = status.canFallbackToWebMode,
          preferences = filters.preferences,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = OttUiState(),
      )

  init {
    viewModelScope.launch {
      repository.ensureDefaultSourceSeeded()
      val activeUrl = repository.preferences.first().activeSourceUrl
      urlInput.value = activeUrl
      resolveAndLoadLink(activeUrl, autoLaunchDirect = false)
    }
  }

  fun onUrlInputChanged(value: String) {
    urlInput.value = value
    errorMessage.value = null
  }

  fun onCategorySelected(category: String) {
    selectedCategory.value = category
  }

  fun onSearchQueryChanged(query: String) {
    searchQuery.value = query
  }

  fun resolveAndLoadLink(
    rawUrl: String = urlInput.value,
    customTitle: String? = null,
    autoLaunchDirect: Boolean = true,
  ) {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) {
      errorMessage.value = "Masukkan URL OTT, M3U, atau tautan streaming terlebih dahulu."
      return
    }
    urlInput.value = LinkResolver.normalizeUrl(trimmed)

    viewModelScope.launch {
      isResolving.value = true
      errorMessage.value = null
      statusMessage.value = "Menganalisis tautan OTT..."
      canFallbackToWebMode.value = false
      selectedCategory.value = "Semua"

      when (val result = repository.resolveAndSaveLink(trimmed, customTitle)) {
        is LinkResolutionResult.Playlist -> {
          statusMessage.value = "${result.channels.size} saluran dimuat dari ${result.sourceTitle}"
        }
        is LinkResolutionResult.DirectStream -> {
          statusMessage.value = "Stream langsung siap diputar"
          if (autoLaunchDirect) {
            _launchEvents.tryEmit(
              PlaybackLaunchEvent.OpenNativePlayer(
                title = customTitle ?: result.sourceTitle,
                streamUrl = result.streamUrl,
                isLive = result.isLive,
              )
            )
          }
        }
        is LinkResolutionResult.WebPortal -> {
          statusMessage.value =
            if (result.extractedStreams.isNotEmpty()) {
              "Portal web dimuat + ${result.extractedStreams.size} stream ditemukan"
            } else {
              "Terdeteksi sebagai Portal Web OTT (${result.sourceTitle})"
            }
          if (autoLaunchDirect && result.extractedStreams.isEmpty()) {
            _launchEvents.tryEmit(
              PlaybackLaunchEvent.OpenWebPortal(
                title = customTitle ?: result.sourceTitle,
                url = result.resolvedUrl,
              )
            )
          }
        }
        is LinkResolutionResult.Failure -> {
          statusMessage.value = null
          errorMessage.value = result.message
          canFallbackToWebMode.value = result.canTryWebMode
        }
      }
      isResolving.value = false
    }
  }

  fun selectSource(source: SavedSourceEntity) {
    viewModelScope.launch {
      repository.selectActiveSource(source)
      urlInput.value = source.url
      selectedCategory.value = "Semua"
      if (source.itemCount == 0 && source.sourceType != OttSourceType.WEB_PORTAL.name) {
        resolveAndLoadLink(source.url, autoLaunchDirect = false)
      }
    }
  }

  fun deleteSource(source: SavedSourceEntity) {
    viewModelScope.launch { repository.deleteSource(source) }
  }

  fun copyM3uPlaylistForSource(source: SavedSourceEntity, onReady: (String) -> Unit) {
    viewModelScope.launch {
      val m3uText = repository.buildM3uPlaylistText(source.id)
      onReady(m3uText.ifBlank { source.resolvedUrl })
    }
  }

  fun toggleFavorite(channel: ChannelItemEntity) {
    viewModelScope.launch { repository.toggleFavorite(channel) }
  }

  fun playChannel(channel: ChannelItemEntity) {
    viewModelScope.launch {
      repository.recordWatchProgress(channel.streamUrl, channel.lastPositionMs, channel.durationMs)
    }
    _launchEvents.tryEmit(
      PlaybackLaunchEvent.OpenNativePlayer(
        title = channel.title,
        streamUrl = channel.streamUrl,
        userAgent = channel.userAgent,
        referrer = channel.referrer,
        isLive = channel.isLive,
        startPositionMs = if (!channel.isLive && channel.lastPositionMs > 5000L) channel.lastPositionMs else 0L,
      )
    )
  }

  fun openActiveSourceInWebPortal() {
    val active = uiState.value.activeSource
    val url = active?.resolvedUrl ?: LinkResolver.normalizeUrl(urlInput.value)
    val title = active?.title ?: LinkResolver.deriveSourceTitle(url)
    _launchEvents.tryEmit(PlaybackLaunchEvent.OpenWebPortal(title = title, url = url))
  }

  fun openUrlInWebPortal(title: String, url: String) {
    _launchEvents.tryEmit(
      PlaybackLaunchEvent.OpenWebPortal(title = title, url = LinkResolver.normalizeUrl(url))
    )
  }

  fun onWebStreamSniffed(title: String, streamUrl: String, sourceUrl: String) {
    viewModelScope.launch {
      repository.saveDetectedStreamFromWeb(title, streamUrl, sourceUrl)
    }
  }

  fun savePlaybackProgress(streamUrl: String, positionMs: Long, durationMs: Long) {
    viewModelScope.launch {
      repository.recordWatchProgress(streamUrl, positionMs, durationMs)
    }
  }

  fun updateResizeMode(index: Int) {
    viewModelScope.launch { repository.setResizeModeIndex(index) }
  }

  fun updatePlaybackSpeed(speed: Float) {
    viewModelScope.launch { repository.setPlaybackSpeed(speed) }
  }

  fun toggleAdBlock() {
    viewModelScope.launch {
      repository.setAdBlockEnabled(!uiState.value.preferences.adBlockEnabled)
    }
  }

  private data class BaseOttData(
    val sources: List<SavedSourceEntity>,
    val activeSource: SavedSourceEntity?,
    val channels: List<ChannelItemEntity>,
    val favorites: List<ChannelItemEntity>,
    val recents: List<ChannelItemEntity>,
  )

  private data class FilterControls(
    val urlInput: String,
    val selectedCategory: String,
    val searchQuery: String,
    val preferences: PlayerPreferences,
  )

  private data class ResolvingStatus(
    val isResolving: Boolean,
    val statusMessage: String?,
    val errorMessage: String?,
    val canFallbackToWebMode: Boolean,
  )
}
