package com.dockit.app.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.dockit.app.data.LocalizedText
import com.dockit.app.data.SavedFile
import com.dockit.app.data.ToolResult
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

class PhotoPdfBuilder(
    private val context: Context,
    private val temp: TempFiles,
    private val store: FileStore,
) {
    suspend fun create(
        uris: List<Uri>,
        outputName: String,
        onProgress: (Float) -> Unit,
    ): ToolResult = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) throw ToolException("Elige al menos una foto.")
        val output = temp.newFile(".pdf")
        val document = PDDocument(PdfInspector.memorySetting(temp))
        try {
            uris.forEachIndexed { index, uri ->
                currentCoroutineContext().ensureActive()
                val bitmap = loadBitmap(uri, MAX_SIDE)
                try {
                    val image = JPEGFactory.createFromImage(document, bitmap, 0.86f)
                    val landscape = bitmap.width > bitmap.height
                    val pageWidth = if (landscape) A4_LONG else A4_SHORT
                    val pageHeight = if (landscape) A4_SHORT else A4_LONG
                    val page = PDPage(PDRectangle(pageWidth, pageHeight))
                    document.addPage(page)

                    val availableWidth = pageWidth - MARGIN * 2
                    val availableHeight = pageHeight - MARGIN * 2
                    val scale = min(
                        availableWidth / image.width.toFloat(),
                        availableHeight / image.height.toFloat()
                    )
                    val drawWidth = image.width * scale
                    val drawHeight = image.height * scale
                    val x = (pageWidth - drawWidth) / 2f
                    val y = (pageHeight - drawHeight) / 2f

                    PDPageContentStream(document, page).use { stream ->
                        stream.drawImage(image, x, y, drawWidth, drawHeight)
                    }
                } finally {
                    bitmap.recycle()
                }
                onProgress((index + 1).toFloat() / uris.size)
            }
            document.documentInformation.title = outputName.substringBeforeLast('.')
            document.documentInformation.creator = "DocKit"
            document.documentInformation.producer = "DocKit"
            document.save(output)
            val saved: SavedFile = store.save(outputName, "application/pdf") { out ->
                output.inputStream().use { it.copyTo(out) }
            }
            ToolResult(
                saved,
                LocalizedText(
                    if (uris.size == 1) "1 foto · A4" else "%d fotos · A4",
                    listOf(uris.size),
                ),
            )
        } finally {
            document.close()
            output.delete()
        }
    }

    private fun loadBitmap(uri: Uri, maxSide: Int): Bitmap {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = resolver.openInputStream(uri)
            ?: throw ToolException("No pudimos abrir una de las fotos.")
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw ToolException("No pudimos leer una de las fotos.")
        }

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: throw ToolException("No pudimos leer una de las fotos.")

        val orientation = try {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        bitmap = rotate(bitmap, orientation)

        val largest = max(bitmap.width, bitmap.height)
        if (largest > maxSide) {
            val scale = maxSide.toFloat() / largest
            val scaled = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
            if (scaled !== bitmap) bitmap.recycle()
            bitmap = scaled
        }

        if (bitmap.hasAlpha()) {
            val flattened = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(flattened)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(bitmap, 0f, 0f, null)
            bitmap.recycle()
            bitmap = flattened
        }
        return bitmap
    }

    private fun rotate(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private companion object {
        const val MAX_SIDE = 1800
        const val MARGIN = 24f
        const val A4_SHORT = 595.28f
        const val A4_LONG = 841.89f
    }
}
