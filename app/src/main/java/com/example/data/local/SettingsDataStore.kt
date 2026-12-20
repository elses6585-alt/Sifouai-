package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AiModelOption
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppSettings
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.sifoSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sifo_settings"
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val MODEL_ID = stringPreferencesKey("model_id")
        val CUSTOM_INSTRUCTIONS = stringPreferencesKey("custom_instructions")
    }

    val settingsFlow: Flow<AppSettings> = context.sifoSettingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppSettings(
                themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
                language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
                selectedModel = AiModelOption.fromId(prefs[Keys.MODEL_ID]),
                customInstructions = prefs[Keys.CUSTOM_INSTRUCTIONS].orEmpty(),
            )
        }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.sifoSettingsDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun updateLanguage(language: AppLanguage) {
        context.sifoSettingsDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun updateModel(model: AiModelOption) {
        context.sifoSettingsDataStore.edit { it[Keys.MODEL_ID] = model.modelId }
    }

    suspend fun updateCustomInstructions(instructions: String) {
        context.sifoSettingsDataStore.edit { it[Keys.CUSTOM_INSTRUCTIONS] = instructions.trim() }
    }
}
