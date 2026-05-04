package com.example.myapplication.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.ScanMailerApp
import com.example.myapplication.data.RecipientEntity
import com.example.myapplication.data.ScanEntity
import com.example.myapplication.data.ScanRecipientCrossRef
import com.example.myapplication.data.ScanTagCrossRef
import com.example.myapplication.data.TagEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch


class ComposeEmailViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ScanMailerApp
    private val recipientDao = app.database.recipientDao()
    private val tagDao = app.database.tagDao()
    private val scanTagDao = app.database.scanTagDao()
    private val scanRecipientDao = app.database.scanRecipientDao()

    /** All saved recipients ordered by recency (for suggestions). */
    val allRecipients: StateFlow<List<RecipientEntity>> = recipientDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** All saved tags ordered by recency (for suggestions). */
    val allTags: StateFlow<List<TagEntity>> = tagDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // -- Currently selected items for this compose session --

    private val _selectedRecipients = MutableStateFlow<List<String>>(emptyList())
    val selectedRecipients: StateFlow<List<String>> = _selectedRecipients.asStateFlow()

    private val _selectedTags = MutableStateFlow<List<String>>(emptyList())
    val selectedTags: StateFlow<List<String>> = _selectedTags.asStateFlow()

    // -- The scan being composed --

    private val _scan = MutableStateFlow<ScanEntity?>(null)
    val scan: StateFlow<ScanEntity?> = _scan.asStateFlow()

    // Prevents auto-tag from firing more than once per session
    private var autoTagApplied = false
    // Prevents re-running the one-shot pre-population each time the Flow emits
    private var initialLoadDone = false

    /**
     * Start observing the scan by ID. Room's Flow re-emits whenever the
     * row changes (e.g. OCR text arrives), so the UI updates reactively.
     */
    fun loadScan(scanId: Long) {
        viewModelScope.launch {
            // One-shot: pre-populate from previous send (tags + recipients)
            val previousTagIds = scanTagDao.tagIdsForScan(scanId)
            if (previousTagIds.isNotEmpty() && _selectedTags.value.isEmpty()) {
                val names = previousTagIds.mapNotNull { tagDao.findById(it)?.name }
                _selectedTags.value = names
            }
            val previousRecipientIds = scanRecipientDao.recipientIdsForScan(scanId)
            if (previousRecipientIds.isNotEmpty() && _selectedRecipients.value.isEmpty()) {
                val emails = previousRecipientIds.mapNotNull { recipientDao.findById(it)?.email }
                _selectedRecipients.value = emails
            }
            initialLoadDone = true
        }

        // Continuous observation — picks up OCR text when it arrives
        viewModelScope.launch {
            app.database.scanDao().getById(scanId)
                .filterNotNull()
                .collectLatest { entity ->
                    _scan.value = entity
                    tryAutoTag(entity)
                }
        }
    }

    /**
     * When OCR text first becomes available and the user hasn't manually
     * touched tags yet, auto-suggest matching saved tags (if enabled).
     */
    private suspend fun tryAutoTag(entity: ScanEntity) {
        if (autoTagApplied) return
        if (entity.ocrText.isNullOrBlank()) return
        if (_selectedTags.value.isNotEmpty()) {
            // User already has tags (from previous send or manual); don't overwrite
            autoTagApplied = true
            return
        }

        val autoTagEnabled = app.settingsRepository.settings.first().autoTagEnabled
        if (!autoTagEnabled) { autoTagApplied = true; return }

        val ocrLower = entity.ocrText.lowercase()
        // Match whole-word saved tags against OCR text
        val matched = allTags.value.filter { tag ->
            val pattern = "\\b${Regex.escape(tag.name.lowercase())}\\b"
            Regex(pattern).containsMatchIn(ocrLower)
        }.map { it.name }

        if (matched.isNotEmpty()) {
            _selectedTags.value = matched
        }
        autoTagApplied = true
    }

    fun addRecipient(email: String) {
        val current = _selectedRecipients.value
        if (email !in current) {
            _selectedRecipients.value = current + email
        }
    }

    fun removeRecipient(email: String) {
        _selectedRecipients.value = _selectedRecipients.value - email
    }

    fun addTag(name: String) {
        val current = _selectedTags.value
        if (name !in current) {
            _selectedTags.value = current + name
        }
    }

    fun removeTag(name: String) {
        _selectedTags.value = _selectedTags.value - name
    }

    /**
     * Persists all selected recipients and tags to the DB (upsert with fresh timestamp)
     * so they appear as suggestions next time, sorted by recency.
     */
    fun persistSelectionsAndShare(onReady: (recipients: List<String>, subject: String, ocrText: String?) -> Unit) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()

            // Upsert each selected recipient
            _selectedRecipients.value.forEach { email ->
                val existing = recipientDao.findByEmail(email)
                recipientDao.upsert(
                    RecipientEntity(
                        id = existing?.id ?: 0,
                        email = email,
                        lastUsedAt = now
                    )
                )
            }

            // Upsert each selected tag and collect their IDs for cross-refs
            val tagIds = _selectedTags.value.mapNotNull { name ->
                val existing = tagDao.findByName(name)
                val entity = TagEntity(
                    id = existing?.id ?: 0,
                    name = name,
                    lastUsedAt = now
                )
                tagDao.upsert(entity)
                tagDao.findByName(name)?.id
            }

            val scanId = _scan.value?.id
            if (scanId != null) {
                // Link this scan to the selected tags
                tagIds.forEach { tagId ->
                    scanTagDao.insert(ScanTagCrossRef(scanId = scanId, tagId = tagId))
                }

                // Link this scan to the selected recipients
                _selectedRecipients.value.forEach { email ->
                    val recipient = recipientDao.findByEmail(email)
                    if (recipient != null) {
                        scanRecipientDao.insert(
                            ScanRecipientCrossRef(scanId = scanId, recipientId = recipient.id)
                        )
                    }
                }
            }

            val subject = _selectedTags.value.joinToString(", ").ifBlank { "Scan" }
            val includeText = app.settingsRepository.settings.first().includeTextInEmail
            val ocrText = if (includeText) _scan.value?.ocrText else null

            onReady(_selectedRecipients.value, subject, ocrText)
        }
    }
}
