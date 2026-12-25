package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.CheckFrequency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "phobe_autopilot_prefs")

data class UserPreferences(
    val userName: String = "Phobe",
    val userEmail: String = "owner@example.com",
    val monitoringEnabled: Boolean = true,
    val darkMode: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val defaultFrequency: CheckFrequency = CheckFrequency.HOURLY,
)

class AppPreferencesRepository(private val context: Context) {
    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DEFAULT_FREQUENCY = stringPreferencesKey("default_frequency")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val freqName = prefs[Keys.DEFAULT_FREQUENCY] ?: CheckFrequency.HOURLY.name
        val freq = CheckFrequency.entries.firstOrNull { it.name == freqName } ?: CheckFrequency.HOURLY
        UserPreferences(
            userName = prefs[Keys.USER_NAME] ?: "Phobe",
            userEmail = prefs[Keys.USER_EMAIL] ?: "owner@example.com",
            monitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: true,
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            defaultFrequency = freq,
        )
    }

    suspend fun updateProfile(name: String, email: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.trim().ifEmpty { "Phobe" }
            prefs[Keys.USER_EMAIL] = email.trim()
        }
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setDefaultFrequency(frequency: CheckFrequency) {
        context.dataStore.edit { it[Keys.DEFAULT_FREQUENCY] = frequency.name }
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
