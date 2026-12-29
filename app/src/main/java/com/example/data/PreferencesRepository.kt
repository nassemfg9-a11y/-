package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nafethPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nafeth_settings"
)

enum class AppLanguage(val code: String) {
    ARABIC("ar"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ARABIC
    }
}

enum class ThemeMode(val key: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

data class UserPreferences(
    val language: AppLanguage = AppLanguage.ARABIC,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val ttsEnabled: Boolean = true,
    val voiceLocale: String = "ar-EG",
    val saveHistoryEnabled: Boolean = true,
    val hasSeenWelcome: Boolean = false,
    val pickedFolderUri: String? = null
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val VOICE_LOCALE = stringPreferencesKey("voice_locale")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val SEEN_WELCOME = booleanPreferencesKey("seen_welcome")
        val PICKED_FOLDER_URI = stringPreferencesKey("picked_folder_uri")
    }

    val preferencesFlow: Flow<UserPreferences> = context.nafethPrefsDataStore.data.map { prefs ->
        UserPreferences(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            voiceLocale = prefs[Keys.VOICE_LOCALE] ?: "ar-EG",
            saveHistoryEnabled = prefs[Keys.SAVE_HISTORY] ?: true,
            hasSeenWelcome = prefs[Keys.SEEN_WELCOME] ?: false,
            pickedFolderUri = prefs[Keys.PICKED_FOLDER_URI]
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.nafethPrefsDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
            if (language == AppLanguage.ENGLISH && (prefs[Keys.VOICE_LOCALE]?.startsWith("ar") == true)) {
                prefs[Keys.VOICE_LOCALE] = "en-US"
            } else if (language == AppLanguage.ARABIC && (prefs[Keys.VOICE_LOCALE]?.startsWith("en") == true)) {
                prefs[Keys.VOICE_LOCALE] = "ar-EG"
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.nafethPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.nafethPrefsDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setVoiceLocale(locale: String) {
        context.nafethPrefsDataStore.edit { it[Keys.VOICE_LOCALE] = locale }
    }

    suspend fun setSaveHistoryEnabled(enabled: Boolean) {
        context.nafethPrefsDataStore.edit { it[Keys.SAVE_HISTORY] = enabled }
    }

    suspend fun markWelcomeSeen() {
        context.nafethPrefsDataStore.edit { it[Keys.SEEN_WELCOME] = true }
    }

    suspend fun setPickedFolderUri(uriString: String?) {
        context.nafethPrefsDataStore.edit {
            if (uriString.isNullOrBlank()) {
                it.remove(Keys.PICKED_FOLDER_URI)
            } else {
                it[Keys.PICKED_FOLDER_URI] = uriString
            }
        }
    }
}
