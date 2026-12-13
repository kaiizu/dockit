package com.dockit.app.core

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException

class TempFiles(private val context: Context) {

    val dir: File
        get() = File(context.cacheDir, "dockit").apply { mkdirs() }

    fun newFile(suffix: String): File = File.createTempFile("dockit_", suffix, dir)

    fun copyFrom(uri: Uri, suffix: String): File {
        val file = newFile(suffix)
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("No se pudo abrir el archivo")
            input.use { source ->
                file.outputStream().use { target -> source.copyTo(target) }
            }
            return file
        } catch (t: Throwable) {
            file.delete()
            throw t
        }
    }

    fun clearOld() {
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000
        dir.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
    }
}
