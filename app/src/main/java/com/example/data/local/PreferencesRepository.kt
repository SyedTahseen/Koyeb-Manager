package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "koyebdeck_prefs")

enum class ThemeMode {
  DARK,
  LIGHT,
  SYSTEM,
}

data class UserPreferences(
  val themeMode: ThemeMode = ThemeMode.DARK,
  val terminalFontSizeSp: Int = 12,
  val defaultRegion: String = "fra",
  val showHiddenFiles: Boolean = true,
)

class PreferencesRepository(private val context: Context) {
  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val TERMINAL_FONT_SIZE = intPreferencesKey("terminal_font_size")
    val DEFAULT_REGION = stringPreferencesKey("default_region")
    val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
  }

  val preferences: Flow<UserPreferences> =
    context.dataStore.data.map { prefs ->
      val mode =
        runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) }
          .getOrDefault(ThemeMode.DARK)
      UserPreferences(
        themeMode = mode,
        terminalFontSizeSp = (prefs[Keys.TERMINAL_FONT_SIZE] ?: 12).coerceIn(10, 18),
        defaultRegion = prefs[Keys.DEFAULT_REGION] ?: "fra",
        showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: true,
      )
    }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setTerminalFontSize(sp: Int) {
    context.dataStore.edit { it[Keys.TERMINAL_FONT_SIZE] = sp.coerceIn(10, 18) }
  }

  suspend fun setDefaultRegion(region: String) {
    context.dataStore.edit { it[Keys.DEFAULT_REGION] = region }
  }

  suspend fun setShowHiddenFiles(show: Boolean) {
    context.dataStore.edit { it[Keys.SHOW_HIDDEN_FILES] = show }
  }
}
