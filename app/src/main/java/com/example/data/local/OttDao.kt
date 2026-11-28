package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface OttDao {
  @Query("SELECT * FROM saved_sources ORDER BY isDefault DESC, lastLoadedAt DESC")
  fun observeSources(): Flow<List<SavedSourceEntity>>

  @Query("SELECT * FROM saved_sources WHERE url = :url LIMIT 1")
  suspend fun getSourceByUrl(url: String): SavedSourceEntity?

  @Query("SELECT * FROM saved_sources WHERE id = :id LIMIT 1")
  suspend fun getSourceById(id: Long): SavedSourceEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSource(source: SavedSourceEntity): Long

  @Query("DELETE FROM saved_sources WHERE id = :sourceId")
  suspend fun deleteSourceById(sourceId: Long)

  @Query("SELECT * FROM channel_items WHERE sourceId = :sourceId ORDER BY id ASC")
  fun observeChannelsBySource(sourceId: Long): Flow<List<ChannelItemEntity>>

  @Query("SELECT * FROM channel_items WHERE isFavorite = 1 ORDER BY title ASC")
  fun observeFavorites(): Flow<List<ChannelItemEntity>>

  @Query("SELECT * FROM channel_items WHERE lastWatchedAt > 0 ORDER BY lastWatchedAt DESC LIMIT 30")
  fun observeRecents(): Flow<List<ChannelItemEntity>>

  @Query("SELECT * FROM channel_items WHERE sourceId = :sourceId")
  suspend fun getChannelsSnapshot(sourceId: Long): List<ChannelItemEntity>

  @Query("DELETE FROM channel_items WHERE sourceId = :sourceId")
  suspend fun deleteChannelsForSource(sourceId: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertChannels(channels: List<ChannelItemEntity>)

  @Transaction
  suspend fun replaceChannelsForSource(sourceId: Long, newChannels: List<ChannelItemEntity>) {
    val existingByStream = getChannelsSnapshot(sourceId).associateBy { it.streamUrl }
    val merged =
      newChannels.map { channel ->
        val old = existingByStream[channel.streamUrl]
        if (old != null) {
          channel.copy(
            isFavorite = old.isFavorite,
            lastWatchedAt = old.lastWatchedAt,
            lastPositionMs = old.lastPositionMs,
            durationMs = old.durationMs,
          )
        } else {
          channel
        }
      }
    deleteChannelsForSource(sourceId)
    insertChannels(merged)
  }

  @Query("UPDATE channel_items SET isFavorite = :isFavorite WHERE id = :channelId")
  suspend fun updateFavorite(channelId: Long, isFavorite: Boolean)

  @Query(
    "UPDATE channel_items SET lastWatchedAt = :watchedAt, lastPositionMs = :positionMs, durationMs = :durationMs WHERE id = :channelId"
  )
  suspend fun updateWatchProgress(
    channelId: Long,
    watchedAt: Long,
    positionMs: Long,
    durationMs: Long,
  )

  @Query("SELECT * FROM channel_items WHERE streamUrl = :streamUrl LIMIT 1")
  suspend fun findChannelByStreamUrl(streamUrl: String): ChannelItemEntity?
}
