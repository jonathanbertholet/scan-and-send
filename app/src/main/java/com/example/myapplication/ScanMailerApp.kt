package com.example.myapplication

import android.app.Application
import com.example.myapplication.data.AppDatabase
import com.example.myapplication.settings.SettingsRepository

/**
 * Application class that provides singleton access to the database
 * and settings repository without a full DI framework.
 */
class ScanMailerApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
}
