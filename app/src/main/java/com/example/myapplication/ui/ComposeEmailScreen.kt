@file:Suppress("DEPRECATION")

package com.example.myapplication.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.components.ChipInputField
import com.example.myapplication.util.thumbnailFileFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposeEmailScreen(
    viewModel: ComposeEmailViewModel,
    scanId: Long,
    onBackClick: () -> Unit,
    onShare: (scanFileName: String, recipients: List<String>, subject: String, ocrText: String?) -> Unit
) {
    LaunchedEffect(scanId) { viewModel.loadScan(scanId) }

    val context = LocalContext.current
    val scan by viewModel.scan.collectAsState()
    val selectedRecipients by viewModel.selectedRecipients.collectAsState()
    val selectedTags by viewModel.selectedTags.collectAsState()
    val allRecipients by viewModel.allRecipients.collectAsState()
    val allTags by viewModel.allTags.collectAsState()

    val recipientSuggestions = allRecipients.map { it.email }
    val tagSuggestions = allTags.map { it.name }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Send Scan") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            val canSend = selectedRecipients.isNotEmpty() && scan != null
            ExtendedFloatingActionButton(
                onClick = {
                    if (!canSend) return@ExtendedFloatingActionButton
                    val fileName = scan?.fileName ?: return@ExtendedFloatingActionButton
                    viewModel.persistSelectionsAndShare { recipients, subject, ocrText ->
                        onShare(fileName, recipients, subject, ocrText)
                    }
                },
                icon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
                text = { Text("Send") },
                containerColor = if (canSend)
                    MaterialTheme.colorScheme.tertiaryContainer
                else
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (canSend)
                    MaterialTheme.colorScheme.onTertiaryContainer
                else
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // -- Scan info card with thumbnail (or loading placeholder) --
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val currentScan = scan
                    if (currentScan != null) {
                        ComposeThumbnail(
                            pdfFileName = currentScan.fileName,
                            modifier = Modifier
                                .width(48.dp)
                                .aspectRatio(0.75f)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = currentScan.displayName,
                                style = MaterialTheme.typography.titleSmall
                            )
                            val pages = currentScan.pageCount ?: 0
                            if (pages > 0) {
                                Text(
                                    text = "$pages page${if (pages > 1) "s" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = "Preparing scan…",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider()

            // -- Recipients --
            ChipInputField(
                selected = selectedRecipients,
                suggestions = recipientSuggestions,
                onAdd = { viewModel.addRecipient(it) },
                onRemove = { viewModel.removeRecipient(it) },
                label = "Recipients",
                placeholder = "Add email address",
                keyboardType = KeyboardType.Email
            )

            HorizontalDivider()

            // -- Tags (become the email subject) --
            ChipInputField(
                selected = selectedTags,
                suggestions = tagSuggestions,
                onAdd = { viewModel.addTag(it) },
                onRemove = { viewModel.removeTag(it) },
                label = "Tags (email subject)",
                placeholder = "Add a tag"
            )

            // -- Detected text (OCR) --
            val ocrText = scan?.ocrText
            if (!ocrText.isNullOrBlank()) {
                HorizontalDivider()
                OcrTextSection(ocrText = ocrText)
            }

            // Bottom spacer for FAB clearance
            Spacer(modifier = Modifier.height(88.dp))
        }
    }
}

@Composable
private fun OcrTextSection(ocrText: String) {
    var expanded by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Description,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Detected text",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row {
                IconButton(
                    onClick = { clipboardManager.setText(AnnotatedString(ocrText)) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Copy text",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(
            visible = !expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Text(
                text = ocrText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState())
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(12.dp)
            ) {
                Text(
                    text = ocrText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ComposeThumbnail(pdfFileName: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(pdfFileName) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(pdfFileName) {
        withContext(Dispatchers.IO) {
            val file = thumbnailFileFor(context, pdfFileName)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)?.let {
                    bitmap = it.asImageBitmap()
                }
            }
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap,
            contentDescription = "Scan preview",
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier.background(
                MaterialTheme.colorScheme.surfaceContainerHighest,
                RoundedCornerShape(6.dp)
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Description,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
    }
}
