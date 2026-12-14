package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.goatubeDataStore: DataStore<Preferences> by preferencesDataStore(name = "goatube_prefs")

data class GoatubeSettings(
    val backgroundPlaybackEnabled: Boolean = true,
    val autoPlayNext: Boolean = true,
    val preferredPlaybackSpeed: Float = 1.0f
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val BACKGROUND_PLAYBACK = booleanPreferencesKey("background_playback")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    }

    val settingsFlow: Flow<GoatubeSettings> = context.goatubeDataStore.data.map { prefs ->
        GoatubeSettings(
            backgroundPlaybackEnabled = prefs[Keys.BACKGROUND_PLAYBACK] ?: true,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            preferredPlaybackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f
        )
    }

    suspend fun setBackgroundPlayback(enabled: Boolean) {
        context.goatubeDataStore.edit { it[Keys.BACKGROUND_PLAYBACK] = enabled }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        context.goatubeDataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.goatubeDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }
}
