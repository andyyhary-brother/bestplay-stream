package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ottDataStore: DataStore<Preferences> by preferencesDataStore(name = "ott_prefs")

data class PlayerPreferences(
  val activeSourceUrl: String = DEFAULT_OTT_URL,
  val resizeModeIndex: Int = 0, // 0 = Fit, 1 = Fill, 2 = Zoom
  val playbackSpeed: Float = 1.0f,
  val adBlockEnabled: Boolean = true,
  val lk21SeededV2: Boolean = false,
) {
  companion object {
    const val DEFAULT_OTT_URL = "https://tv13.lk21official.cc/"
    const val SECONDARY_OTT_URL = "https://bestplay.my.id/wibowo1525"
  }
}

class UserPreferencesRepository(private val context: Context) {
  private object Keys {
    val ACTIVE_SOURCE_URL = stringPreferencesKey("active_source_url")
    val RESIZE_MODE_INDEX = intPreferencesKey("resize_mode_index")
    val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    val ADBLOCK_ENABLED = booleanPreferencesKey("adblock_enabled")
    val LK21_SEEDED_V2 = booleanPreferencesKey("lk21_seeded_v2")
  }

  val preferences: Flow<PlayerPreferences> =
    context.ottDataStore.data.map { prefs ->
      PlayerPreferences(
        activeSourceUrl = prefs[Keys.ACTIVE_SOURCE_URL] ?: PlayerPreferences.DEFAULT_OTT_URL,
        resizeModeIndex = prefs[Keys.RESIZE_MODE_INDEX] ?: 0,
        playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
        adBlockEnabled = prefs[Keys.ADBLOCK_ENABLED] ?: true,
        lk21SeededV2 = prefs[Keys.LK21_SEEDED_V2] ?: false,
      )
    }

  suspend fun setActiveSourceUrl(url: String) {
    context.ottDataStore.edit { prefs -> prefs[Keys.ACTIVE_SOURCE_URL] = url }
  }

  suspend fun setResizeModeIndex(index: Int) {
    context.ottDataStore.edit { prefs -> prefs[Keys.RESIZE_MODE_INDEX] = index }
  }

  suspend fun setPlaybackSpeed(speed: Float) {
    context.ottDataStore.edit { prefs -> prefs[Keys.PLAYBACK_SPEED] = speed }
  }

  suspend fun setAdBlockEnabled(enabled: Boolean) {
    context.ottDataStore.edit { prefs -> prefs[Keys.ADBLOCK_ENABLED] = enabled }
  }

  suspend fun markLk21SeededV2() {
    context.ottDataStore.edit { prefs -> prefs[Keys.LK21_SEEDED_V2] = true }
  }
}
