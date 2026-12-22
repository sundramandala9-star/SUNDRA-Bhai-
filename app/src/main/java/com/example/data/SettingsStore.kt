package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.NeonThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.itachiPrefsDataStore by preferencesDataStore(name = "itachi_ai_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val WAKE_WORD = booleanPreferencesKey("wake_word_enabled")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val RESEARCH_MODE = booleanPreferencesKey("research_mode")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val SELECTED_VOICE_NAME = stringPreferencesKey("selected_voice_name")
    }

    val preferencesFlow: Flow<AssistantPreferences> = context.itachiPrefsDataStore.data.map { prefs ->
        val themeRaw = prefs[Keys.THEME_MODE]
        val theme = NeonThemeMode.entries.firstOrNull { it.name == themeRaw } ?: NeonThemeMode.GOLDEN_NEON
        AssistantPreferences(
            themeMode = theme,
            language = AssistantLanguage.fromCode(prefs[Keys.LANGUAGE]),
            wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: false,
            autoSpeak = prefs[Keys.AUTO_SPEAK] ?: true,
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 1.0f).coerceIn(0.6f, 1.5f),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.5f),
            researchMode = prefs[Keys.RESEARCH_MODE] ?: false,
            weatherCity = prefs[Keys.WEATHER_CITY].orEmpty(),
            selectedVoiceName = prefs[Keys.SELECTED_VOICE_NAME].orEmpty()
        )
    }

    suspend fun setThemeMode(mode: NeonThemeMode) {
        context.itachiPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AssistantLanguage) {
        context.itachiPrefsDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.itachiPrefsDataStore.edit { it[Keys.WAKE_WORD] = enabled }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.itachiPrefsDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setVoicePitch(pitch: Float) {
        context.itachiPrefsDataStore.edit { it[Keys.VOICE_PITCH] = pitch.coerceIn(0.6f, 1.5f) }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.itachiPrefsDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.5f) }
    }

    suspend fun setResearchMode(enabled: Boolean) {
        context.itachiPrefsDataStore.edit { it[Keys.RESEARCH_MODE] = enabled }
    }

    suspend fun setWeatherCity(city: String) {
        context.itachiPrefsDataStore.edit { it[Keys.WEATHER_CITY] = city.trim().take(80) }
    }

    suspend fun setSelectedVoiceName(voiceName: String) {
        context.itachiPrefsDataStore.edit { it[Keys.SELECTED_VOICE_NAME] = voiceName }
    }
}
