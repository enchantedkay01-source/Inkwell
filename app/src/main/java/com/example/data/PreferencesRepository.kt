package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.inkwellDataStore: DataStore<Preferences> by preferencesDataStore(name = "inkwell_prefs")

data class LocalPrefs(
    val themePreset: ThemePreset = ThemePreset.OBSIDIAN_AMBER,
    val darkModeEnabled: Boolean = true,
    val preferredModelId: String = AiModelOption.BALANCED.modelId,
    val editorFontScale: Float = 1.0f,
    val useSerifInEditor: Boolean = true
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val DARK_MODE = booleanPreferencesKey("dark_mode_enabled")
        val PREFERRED_MODEL = stringPreferencesKey("preferred_model_id")
        val EDITOR_FONT_SCALE = floatPreferencesKey("editor_font_scale")
        val USE_SERIF_EDITOR = booleanPreferencesKey("use_serif_editor")
    }

    val prefsFlow: Flow<LocalPrefs> = context.inkwellDataStore.data.map { prefs ->
        LocalPrefs(
            themePreset = ThemePreset.fromRaw(prefs[Keys.THEME_PRESET]),
            darkModeEnabled = prefs[Keys.DARK_MODE] ?: true,
            preferredModelId = prefs[Keys.PREFERRED_MODEL] ?: AiModelOption.BALANCED.modelId,
            editorFontScale = prefs[Keys.EDITOR_FONT_SCALE] ?: 1.0f,
            useSerifInEditor = prefs[Keys.USE_SERIF_EDITOR] ?: true
        )
    }

    suspend fun setTheme(preset: ThemePreset, darkMode: Boolean) {
        context.inkwellDataStore.edit { prefs ->
            prefs[Keys.THEME_PRESET] = preset.name
            prefs[Keys.DARK_MODE] = darkMode
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.inkwellDataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = enabled
        }
    }

    suspend fun setPreferredModel(modelId: String) {
        context.inkwellDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_MODEL] = modelId
        }
    }

    suspend fun setEditorAppearance(fontScale: Float, useSerif: Boolean) {
        context.inkwellDataStore.edit { prefs ->
            prefs[Keys.EDITOR_FONT_SCALE] = fontScale.coerceIn(0.85f, 1.35f)
            prefs[Keys.USE_SERIF_EDITOR] = useSerif
        }
    }
}
