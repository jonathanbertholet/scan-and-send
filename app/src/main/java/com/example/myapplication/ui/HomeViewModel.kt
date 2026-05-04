package com.example.myapplication.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.ScanMailerApp
import com.example.myapplication.data.RecipientEntity
import com.example.myapplication.data.ScanEntity
import com.example.myapplication.data.TagEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class ScanSortMode { NEWEST, OLDEST, ALPHABETICAL }

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ScanMailerApp
    private val dao = app.database.scanDao()
    private val scanTagDao = app.database.scanTagDao()
    private val scanRecipientDao = app.database.scanRecipientDao()

    private val allScans = dao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allCrossRefs = scanTagDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allRecipients: StateFlow<List<RecipientEntity>> = app.database.recipientDao().getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allRecipientCrossRefs = scanRecipientDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTags: StateFlow<List<TagEntity>> = app.database.tagDao().getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Scans with a GPS location (for the map view). */
    val scansWithLocation: StateFlow<List<ScanEntity>> = dao.getWithLocation()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeFilterTagIds = MutableStateFlow<Set<Long>>(emptySet())
    val activeFilterTagIds: StateFlow<Set<Long>> = _activeFilterTagIds.asStateFlow()

    private val _sortMode = MutableStateFlow(ScanSortMode.NEWEST)
    val sortMode: StateFlow<ScanSortMode> = _sortMode.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val scanTagNames: StateFlow<Map<Long, List<String>>> = combine(
        allCrossRefs,
        allTags
    ) { crossRefs, tags ->
        val tagMap = tags.associateBy { it.id }
        crossRefs.groupBy { it.scanId }
            .mapValues { (_, refs) ->
                refs.mapNotNull { tagMap[it.tagId]?.name }
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** Map of scanId → list of recipient emails for display on cards. */
    val scanRecipientEmails: StateFlow<Map<Long, List<String>>> = combine(
        allRecipientCrossRefs,
        allRecipients
    ) { crossRefs, recipients ->
        val recipientMap = recipients.associateBy { it.id }
        crossRefs.groupBy { it.scanId }
            .mapValues { (_, refs) ->
                refs.mapNotNull { recipientMap[it.recipientId]?.email }
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /**
     * Scans filtered by tag selection + search query, then sorted.
     * Uses nested combine to stay fully type-safe (combine caps at 5 flows).
     */
    val scans: StateFlow<List<ScanEntity>> = combine(
        combine(allScans, allCrossRefs, _activeFilterTagIds) { s, c, f -> Triple(s, c, f) },
        combine(_sortMode, _searchQuery, scanTagNames) { sm, sq, stn -> Triple(sm, sq, stn) }
    ) { (scans, crossRefs, filterIds), (sortMode, rawQuery, tagNames) ->
        val query = rawQuery.trim().lowercase()

        val tagFiltered = if (filterIds.isEmpty()) {
            scans
        } else {
            val matchingScanIds = crossRefs
                .filter { it.tagId in filterIds }
                .map { it.scanId }
                .toSet()
            scans.filter { it.id in matchingScanIds }
        }

        val searched = if (query.isBlank()) {
            tagFiltered
        } else {
            tagFiltered.filter { scan ->
                scan.displayName.lowercase().contains(query)
                    || tagNames[scan.id]?.any { it.lowercase().contains(query) } == true
                    || scan.ocrText?.lowercase()?.contains(query) == true
            }
        }

        when (sortMode) {
            ScanSortMode.NEWEST -> searched.sortedByDescending { it.createdAt }
            ScanSortMode.OLDEST -> searched.sortedBy { it.createdAt }
            ScanSortMode.ALPHABETICAL -> searched.sortedBy { it.displayName.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleTagFilter(tagId: Long) {
        val current = _activeFilterTagIds.value
        _activeFilterTagIds.value = if (tagId in current) current - tagId else current + tagId
    }

    fun clearTagFilter() {
        _activeFilterTagIds.value = emptySet()
    }

    fun cycleSortMode() {
        _sortMode.value = when (_sortMode.value) {
            ScanSortMode.NEWEST -> ScanSortMode.OLDEST
            ScanSortMode.OLDEST -> ScanSortMode.ALPHABETICAL
            ScanSortMode.ALPHABETICAL -> ScanSortMode.NEWEST
        }
    }

    fun renameScan(scanId: Long, newName: String) {
        viewModelScope.launch {
            dao.updateDisplayName(scanId, newName.trim())
        }
    }

    fun deleteScan(scan: ScanEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                File(app.filesDir, "scans/${scan.fileName}").delete()
                File(app.filesDir, "scans/thumbs/${scan.fileName.replace(".pdf", ".jpg")}").delete()
            }
            dao.deleteById(scan.id)
        }
    }
}
