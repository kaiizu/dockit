package com.dockit.app.core

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.dockit.app.data.CompressMode
import com.dockit.app.data.LocalizedText
import com.dockit.app.data.ToolResult
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Collections
import java.util.IdentityHashMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class PdfCompressor(
    private val temp: TempFiles,
    private val store: FileStore,
) {

    private data class Replacement(
        val bytes: ByteArray,
        val width: Int,
        val height: Int,
    )

    suspend fun compress(
        uri: Uri,
        mode: CompressMode,
        outputName: String,
        onProgress: (Float) -> Unit,
    ): ToolResult = withContext(Dispatchers.IO) {
        val source = temp.copyFrom(uri, ".pdf")
        val candidate = temp.newFile(".pdf")
        try {
            when (mode) {
                CompressMode.Balanced -> compressImages(source, candidate, onProgress)
                CompressMode.Maximum -> rasterize(source, candidate, onProgress)
            }
            val sourcePages = countPages(source)
            val candidatePages = runCatching { countPages(candidate) }.getOrNull()
            val originalSize = source.length()
            val newSize = candidate.length()
            val useCandidate = candidatePages == sourcePages && newSize in 1 until originalSize
            val fileToSave = if (useCandidate) candidate else source
            val saved = store.save(outputName, "application/pdf") { out ->
                fileToSave.inputStream().use { it.copyTo(out) }
            }
            val detail = if (useCandidate) {
                val percent = (((originalSize - newSize) * 100) / originalSize).toInt()
                LocalizedText(
                    if (percent > 0) {
                        "Ahorraste %d%% · de %s a %s"
                    } else {
                        "Reducción %d%% · de %s a %s"
                    },
                    listOf(percent, formatBytes(originalSize), formatBytes(newSize)),
                )
            } else {
                LocalizedText("No pudimos reducirlo más. Guardamos una copia del original.")
            }
            ToolResult(saved, detail)
        } finally {
            source.delete()
            candidate.delete()
        }
    }

    private suspend fun compressImages(source: File, output: File, onProgress: (Float) -> Unit) {
        val document = PDDocument.load(source, "", PdfInspector.memorySetting(temp))
        try {
            clearMetadata(document, output.nameWithoutExtension)
            val visited = Collections.newSetFromMap(IdentityHashMap<COSDictionary, Boolean>())
            val pages = document.numberOfPages
            for (index in 0 until pages) {
                currentCoroutineContext().ensureActive()
                val page = document.getPage(index)
                processResources(page.resources, visited)
                onProgress((index + 1).toFloat() / pages)
            }
            document.save(output)
        } finally {
            document.close()
        }
    }

    private fun processResources(resources: PDResources?, visited: MutableSet<COSDictionary>) {
        if (resources == null) return
        val names = try {
            resources.xObjectNames.toList()
        } catch (_: Exception) {
            return
        }
        names.forEach { name ->
            val xObject = try {
                resources.getXObject(name)
            } catch (_: Exception) {
                null
            } ?: return@forEach

            when (xObject) {
                is PDImageXObject -> {
                    if (!visited.add(xObject.cosObject)) return@forEach
                    val replacement = try {
                        prepareReplacement(xObject)
                    } catch (_: Exception) {
                        null
                    } ?: return@forEach
                    // Si la escritura falla, la operación se aborta: nunca se guarda
                    // un PDF con el diccionario de la imagen a medio actualizar.
                    applyReplacement(xObject, replacement)
                }
                is PDFormXObject -> {
                    if (!visited.add(xObject.cosObject)) return@forEach
                    processResources(xObject.resources, visited)
                }
            }
        }
    }

    private fun prepareReplacement(image: PDImageXObject): Replacement? {
        val width = image.width
        val height = image.height
        if (width < 96 || height < 96) return null
        if (image.isStencil) return null
        if (image.getSoftMask() != null || image.getMask() != null || image.getColorKeyMask() != null) return null

        val length = image.cosObject.getInt(COSName.LENGTH, 0)
        val suffix = try {
            image.suffix
        } catch (_: Exception) {
            null
        }
        if (width <= MAX_SIDE && height <= MAX_SIDE && suffix == "jpg" && length in 1..300_000) return null

        val original = image.getImage() ?: return null
        val scale = min(MAX_SIDE.toFloat() / width, MAX_SIDE.toFloat() / height).coerceAtMost(1f)
        val newWidth = (width * scale).toInt().coerceAtLeast(1)
        val newHeight = (height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(original, newWidth, newHeight, true)
        } else {
            original
        }

        val jpeg: ByteArray? = try {
            ByteArrayOutputStream().use { stream ->
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)) {
                    null
                } else {
                    stream.toByteArray()
                }
            }
        } finally {
            if (scaled !== original) scaled.recycle()
            original.recycle()
        }

        if (jpeg == null || jpeg.isEmpty()) return null
        if (length in 1..jpeg.size) return null
        return Replacement(jpeg, newWidth, newHeight)
    }

    private fun applyReplacement(image: PDImageXObject, replacement: Replacement) {
        val cos = image.cosObject
        cos.removeItem(COSName.SMASK)
        cos.removeItem(COSName.MASK)
        cos.removeItem(COSName.DECODE)
        cos.removeItem(COSName.DECODE_PARMS)
        cos.removeItem(COSName.DL)
        cos.removeItem(COSName.IMAGE_MASK)
        image.width = replacement.width
        image.height = replacement.height
        image.bitsPerComponent = 8
        image.colorSpace = PDDeviceRGB.INSTANCE
        cos.setItem(COSName.FILTER, COSName.DCT_DECODE)
        cos.createRawOutputStream().use { it.write(replacement.bytes) }
    }

    private suspend fun rasterize(source: File, output: File, onProgress: (Float) -> Unit) {
        val descriptor = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            val renderer = try {
                PdfRenderer(descriptor)
            } catch (_: SecurityException) {
                throw ToolException("Este PDF tiene contraseña. Quítala y vuelve a intentarlo.")
            }
            renderer.use { pdf ->
                val document = PDDocument(PdfInspector.memorySetting(temp))
                try {
                    val pageCount = pdf.pageCount
                    if (pageCount == 0) throw ToolException("Ese PDF no tiene páginas.")
                    for (index in 0 until pageCount) {
                        currentCoroutineContext().ensureActive()
                        val page = pdf.openPage(index)
                        try {
                            val widthPt = page.width.toFloat().coerceAtLeast(1f)
                            val heightPt = page.height.toFloat().coerceAtLeast(1f)
                            val scale = rasterScale(widthPt, heightPt)
                            val bitmap = Bitmap.createBitmap(
                                (widthPt * scale).toInt().coerceAtLeast(1),
                                (heightPt * scale).toInt().coerceAtLeast(1),
                                Bitmap.Config.ARGB_8888
                            )
                            try {
                                bitmap.eraseColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val image = JPEGFactory.createFromImage(document, bitmap, 0.62f)
                                val pdfPage = PDPage(PDRectangle(widthPt, heightPt))
                                document.addPage(pdfPage)
                                PDPageContentStream(document, pdfPage).use { stream ->
                                    stream.drawImage(image, 0f, 0f, widthPt, heightPt)
                                }
                            } finally {
                                bitmap.recycle()
                            }
                        } finally {
                            page.close()
                        }
                        onProgress((index + 1).toFloat() / pageCount)
                    }
                    clearMetadata(document, output.nameWithoutExtension)
                    document.save(output)
                } finally {
                    document.close()
                }
            }
        } finally {
            descriptor.close()
        }
    }

    private fun rasterScale(widthPt: Float, heightPt: Float): Float {
        val base = RENDER_DPI / 72f
        val side = MAX_RASTER_SIDE / max(widthPt, heightPt)
        val area = sqrt(MAX_RASTER_PIXELS / (widthPt * heightPt)).toFloat()
        return minOf(base, side, area).coerceAtLeast(0.25f)
    }

    private fun clearMetadata(document: PDDocument, title: String) {
        val info = document.documentInformation
        try {
            info.cosObject.clear()
        } catch (_: Exception) {
        }
        info.title = title
        info.creator = "DocKit"
        info.producer = "DocKit"
        document.documentCatalog.metadata = null
        document.documentCatalog.cosObject.removeItem(COSName.METADATA)
    }

    private fun countPages(file: File): Int {
        return PDDocument.load(file, "", PdfInspector.memorySetting(temp)).use { it.numberOfPages }
    }

    private companion object {
        const val MAX_SIDE = 1600
        const val JPEG_QUALITY = 78
        const val RENDER_DPI = 150f
        const val MAX_RASTER_SIDE = 2400f
        const val MAX_RASTER_PIXELS = 12_000_000f
    }
}
