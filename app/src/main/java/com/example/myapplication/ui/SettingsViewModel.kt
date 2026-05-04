package com.example.myapplication.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.ScanMailerApp
import com.example.myapplication.data.RecipientEntity
import com.example.myapplication.data.TagEntity
import com.example.myapplication.settings.AppSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ScanMailerApp
    private val repo = app.settingsRepository
    private val recipientDao = app.database.recipientDao()
    private val tagDao = app.database.tagDao()

    val settings: StateFlow<AppSettings> = repo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val recipients: StateFlow<List<RecipientEntity>> = recipientDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tags: StateFlow<List<TagEntity>> = tagDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setAutoComposeAfterScan(enabled: Boolean) {
        viewModelScope.launch { repo.setAutoComposeAfterScan(enabled) }
    }

    fun setOpenCameraOnLaunch(enabled: Boolean) {
        viewModelScope.launch { repo.setOpenCameraOnLaunch(enabled) }
    }

    fun setLocationEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setLocationEnabled(enabled) }
    }

    fun setAutoTagEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.setAutoTagEnabled(enabled) }
    }

    fun setIncludeTextInEmail(enabled: Boolean) {
        viewModelScope.launch { repo.setIncludeTextInEmail(enabled) }
    }

    fun addRecipient(email: String) {
        viewModelScope.launch {
            val existing = recipientDao.findByEmail(email)
            recipientDao.upsert(
                RecipientEntity(
                    id = existing?.id ?: 0,
                    email = email,
                    lastUsedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteRecipient(id: Long) {
        viewModelScope.launch { recipientDao.deleteById(id) }
    }

    fun addTag(name: String) {
        viewModelScope.launch {
            val existing = tagDao.findByName(name)
            tagDao.upsert(
                TagEntity(
                    id = existing?.id ?: 0,
                    name = name,
                    lastUsedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteTag(id: Long) {
        viewModelScope.launch { tagDao.deleteById(id) }
    }
}
