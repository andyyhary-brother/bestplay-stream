package com.example.data.repository

import com.example.data.local.ChannelItemEntity
import com.example.data.local.OttDao
import com.example.data.local.OttSourceType
import com.example.data.local.PlayerPreferences
import com.example.data.local.SavedSourceEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.network.LinkResolutionResult
import com.example.data.network.LinkResolver
import com.example.data.network.M3uParser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

class OttRepository(
  private val ottDao: OttDao,
  private val preferencesRepository: UserPreferencesRepository,
  val linkResolver: LinkResolver,
) {
  val preferences: Flow<PlayerPreferences> = preferencesRepository.preferences
  val sources: Flow<List<SavedSourceEntity>> = ottDao.observeSources()
  val favorites: Flow<List<ChannelItemEntity>> = ottDao.observeFavorites()
  val recents: Flow<List<ChannelItemEntity>> = ottDao.observeRecents()

  @OptIn(ExperimentalCoroutinesApi::class)
  fun observeChannelsForUrl(sourceUrlFlow: Flow<String>): Flow<List<ChannelItemEntity>> {
    return sourceUrlFlow.flatMapLatest { url ->
      val source = ottDao.getSourceByUrl(url)
      if (source == null) {
        flowOf(emptyList())
      } else {
        ottDao.observeChannelsBySource(source.id)
      }
    }
  }

  fun observeChannelsBySourceId(sourceId: Long): Flow<List<ChannelItemEntity>> {
    return ottDao.observeChannelsBySource(sourceId)
  }

  suspend fun ensureDefaultSourceSeeded() {
    val lk21Url = PlayerPreferences.DEFAULT_OTT_URL
    val bestplayUrl = PlayerPreferences.SECONDARY_OTT_URL

    if (ottDao.getSourceByUrl(lk21Url) == null) {
      ottDao.upsertSource(
        SavedSourceEntity(
          title = "LK21 TV13 (Tanpa Iklan)",
          url = lk21Url,
          resolvedUrl = lk21Url,
          sourceType = OttSourceType.WEB_PORTAL.name,
          itemCount = 0,
          isDefault = true,
        )
      )
    }
    if (ottDao.getSourceByUrl(bestplayUrl) == null) {
      ottDao.upsertSource(
        SavedSourceEntity(
          title = "BestPlay Wibowo1525",
          url = bestplayUrl,
          resolvedUrl = bestplayUrl,
          sourceType = OttSourceType.WEB_PORTAL.name,
          itemCount = 0,
          isDefault = false,
        )
      )
    }

    val currentPrefs = preferencesRepository.preferences.first()
    if (!currentPrefs.lk21SeededV2) {
      preferencesRepository.setActiveSourceUrl(lk21Url)
      preferencesRepository.markLk21SeededV2()
    } else if (ottDao.getSourceByUrl(currentPrefs.activeSourceUrl) == null) {
      preferencesRepository.setActiveSourceUrl(lk21Url)
    }
  }

  suspend fun resolveAndSaveLink(rawUrl: String, customTitle: String? = null): LinkResolutionResult {
    val normalizedUrl = LinkResolver.normalizeUrl(rawUrl)
    val result = linkResolver.resolve(normalizedUrl)
    val existing = ottDao.getSourceByUrl(normalizedUrl)

    when (result) {
      is LinkResolutionResult.Playlist -> {
        val sourceId =
          ottDao.upsertSource(
            SavedSourceEntity(
              id = existing?.id ?: 0L,
              title = customTitle?.takeIf { it.isNotBlank() } ?: result.sourceTitle,
              url = normalizedUrl,
              resolvedUrl = result.resolvedUrl,
              sourceType = result.sourceType.name,
              itemCount = result.channels.size,
              lastLoadedAt = System.currentTimeMillis(),
              isDefault = existing?.isDefault ?: (normalizedUrl == PlayerPreferences.DEFAULT_OTT_URL),
            )
          )
        val entities =
          result.channels.map { ch ->
            ChannelItemEntity(
              sourceId = sourceId,
              title = ch.title,
              groupTitle = ch.groupTitle,
              logoUrl = ch.logoUrl,
              streamUrl = ch.streamUrl,
              userAgent = ch.userAgent,
              referrer = ch.referrer,
              isLive = ch.isLive,
            )
          }
        ottDao.replaceChannelsForSource(sourceId, entities)
        preferencesRepository.setActiveSourceUrl(normalizedUrl)
      }
      is LinkResolutionResult.DirectStream -> {
        val sourceId =
          ottDao.upsertSource(
            SavedSourceEntity(
              id = existing?.id ?: 0L,
              title = customTitle?.takeIf { it.isNotBlank() } ?: result.sourceTitle,
              url = normalizedUrl,
              resolvedUrl = result.resolvedUrl,
              sourceType = OttSourceType.DIRECT_STREAM.name,
              itemCount = 1,
              lastLoadedAt = System.currentTimeMillis(),
              isDefault = existing?.isDefault ?: (normalizedUrl == PlayerPreferences.DEFAULT_OTT_URL),
            )
          )
        ottDao.replaceChannelsForSource(
          sourceId,
          listOf(
            ChannelItemEntity(
              sourceId = sourceId,
              title = customTitle?.takeIf { it.isNotBlank() } ?: result.sourceTitle,
              groupTitle = "Stream Langsung",
              logoUrl = null,
              streamUrl = result.streamUrl,
              isLive = result.isLive,
            )
          ),
        )
        preferencesRepository.setActiveSourceUrl(normalizedUrl)
      }
      is LinkResolutionResult.WebPortal -> {
        val sourceId =
          ottDao.upsertSource(
            SavedSourceEntity(
              id = existing?.id ?: 0L,
              title = customTitle?.takeIf { it.isNotBlank() } ?: result.sourceTitle,
              url = normalizedUrl,
              resolvedUrl = result.resolvedUrl,
              sourceType = OttSourceType.WEB_PORTAL.name,
              itemCount = result.extractedStreams.size,
              lastLoadedAt = System.currentTimeMillis(),
              isDefault = existing?.isDefault ?: (normalizedUrl == PlayerPreferences.DEFAULT_OTT_URL),
            )
          )
        val entities =
          result.extractedStreams.map { ch ->
            ChannelItemEntity(
              sourceId = sourceId,
              title = ch.title,
              groupTitle = ch.groupTitle,
              logoUrl = ch.logoUrl,
              streamUrl = ch.streamUrl,
              userAgent = ch.userAgent,
              referrer = ch.referrer,
              isLive = ch.isLive,
            )
          }
        ottDao.replaceChannelsForSource(sourceId, entities)
        preferencesRepository.setActiveSourceUrl(normalizedUrl)
      }
      is LinkResolutionResult.Failure -> {
        // Save the link record if new so user can still open it in Web OTT mode
        if (existing == null && result.canTryWebMode) {
          ottDao.upsertSource(
            SavedSourceEntity(
              title = customTitle?.takeIf { it.isNotBlank() }
                ?: LinkResolver.deriveSourceTitle(normalizedUrl),
              url = normalizedUrl,
              resolvedUrl = normalizedUrl,
              sourceType = OttSourceType.WEB_PORTAL.name,
              itemCount = 0,
              lastLoadedAt = System.currentTimeMillis(),
              isDefault = normalizedUrl == PlayerPreferences.DEFAULT_OTT_URL,
            )
          )
          preferencesRepository.setActiveSourceUrl(normalizedUrl)
        }
      }
    }

    return result
  }

  suspend fun selectActiveSource(source: SavedSourceEntity) {
    preferencesRepository.setActiveSourceUrl(source.url)
  }

  suspend fun deleteSource(source: SavedSourceEntity) {
    if (source.isDefault) return
    ottDao.deleteChannelsForSource(source.id)
    ottDao.deleteSourceById(source.id)
    val current = preferencesRepository.preferences.first().activeSourceUrl
    if (current == source.url) {
      preferencesRepository.setActiveSourceUrl(PlayerPreferences.DEFAULT_OTT_URL)
    }
  }

  suspend fun toggleFavorite(channel: ChannelItemEntity) {
    ottDao.updateFavorite(channel.id, !channel.isFavorite)
  }

  suspend fun recordWatchProgress(
    streamUrl: String,
    positionMs: Long,
    durationMs: Long,
  ) {
    val existing = ottDao.findChannelByStreamUrl(streamUrl) ?: return
    ottDao.updateWatchProgress(
      channelId = existing.id,
      watchedAt = System.currentTimeMillis(),
      positionMs = positionMs,
      durationMs = durationMs,
    )
  }

  suspend fun saveDetectedStreamFromWeb(title: String, streamUrl: String, sourceUrl: String) {
    val source = ottDao.getSourceByUrl(sourceUrl) ?: return
    val existing = ottDao.findChannelByStreamUrl(streamUrl)
    if (existing == null) {
      ottDao.insertChannels(
        listOf(
          ChannelItemEntity(
            sourceId = source.id,
            title = title.ifBlank { M3uParser.deriveNameFromUrl(streamUrl) },
            groupTitle = "Terdeteksi dari Web",
            streamUrl = streamUrl,
            isLive = streamUrl.contains(".m3u8", true) || streamUrl.contains(".mpd", true),
            lastWatchedAt = System.currentTimeMillis(),
          )
        )
      )
      ottDao.upsertSource(source.copy(itemCount = source.itemCount + 1))
    }
  }

  suspend fun buildM3uPlaylistText(sourceId: Long): String {
    val channels = ottDao.getChannelsSnapshot(sourceId)
    if (channels.isEmpty()) return ""
    return buildString {
      appendLine("#EXTM3U")
      channels.forEach { ch ->
        val logoAttr = ch.logoUrl?.takeIf { it.isNotBlank() }?.let { " tvg-logo=\"$it\"" }.orEmpty()
        val groupAttr = " group-title=\"${ch.groupTitle.replace("\"", "'")}\""
        appendLine("#EXTINF:-1$logoAttr$groupAttr,${ch.title}")
        ch.userAgent?.takeIf { it.isNotBlank() }?.let {
          appendLine("#EXTVLCOPT:http-user-agent=$it")
        }
        ch.referrer?.takeIf { it.isNotBlank() }?.let {
          appendLine("#EXTVLCOPT:http-referrer=$it")
        }
        appendLine(ch.streamUrl)
      }
    }.trimEnd()
  }

  suspend fun setResizeModeIndex(index: Int) {
    preferencesRepository.setResizeModeIndex(index)
  }

  suspend fun setPlaybackSpeed(speed: Float) {
    preferencesRepository.setPlaybackSpeed(speed)
  }

  suspend fun setAdBlockEnabled(enabled: Boolean) {
    preferencesRepository.setAdBlockEnabled(enabled)
  }
}
