package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppColorTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "hossain_sobuj_prefs")

data class UserPrefs(
    val language: AppLanguage = AppLanguage.BN,
    val darkMode: Boolean = false,
    val colorTheme: AppColorTheme = AppColorTheme.GREEN,
    val draftTitle: String = "",
    val draftBody: String = ""
)

class PreferencesStore(private val context: Context) {
    private val keyLang = stringPreferencesKey("language")
    private val keyDark = booleanPreferencesKey("dark_mode")
    private val keyTheme = stringPreferencesKey("color_theme")
    private val keyDraftTitle = stringPreferencesKey("draft_title")
    private val keyDraftBody = stringPreferencesKey("draft_body")

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        UserPrefs(
            language = if (prefs[keyLang] == AppLanguage.EN.code) AppLanguage.EN else AppLanguage.BN,
            darkMode = prefs[keyDark] ?: false,
            colorTheme = AppColorTheme.fromKey(prefs[keyTheme]),
            draftTitle = prefs[keyDraftTitle].orEmpty(),
            draftBody = prefs[keyDraftBody].orEmpty()
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[keyLang] = language.code }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[keyDark] = enabled }
    }

    suspend fun setColorTheme(theme: AppColorTheme) {
        context.dataStore.edit { it[keyTheme] = theme.key }
    }

    suspend fun saveDraft(title: String, body: String) {
        context.dataStore.edit {
            it[keyDraftTitle] = title
            it[keyDraftBody] = body
        }
    }

    suspend fun clearDraft() {
        context.dataStore.edit {
            it[keyDraftTitle] = ""
            it[keyDraftBody] = ""
        }
    }
}
