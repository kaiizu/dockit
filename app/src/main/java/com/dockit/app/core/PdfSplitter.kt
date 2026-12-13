package com.dockit.app.core

import android.net.Uri
import com.dockit.app.data.SavedFile
import com.dockit.app.data.SplitPart
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PdfSplitter(
    private val temp: TempFiles,
    private val store: FileStore,
) {
    data class Outcome(
        val file: SavedFile,
        val parts: Int,
    )

    suspend fun split(
        uri: Uri,
        baseName: String,
        parts: List<SplitPart>,
        zipLabel: String,
        onProgress: (Float) -> Unit,
    ): Outcome = withContext(Dispatchers.IO) {
        val sourceFile = temp.copyFrom(uri, ".pdf")
        try {
            PDDocument.load(sourceFile, "", PdfInspector.memorySetting(temp)).use { source ->
                val pageCount = source.numberOfPages
                if (pageCount == 0) throw ToolException("Ese PDF no tiene páginas.")
                if (parts.isEmpty()) throw ToolException("No hay ninguna parte para crear.")
                parts.forEach { part ->
                    if (part.pages.isEmpty()) {
                        throw ToolException("La parte %s no tiene páginas.", listOf(part.label))
                    }
                    part.pages.forEach { page ->
                        if (page < 1 || page > pageCount) {
                            throw ToolException("La página %d no existe en este PDF.", listOf(page))
                        }
                    }
                }

                val safeBase = sanitizeFileName(baseName)
                    .removeSuffix(".pdf")
                    .removeSuffix(".PDF")
                    .ifBlank { "DocKit" }

                if (parts.size == 1) {
                    val part = parts.first()
                    val pageFile = writePartFile(source, safeBase, part)
                    try {
                        onProgress(1f)
                        val saved = store.save(
                            "${safeBase}_${safeLabel(part.label)}.pdf",
                            "application/pdf",
                        ) { out -> pageFile.inputStream().use { it.copyTo(out) } }
                        return@use Outcome(saved, 1)
                    } finally {
                        pageFile.delete()
                    }
                }

                val zipFile = temp.newFile(".zip")
                try {
                    ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zip ->
                        parts.forEachIndexed { index, part ->
                            currentCoroutineContext().ensureActive()
                            val pageFile = writePartFile(source, safeBase, part)
                            try {
                                val entryName = safeEntryName(
                                    "${safeBase}_${safeLabel(part.label)}.pdf"
                                )
                                zip.putNextEntry(ZipEntry(entryName))
                                pageFile.inputStream().use { it.copyTo(zip) }
                                zip.closeEntry()
                            } finally {
                                pageFile.delete()
                            }
                            onProgress((index + 1).toFloat() / parts.size)
                        }
                    }
                    val safeZipLabel = safeLabel(zipLabel).ifBlank { "partes" }
                    val saved = store.save(
                        "${safeBase}_${safeZipLabel}.zip",
                        "application/zip",
                    ) { out -> zipFile.inputStream().use { it.copyTo(out) } }
                    return@use Outcome(saved, parts.size)
                } finally {
                    zipFile.delete()
                }
            }
        } finally {
            sourceFile.delete()
        }
    }

    private fun writePartFile(source: PDDocument, safeBase: String, part: SplitPart): File {
        val outputFile = temp.newFile(".pdf")
        try {
            val output = PDDocument(PdfInspector.memorySetting(temp))
            try {
                part.pages.forEach { pageNumber ->
                    output.importPage(source.getPage(pageNumber - 1))
                }
                output.documentInformation.title =
                    "$safeBase · ${part.label.replace('_', ' ')}"
                output.documentInformation.creator = "DocKit"
                output.save(outputFile)
            } finally {
                output.close()
            }
            return outputFile
        } catch (t: Throwable) {
            outputFile.delete()
            throw t
        }
    }

    private fun safeLabel(label: String): String {
        val cleaned = buildString {
            label.forEach { ch ->
                when {
                    ch in "\\/:*?\"<>|" -> append('_')
                    ch.code < 32 -> append('_')
                    else -> append(ch)
                }
            }
        }
        return cleaned.ifBlank { "parte" }.take(60)
    }

    private fun safeEntryName(name: String): String {
        val cleaned = buildString {
            name.forEach { ch ->
                when {
                    ch in "\\/:*?\"<>|" -> append('_')
                    ch.code < 32 -> append('_')
                    else -> append(ch)
                }
            }
        }
        return cleaned.ifBlank { "parte.pdf" }.take(120)
    }
}
