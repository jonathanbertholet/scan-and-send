package com.example.myapplication.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

private const val OCR_RENDER_WIDTH = 1200

/**
 * Renders every page of a PDF to a bitmap, runs ML Kit text recognition
 * on each, and returns the concatenated text. Runs on the calling thread
 * (caller should use Dispatchers.IO).
 */
suspend fun extractTextFromPdf(context: Context, pdfFileName: String): String? {
    val pdfFile = File(context.filesDir, "scans/$pdfFileName")
    if (!pdfFile.exists()) return null

    val fd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
    val renderer = PdfRenderer(fd)
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    val allText = StringBuilder()

    try {
        for (i in 0 until renderer.pageCount) {
            val page = renderer.openPage(i)

            val scale = OCR_RENDER_WIDTH.toFloat() / page.width
            val width = OCR_RENDER_WIDTH
            val height = (page.height * scale).toInt()

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()

            val pageText = recognizeBitmap(recognizer, bitmap)
            bitmap.recycle()

            if (pageText.isNotBlank()) {
                if (allText.isNotEmpty()) allText.append('\n')
                allText.append(pageText)
            }
        }
    } finally {
        renderer.close()
        fd.close()
        recognizer.close()
    }

    return allText.toString().ifBlank { null }
}

private suspend fun recognizeBitmap(
    recognizer: com.google.mlkit.vision.text.TextRecognizer,
    bitmap: Bitmap
): String = suspendCancellableCoroutine { cont ->
    val image = InputImage.fromBitmap(bitmap, 0)
    recognizer.process(image)
        .addOnSuccessListener { result -> cont.resume(result.text) }
        .addOnFailureListener { cont.resume("") }
}
