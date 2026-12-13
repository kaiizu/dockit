package com.dockit.app.core

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.dockit.app.data.SavedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.OutputStream

class FileStore(private val context: Context) {

    private fun isEnglish(): Boolean =
        context.resources.configuration.locales[0].language == "en"

    suspend fun save(
        name: String,
        mime: String,
        writer: (OutputStream) -> Unit,
    ): SavedFile = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveToDownloads(safeName, mime, writer)
        } else {
            saveToAppStorage(safeName, mime, writer)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToDownloads(name: String, mime: String, writer: (OutputStream) -> Unit): SavedFile {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DocKit")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("No se pudo crear el archivo")
        try {
            val out = resolver.openOutputStream(uri)
                ?: throw IOException("No se pudo escribir el archivo")
            out.use(writer)
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
        val size = querySize(uri)
        val actualName = queryDisplayName(uri) ?: name
        return SavedFile(
            uri,
            actualName,
            mime,
            size,
            if (isEnglish()) "Downloads/DocKit" else "Descargas/DocKit",
        )
    }

    private fun saveToAppStorage(name: String, mime: String, writer: (OutputStream) -> Unit): SavedFile {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        val dir = File(base, "DocKit").apply { mkdirs() }
        val file = uniqueFile(dir, name)
        try {
            file.outputStream().use(writer)
        } catch (t: Throwable) {
            file.delete()
            throw t
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        return SavedFile(
            uri,
            file.name,
            mime,
            file.length(),
            if (isEnglish()) "DocKit storage" else "Almacenamiento de DocKit",
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun querySize(uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
                if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else 0L
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (candidate.createNewFile()) return candidate
        val stem = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var index = 2
        while (true) {
            val suffix = if (ext.isBlank()) " ($index)" else " ($index).$ext"
            candidate = File(dir, stem + suffix)
            if (candidate.createNewFile()) return candidate
            index++
        }
    }

    fun open(saved: SavedFile): Boolean {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(saved.uri, saved.mime)
            clipData = ClipData.newRawUri(saved.name, saved.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun sendIntent(saved: SavedFile): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = saved.mime
            putExtra(Intent.EXTRA_STREAM, saved.uri)
            clipData = ClipData.newRawUri(saved.name, saved.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun share(saved: SavedFile): Boolean {
        val chooser = Intent.createChooser(sendIntent(saved), "Compartir " + saved.name).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun shareToWhatsApp(saved: SavedFile): Boolean {
        val base = sendIntent(saved)
        for (packageName in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val intent = Intent(base)
                .setPackage(packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Prueba con WhatsApp Business o devuelve false.
            }
        }
        return false
    }

    suspend fun export(saved: SavedFile, destination: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val input = context.contentResolver.openInputStream(saved.uri)
                ?: return@withContext false
            input.use { source ->
                val output = context.contentResolver.openOutputStream(destination)
                    ?: return@withContext false
                output.use { target -> source.copyTo(target) }
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
