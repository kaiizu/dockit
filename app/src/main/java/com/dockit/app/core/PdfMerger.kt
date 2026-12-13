package com.dockit.app.core

import android.net.Uri
import com.dockit.app.data.SavedFile
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class PdfMerger(
    private val temp: TempFiles,
    private val store: FileStore,
) {
    suspend fun merge(
        uris: List<Uri>,
        outputName: String,
        onProgress: (Float) -> Unit,
    ): SavedFile = withContext(Dispatchers.IO) {
        if (uris.size < 2) throw ToolException("Elige al menos dos PDF.")
        val output = temp.newFile(".pdf")
        val document = PDDocument(PdfInspector.memorySetting(temp))
        try {
            val merger = PDFMergerUtility()
            uris.forEachIndexed { index, uri ->
                currentCoroutineContext().ensureActive()
                val sourceFile = temp.copyFrom(uri, ".pdf")
                try {
                    PDDocument.load(sourceFile, "", PdfInspector.memorySetting(temp)).use { source ->
                        merger.appendDocument(document, source)
                    }
                } finally {
                    sourceFile.delete()
                }
                onProgress((index + 1).toFloat() / uris.size)
            }
            if (document.numberOfPages == 0) {
                throw ToolException("No se pudieron leer los PDF que elegiste.")
            }
            document.documentInformation.title = outputName.substringBeforeLast('.')
            document.documentInformation.creator = "DocKit"
            document.documentInformation.producer = "DocKit"
            document.version = 1.7f
            document.save(output)
            store.save(outputName, "application/pdf") { out ->
                output.inputStream().use { it.copyTo(out) }
            }
        } finally {
            document.close()
            output.delete()
        }
    }
}
