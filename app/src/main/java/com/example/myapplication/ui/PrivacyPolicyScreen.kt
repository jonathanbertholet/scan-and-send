package com.example.myapplication.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(onBackClick: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy Policy") },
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
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Last updated: February 25, 2026",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Scan & Mail") }
                    append(" (\"the App\") is a document-scanning utility for Android. Your privacy is important to us. This policy explains what data the App accesses, how it is stored, and what is shared.")
                },
                style = MaterialTheme.typography.bodyMedium
            )

            PolicySection("1. Data we collect")
            BulletItem("Scanned documents", "PDF files generated from your camera or gallery. Stored only on your device in the app's private storage.")
            BulletItem("Device location (optional)", "If you enable \"Save scan location\" in Settings, the App captures GPS coordinates at the time of each scan. Coordinates are stored locally in the on-device database and are never sent to any server.")
            BulletItem("Email addresses", "Recipient addresses you enter are stored on-device so they can be suggested in future scans. They are never uploaded or shared with third parties.")
            BulletItem("Tags", "Labels you create are stored on-device for organizing your scans.")

            PolicySection("2. Data we do NOT collect")
            BulletItem(body = "We do not collect analytics, usage statistics, or crash reports.")
            BulletItem(body = "We do not use advertising SDKs or tracking pixels.")
            BulletItem(body = "We do not collect your name, account credentials, or any personal identifiers beyond what you explicitly enter.")

            PolicySection("3. Internet access")
            Text(
                text = "The App uses an internet connection solely to load map tiles from OpenStreetMap for the Map View feature. These requests contain your device's IP address (as with any web request) but no personal or scan data. No other network communication occurs.",
                style = MaterialTheme.typography.bodyMedium
            )

            PolicySection("4. Sharing")
            Text(
                text = "When you choose to email or share a scan, the App uses Android's standard sharing system to pass the PDF and metadata to the email or sharing app you select. The App itself does not transmit any data to external servers.",
                style = MaterialTheme.typography.bodyMedium
            )

            PolicySection("5. Permissions")
            BulletItem("Camera", "Required to scan documents.")
            BulletItem("Location", "Optional. Only requested when you enable \"Save scan location\" in Settings. Used to tag scans with GPS coordinates for the Map View.")
            BulletItem("Internet", "Used to load OpenStreetMap tiles.")

            PolicySection("6. Data storage & deletion")
            Text(
                text = "All data is stored locally on your device. You can delete individual scans from within the App. Uninstalling the App removes all data.",
                style = MaterialTheme.typography.bodyMedium
            )

            PolicySection("7. Children's privacy")
            Text(
                text = "The App is not directed at children under 13 and does not knowingly collect data from children.",
                style = MaterialTheme.typography.bodyMedium
            )

            PolicySection("8. Changes to this policy")
            Text(
                text = "We may update this policy from time to time. The \"Last updated\" date at the top will reflect the most recent revision.",
                style = MaterialTheme.typography.bodyMedium
            )

            PolicySection("9. Contact")
            Text(
                text = "If you have questions about this policy, contact us at scanandmail@proton.me.",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun PolicySection(title: String) {
    Spacer(modifier = Modifier.height(20.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
private fun BulletItem(label: String? = null, body: String) {
    Text(
        text = buildAnnotatedString {
            append("  •  ")
            if (label != null) {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(label) }
                append(" — ")
            }
            append(body)
        },
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}
