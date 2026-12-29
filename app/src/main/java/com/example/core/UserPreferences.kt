package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "trialforge_prefs")

class UserPreferences(private val context: Context) {
    private val onboardingCompletedKey = booleanPreferencesKey("onboarding_completed")
    private val darkThemeKey = booleanPreferencesKey("dark_theme_enabled")
    private val aiConsentRememberedKey = booleanPreferencesKey("ai_consent_acknowledged")

    val onboardingCompleted: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[onboardingCompletedKey] ?: false }

    val darkThemeEnabled: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[darkThemeKey] ?: true }

    val aiConsentRemembered: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[aiConsentRememberedKey] ?: false }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[onboardingCompletedKey] = completed
        }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[darkThemeKey] = enabled
        }
    }

    suspend fun setAiConsentRemembered(acknowledged: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[aiConsentRememberedKey] = acknowledged
        }
    }
}
