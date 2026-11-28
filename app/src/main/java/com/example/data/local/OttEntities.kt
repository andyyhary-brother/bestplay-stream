package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class OttSourceType {
  M3U_PLAYLIST,
  DIRECT_STREAM,
  WEB_PORTAL,
  JSON_CATALOG,
}

@Entity(
  tableName = "saved_sources",
  indices = [Index(value = ["url"], unique = true)],
)
data class SavedSourceEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val url: String,
  val resolvedUrl: String = url,
  val sourceType: String = OttSourceType.WEB_PORTAL.name,
  val itemCount: Int = 0,
  val lastLoadedAt: Long = System.currentTimeMillis(),
  val isDefault: Boolean = false,
)

@Entity(
  tableName = "channel_items",
  indices = [Index(value = ["sourceId"]), Index(value = ["streamUrl"])],
)
data class ChannelItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val sourceId: Long,
  val title: String,
  val groupTitle: String = "Umum",
  val logoUrl: String? = null,
  val streamUrl: String,
  val userAgent: String? = null,
  val referrer: String? = null,
  val isLive: Boolean = true,
  val isFavorite: Boolean = false,
  val lastWatchedAt: Long = 0L,
  val lastPositionMs: Long = 0L,
  val durationMs: Long = 0L,
)
