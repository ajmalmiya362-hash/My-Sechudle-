package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "schedule_prefs")

enum class AppLanguage { NE, EN }
enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserPrefs(
    val userName: String = "",
    val language: AppLanguage = AppLanguage.NE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

class UserPrefsRepository(private val context: Context) {
    private val keyUserName = stringPreferencesKey("user_name")
    private val keyLanguage = stringPreferencesKey("language")
    private val keyTheme = stringPreferencesKey("theme_mode")

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        val lang = if (prefs[keyLanguage] == "EN") AppLanguage.EN else AppLanguage.NE
        val theme = when (prefs[keyTheme]) {
            "LIGHT" -> ThemeMode.LIGHT
            "DARK" -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
        UserPrefs(
            userName = prefs[keyUserName].orEmpty(),
            language = lang,
            themeMode = theme
        )
    }

    suspend fun setUserName(name: String) {
        context.dataStore.edit { it[keyUserName] = name.trim() }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[keyLanguage] = language.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[keyTheme] = mode.name }
    }
}
