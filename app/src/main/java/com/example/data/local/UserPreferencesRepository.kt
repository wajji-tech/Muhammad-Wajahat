package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "formevia_prefs")

enum class ThemePreference(val label: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Dark"),
}

enum class SignInRoleIntent(val wireValue: String, val label: String) {
  CLIENT("client", "Client"),
  COACH("coach", "Coach"),
}

data class FormeviaUserPreferences(
  val themePreference: ThemePreference = ThemePreference.SYSTEM,
  val signInRoleIntent: SignInRoleIntent = SignInRoleIntent.CLIENT,
  val notificationsEnabled: Boolean = true,
)

class UserPreferencesRepository(private val context: Context) {
  private object Keys {
    val THEME = stringPreferencesKey("theme_preference")
    val SIGN_IN_ROLE_INTENT = stringPreferencesKey("sign_in_role_intent")
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
  }

  val preferences: Flow<FormeviaUserPreferences> =
    context.dataStore.data.map { prefs ->
      val themeName = prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name
      val theme =
        ThemePreference.entries.firstOrNull { it.name == themeName } ?: ThemePreference.SYSTEM
      val roleRaw = prefs[Keys.SIGN_IN_ROLE_INTENT] ?: SignInRoleIntent.CLIENT.wireValue
      val roleIntent =
        SignInRoleIntent.entries.firstOrNull { it.wireValue == roleRaw } ?: SignInRoleIntent.CLIENT
      val notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true
      FormeviaUserPreferences(
        themePreference = theme,
        signInRoleIntent = roleIntent,
        notificationsEnabled = notificationsEnabled,
      )
    }

  suspend fun setThemePreference(theme: ThemePreference) {
    context.dataStore.edit { it[Keys.THEME] = theme.name }
  }

  suspend fun setSignInRoleIntent(intent: SignInRoleIntent) {
    context.dataStore.edit { it[Keys.SIGN_IN_ROLE_INTENT] = intent.wireValue }
  }

  suspend fun setNotificationsEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
  }
}
