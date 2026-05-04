package com.example.myapplication.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File

private const val THUMB_WIDTH = 240

/**
 * Convention: for scan_xxx.pdf the thumbnail lives at scans/thumbs/scan_xxx.jpg.
 */
fun thumbnailFileFor(context: Context, pdfFileName: String): File {
    val thumbName = pdfFileName.replace(".pdf", ".jpg")
    return File(context.filesDir, "scans/thumbs/$thumbName")
}

/**
 * Renders the first page of the PDF at [THUMB_WIDTH]px wide and saves as JPEG.
 * Call on a background thread (Dispatchers.IO).
 * Returns the thumbnail File, or null on failure.
 */
fun generateThumbnail(context: Context, pdfFileName: String): File? {
    val pdfFile = File(context.filesDir, "scans/$pdfFileName")
    if (!pdfFile.exists()) return null

    val thumbFile = thumbnailFileFor(context, pdfFileName)
    thumbFile.parentFile?.mkdirs()

    return try {
        val fd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(fd)
        val page = renderer.openPage(0)

        // Scale to a fixed width, keep aspect ratio
        val scale = THUMB_WIDTH.toFloat() / page.width
        val width = THUMB_WIDTH
        val height = (page.height * scale).toInt()

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

        thumbFile.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }

        page.close()
        renderer.close()
        fd.close()
        bitmap.recycle()

        thumbFile
    } catch (e: Exception) {
        null
    }
}
