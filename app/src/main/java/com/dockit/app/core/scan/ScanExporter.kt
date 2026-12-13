package com.dockit.app.core.scan

import com.dockit.app.core.FileStore
import com.dockit.app.core.PdfInspector
import com.dockit.app.core.TempFiles
import com.dockit.app.data.SavedFile
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.min

class ScanExporter(
    private val temp: TempFiles,
    private val store: FileStore,
    private val processor: ScanProcessor,
) {

    suspend fun savePdf(
        pages: List<ScanPage>,
        filter: ScanFilter,
        outputName: String,
        onProgress: (Float) -> Unit,
    ): SavedFile = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) throw com.dockit.app.core.ToolException("No hay páginas para guardar.")
        val output = temp.newFile(".pdf")
        val document = PDDocument(PdfInspector.memorySetting(temp))
        try {
            pages.forEachIndexed { index, page ->
                currentCoroutineContext().ensureActive()
                val raw = processor.loadBitmap(page.rawFile)
                val enhanced = processor.enhance(raw, filter)
                raw.recycle()
                try {
                    val image = JPEGFactory.createFromImage(document, enhanced, 0.9f)
                    val landscape = enhanced.width > enhanced.height
                    val pageWidth = if (landscape) A4_LONG else A4_SHORT
                    val pageHeight = if (landscape) A4_SHORT else A4_LONG
                    val pdfPage = PDPage(PDRectangle(pageWidth, pageHeight))
                    document.addPage(pdfPage)
                    val drawScale = min(
                        pageWidth / image.width.toFloat(),
                        pageHeight / image.height.toFloat(),
                    )
                    val drawWidth = image.width * drawScale
                    val drawHeight = image.height * drawScale
                    val x = (pageWidth - drawWidth) / 2f
                    val y = (pageHeight - drawHeight) / 2f
                    PDPageContentStream(document, pdfPage).use { stream ->
                        stream.drawImage(image, x, y, drawWidth, drawHeight)
                    }
                } finally {
                    enhanced.recycle()
                }
                onProgress((index + 1).toFloat() / pages.size)
            }
            document.documentInformation.title = outputName.substringBeforeLast('.')
            document.documentInformation.creator = "DocKit"
            document.documentInformation.producer = "DocKit"
            document.save(output)
        } finally {
            document.close()
        }
        try {
            store.save(outputName, "application/pdf") { out ->
                output.inputStream().use { it.copyTo(out) }
            }
        } finally {
            output.delete()
        }
    }

    suspend fun savePhotos(
        pages: List<ScanPage>,
        filter: ScanFilter,
        outputBaseName: String,
        onProgress: (Float) -> Unit,
    ): SavedFile = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) throw com.dockit.app.core.ToolException("No hay páginas para guardar.")
        val base = outputBaseName.substringBeforeLast('.')
        val files = mutableListOf<File>()
        try {
            pages.forEachIndexed { index, page ->
                currentCoroutineContext().ensureActive()
                val raw = processor.loadBitmap(page.rawFile)
                val enhanced = processor.enhance(raw, filter)
                raw.recycle()
                val file = temp.newFile(".jpg")
                try {
                    processor.saveJpeg(enhanced, file, 92)
                } finally {
                    enhanced.recycle()
                }
                files.add(file)
                onProgress((index + 1).toFloat() / pages.size)
            }
            if (files.size == 1) {
                val only = files.first()
                return@withContext store.save("$base.jpg", "image/jpeg") { out ->
                    only.inputStream().use { it.copyTo(out) }
                }
            }
            val zip = temp.newFile(".zip")
            try {
                ZipOutputStream(BufferedOutputStream(FileOutputStream(zip))).use { stream ->
                    files.forEachIndexed { index, file ->
                        stream.putNextEntry(ZipEntry("${base}_${(index + 1).toString().padStart(2, '0')}.jpg"))
                        file.inputStream().use { it.copyTo(stream) }
                        stream.closeEntry()
                    }
                }
                store.save("$base.zip", "application/zip") { out ->
                    zip.inputStream().use { it.copyTo(out) }
                }
            } finally {
                zip.delete()
            }
        } finally {
            files.forEach { it.delete() }
        }
    }

    private companion object {
        const val A4_SHORT = 595.28f
        const val A4_LONG = 841.89f
    }
}