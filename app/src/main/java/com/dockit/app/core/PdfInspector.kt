package com.dockit.app.core

import android.content.Context
import android.net.Uri
import com.dockit.app.data.PdfItem
import com.dockit.app.data.WordItem
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.zip.ZipFile

object PdfInspector {

    private const val MEMORY = 24L * 1024 * 1024

    suspend fun inspect(context: Context, uri: Uri, temp: TempFiles): PdfItem =
        withContext(Dispatchers.IO) {
            val name = context.displayName(uri)
                ?: if (Locale.getDefault().language == "en") "Document.pdf" else "Documento.pdf"
            val size = context.fileSize(uri)
            val file = try {
                temp.copyFrom(uri, ".pdf")
            } catch (_: Exception) {
                return@withContext PdfItem(uri, name, size, 0, "No pudimos abrir este archivo.")
            }
            try {
                val setting = MemoryUsageSetting.setupMixed(MEMORY).setTempDir(temp.dir)
                PDDocument.load(file, "", setting).use { doc ->
                    PdfItem(uri, name, size, doc.numberOfPages)
                }
            } catch (_: InvalidPasswordException) {
                PdfItem(uri, name, size, 0, "Este PDF tiene contraseña. Quítala y vuelve a intentarlo.")
            } catch (_: Throwable) {
                PdfItem(uri, name, size, 0, "No pudimos leer este PDF. Puede estar dañado.")
            } finally {
                file.delete()
            }
        }

    suspend fun inspectWord(context: Context, uri: Uri, temp: TempFiles): WordItem =
        withContext(Dispatchers.IO) {
            val name = context.displayName(uri)
                ?: if (Locale.getDefault().language == "en") "Document.docx" else "Documento.docx"
            val size = context.fileSize(uri)
            val file = try {
                temp.copyFrom(uri, ".docx")
            } catch (_: Exception) {
                return@withContext WordItem(uri, name, size, false, "No pudimos abrir este archivo.")
            }
            try {
                ZipFile(file).use { zip ->
                    val valid = zip.getEntry("word/document.xml") != null
                    if (valid) WordItem(uri, name, size, true)
                    else WordItem(uri, name, size, false, "Ese archivo no parece un Word (.docx).")
                }
            } catch (_: Throwable) {
                WordItem(uri, name, size, false, "Solo podemos leer archivos .docx.")
            } finally {
                file.delete()
            }
        }

    fun memorySetting(temp: TempFiles): MemoryUsageSetting =
        MemoryUsageSetting.setupMixed(MEMORY).setTempDir(temp.dir)
}
