package com.example.myapplication.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.RecipientEntity
import com.example.myapplication.data.TagEntity
import com.example.myapplication.settings.AppSettings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    recipients: List<RecipientEntity>,
    tags: List<TagEntity>,
    onAutoComposeChanged: (Boolean) -> Unit,
    onOpenCameraOnLaunchChanged: (Boolean) -> Unit,
    onLocationEnabledChanged: (Boolean) -> Unit,
    onAutoTagEnabledChanged: (Boolean) -> Unit,
    onIncludeTextInEmailChanged: (Boolean) -> Unit,
    onAddRecipient: (String) -> Unit,
    onDeleteRecipient: (Long) -> Unit,
    onAddTag: (String) -> Unit,
    onDeleteTag: (Long) -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onHowToUseClick: () -> Unit,
    onBackClick: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            // ── Scanning ─────────────────────────────────────
            SettingsGroup(title = "Scanning") {
                ToggleRow(
                    title = "Open camera on launch",
                    subtitle = "Go straight to the scanner when the app starts",
                    checked = settings.openCameraOnLaunch,
                    onCheckedChange = onOpenCameraOnLaunchChanged
                )
                ToggleRow(
                    title = "Open compose after scan",
                    subtitle = "Jump to the send screen after capturing a document",
                    checked = settings.autoComposeAfterScan,
                    onCheckedChange = onAutoComposeChanged
                )
                ToggleRow(
                    title = "Save scan location",
                    subtitle = "Tag each scan with GPS coordinates for the map view",
                    checked = settings.locationEnabled,
                    onCheckedChange = onLocationEnabledChanged,
                    showDivider = false
                )
            }

            // ── Smart features ───────────────────────────────
            SettingsGroup(title = "Smart features") {
                ToggleRow(
                    title = "Auto-tag from text",
                    subtitle = "Suggest saved tags when matching words are found in scanned text",
                    checked = settings.autoTagEnabled,
                    onCheckedChange = onAutoTagEnabledChanged
                )
                ToggleRow(
                    title = "Include text in email",
                    subtitle = "Append extracted text to the email body when sharing",
                    checked = settings.includeTextInEmail,
                    onCheckedChange = onIncludeTextInEmailChanged,
                    showDivider = false
                )
            }

            // ── Saved Recipients ─────────────────────────────
            SettingsGroup(
                title = "Saved Recipients",
                icon = { Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary) }
            ) {
                if (recipients.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 140.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            recipients.forEach { recipient ->
                                InputChip(
                                    selected = false,
                                    onClick = { onDeleteRecipient(recipient.id) },
                                    label = { Text(recipient.email) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove",
                                            modifier = Modifier.size(InputChipDefaults.IconSize)
                                        )
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No saved recipients yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                AddItemField(
                    placeholder = "Add email address",
                    keyboardType = KeyboardType.Email,
                    onAdd = onAddRecipient
                )
            }

            // ── Saved Tags ───────────────────────────────────
            SettingsGroup(
                title = "Saved Tags",
                icon = { Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary) }
            ) {
                if (tags.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 140.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            tags.forEach { tag ->
                                InputChip(
                                    selected = false,
                                    onClick = { onDeleteTag(tag.id) },
                                    label = { Text(tag.name) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove",
                                            modifier = Modifier.size(InputChipDefaults.IconSize)
                                        )
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No saved tags yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                AddItemField(
                    placeholder = "Add tag",
                    keyboardType = KeyboardType.Text,
                    onAdd = onAddTag
                )
            }

            // ── About ────────────────────────────────────────
            SettingsGroup(title = "About") {
                SettingsNavRow(
                    title = "How to use",
                    subtitle = "Walkthrough of all features",
                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                    onClick = onHowToUseClick
                )
                SettingsNavRow(
                    title = "Privacy Policy",
                    subtitle = "How your data is handled",
                    icon = Icons.Default.Policy,
                    onClick = onPrivacyPolicyClick,
                    showDivider = false
                )
            }

            // -- Version footer --
            val context = LocalContext.current
            val versionName = remember {
                try {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "—"
                } catch (_: Exception) { "—" }
            }
            Text(
                text = "Scan & Mail v$versionName",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

@Composable
private fun SettingsGroup(
    title: String,
    icon: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        ) {
            if (icon != null) icon()
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showDivider: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
    if (showDivider) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            modifier = Modifier.padding(vertical = 2.dp)
        )
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    showDivider: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onClick) {
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = "Open",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (showDivider) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            modifier = Modifier.padding(vertical = 2.dp)
        )
    }
}

@Composable
private fun AddItemField(
    placeholder: String,
    keyboardType: KeyboardType,
    onAdd: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }

    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text(placeholder) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onDone = {
                val trimmed = text.trim()
                if (trimmed.isNotEmpty()) {
                    onAdd(trimmed)
                    text = ""
                }
            }
        ),
        trailingIcon = {
            if (text.isNotBlank()) {
                IconButton(onClick = {
                    val trimmed = text.trim()
                    if (trimmed.isNotEmpty()) {
                        onAdd(trimmed)
                        text = ""
                    }
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Add")
                }
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}
