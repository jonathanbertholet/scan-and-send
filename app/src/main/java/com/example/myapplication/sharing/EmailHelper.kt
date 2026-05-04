package com.example.myapplication.sharing

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/** Builds a content URI for a scan PDF using FileProvider. */
fun getScanContentUri(context: Context, fileName: String): Uri {
    val file = File(context.filesDir, "scans/$fileName")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
}

/** Creates an ACTION_SEND intent with the PDF attached and recipients/subject prefilled. */
fun buildEmailIntent(
    pdfUri: Uri,
    recipients: List<String>,
    subject: String,
    bodyText: String? = null
): Intent {
    return Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        if (recipients.isNotEmpty()) {
            putExtra(Intent.EXTRA_EMAIL, recipients.toTypedArray())
        }
        putExtra(Intent.EXTRA_SUBJECT, subject)
        if (!bodyText.isNullOrBlank()) {
            putExtra(Intent.EXTRA_TEXT, "\n\n\n--- Extracted text ---\n\n$bodyText")
        }
        putExtra(Intent.EXTRA_STREAM, pdfUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

/** Launches the email chooser. Shows a toast if no email app is found. */
fun launchEmailChooser(context: Context, intent: Intent) {
    try {
        context.startActivity(Intent.createChooser(intent, "Send scan"))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No email app found.", Toast.LENGTH_LONG).show()
    }
}
