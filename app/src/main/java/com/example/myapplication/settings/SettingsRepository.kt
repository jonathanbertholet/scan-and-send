package com.example.myapplication.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class AppSettings(
    val autoComposeAfterScan: Boolean = true,
    val openCameraOnLaunch: Boolean = true,
    val onboardingComplete: Boolean = false,
    val locationEnabled: Boolean = false,
    val autoTagEnabled: Boolean = true,
    val includeTextInEmail: Boolean = true
)

class SettingsRepository(private val context: Context) {

    private val autoComposeKey = booleanPreferencesKey("auto_compose_after_scan")
    private val openCameraOnLaunchKey = booleanPreferencesKey("open_camera_on_launch")
    private val onboardingCompleteKey = booleanPreferencesKey("onboarding_complete")
    private val locationEnabledKey = booleanPreferencesKey("location_enabled")
    private val autoTagEnabledKey = booleanPreferencesKey("auto_tag_enabled")
    private val includeTextInEmailKey = booleanPreferencesKey("include_text_in_email")

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            autoComposeAfterScan = prefs[autoComposeKey] ?: true,
            openCameraOnLaunch = prefs[openCameraOnLaunchKey] ?: true,
            onboardingComplete = prefs[onboardingCompleteKey] ?: false,
            locationEnabled = prefs[locationEnabledKey] ?: false,
            autoTagEnabled = prefs[autoTagEnabledKey] ?: true,
            includeTextInEmail = prefs[includeTextInEmailKey] ?: true
        )
    }

    suspend fun setAutoComposeAfterScan(enabled: Boolean) {
        context.dataStore.edit { it[autoComposeKey] = enabled }
    }

    suspend fun setOpenCameraOnLaunch(enabled: Boolean) {
        context.dataStore.edit { it[openCameraOnLaunchKey] = enabled }
    }

    suspend fun setOnboardingComplete(complete: Boolean) {
        context.dataStore.edit { it[onboardingCompleteKey] = complete }
    }

    suspend fun setLocationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[locationEnabledKey] = enabled }
    }

    suspend fun setAutoTagEnabled(enabled: Boolean) {
        context.dataStore.edit { it[autoTagEnabledKey] = enabled }
    }

    suspend fun setIncludeTextInEmail(enabled: Boolean) {
        context.dataStore.edit { it[includeTextInEmailKey] = enabled }
    }
}
