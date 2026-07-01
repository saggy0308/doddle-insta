package com.doodle.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.doodle.core.model.AiProviderType
import com.doodle.core.model.AnthropicModel
import com.doodle.core.model.DoodleSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "doodle_settings")

/**
 * Persists non-secret app settings via Preferences DataStore and exposes them
 * as a [Flow]. The API key is deliberately *not* stored here — see
 * [SecureKeyStore].
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val PROVIDER = stringPreferencesKey("provider_type")
        val MODEL = stringPreferencesKey("anthropic_model")
        val TRIGGER_WINDOW = longPreferencesKey("trigger_window_ms")
        val SPEED = floatPreferencesKey("default_speed")
        val STROKE_WIDTH = floatPreferencesKey("default_stroke_width")
        val CACHE_ENABLED = booleanPreferencesKey("cache_enabled")
    }

    val settings: Flow<DoodleSettings> = context.settingsDataStore.data.map { prefs ->
        DoodleSettings(
            providerType = prefs[Keys.PROVIDER]?.let { runCatching { AiProviderType.valueOf(it) }.getOrNull() }
                ?: AiProviderType.ANTHROPIC,
            anthropicModel = AnthropicModel.fromId(prefs[Keys.MODEL]),
            triggerWindowMs = prefs[Keys.TRIGGER_WINDOW] ?: DoodleSettings.DEFAULT_TRIGGER_WINDOW_MS,
            defaultSpeedMultiplier = prefs[Keys.SPEED] ?: 1f,
            defaultStrokeWidthMultiplier = prefs[Keys.STROKE_WIDTH] ?: 1f,
            cacheEnabled = prefs[Keys.CACHE_ENABLED] ?: true,
        )
    }

    suspend fun setProvider(type: AiProviderType) = edit { it[Keys.PROVIDER] = type.name }

    suspend fun setModel(model: AnthropicModel) = edit { it[Keys.MODEL] = model.id }

    suspend fun setTriggerWindow(ms: Long) = edit {
        it[Keys.TRIGGER_WINDOW] = ms.coerceIn(
            DoodleSettings.MIN_TRIGGER_WINDOW_MS,
            DoodleSettings.MAX_TRIGGER_WINDOW_MS,
        )
    }

    suspend fun setDefaultSpeed(value: Float) = edit { it[Keys.SPEED] = value }

    suspend fun setDefaultStrokeWidth(value: Float) = edit { it[Keys.STROKE_WIDTH] = value }

    suspend fun setCacheEnabled(enabled: Boolean) = edit { it[Keys.CACHE_ENABLED] = enabled }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(block)
    }
}
