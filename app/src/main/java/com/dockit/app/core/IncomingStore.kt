package com.dockit.app.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream

data class IncomingFile(
    val id: Long,
    val file: File,
    val name: String,
    val mime: String,
    val sizeBytes: Long,
    val addedAt: Long,
)

/**
 * Bandeja persistente para documentos que llegan desde Compartir o "Abrir con".
 * Se guarda una copia en filesDir/inbox para no depender del permiso temporal
 * del URI original.
 */
class IncomingStore(private val context: Context) {

    private val dir = File(context.filesDir, "inbox").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("dockit_inbox", Context.MODE_PRIVATE)
    private val openChannel = Channel<Unit>(Channel.CONFLATED)

    private val _files = MutableStateFlow(load())
    val files = _files.asStateFlow()
    val openRequests = openChannel.receiveAsFlow()

    fun requestOpen() {
        openChannel.trySend(Unit)
    }

    fun uriFor(item: IncomingFile): Uri =
        FileProvider.getUriForFile(context, context.packageName + ".fileprovider", item.file)

    suspend fun addFromUris(uris: List<Uri>, fallbackMime: Map<Uri, String?> = emptyMap()): Int =
        withContext(Dispatchers.IO) {
            if (uris.isEmpty()) return@withContext 0
            val current = _files.value.toMutableList()
            val incoming = mutableListOf<IncomingFile>()
            for (uri in uris) {
                val mime = resolveMime(uri, fallbackMime[uri]) ?: continue
                val displayName = queryDisplayName(uri)
                    ?: uri.lastPathSegment?.substringAfterLast('/')
                    ?: "documento"
                val extension = if (mime == MIME_PDF) "pdf" else "docx"
                val id = System.currentTimeMillis() * 1000 + incoming.size
                val safeName = withExtension(sanitizeFileName(displayName), extension)
                val stem = safeName.substringBeforeLast('.', safeName)
                val fileExtension = safeName.substringAfterLast('.', extension)
                var copyIndex = 1
                var destination = File(dir, safeName)
                while (destination.exists()) {
                    destination = File(dir, "$stem ($copyIndex).$fileExtension")
                    copyIndex += 1
                }
                try {
                    val input = if (uri.scheme == "file") {
                        FileInputStream(File(uri.path ?: return@withContext 0))
                    } else {
                        context.contentResolver.openInputStream(uri)
                    } ?: continue
                    input.use { source ->
                        destination.outputStream().use { target -> source.copyTo(target) }
                    }
                    incoming.add(
                        IncomingFile(
                            id = id,
                            file = destination,
                            name = destination.name,
                            mime = mime,
                            sizeBytes = destination.length(),
                            addedAt = System.currentTimeMillis(),
                        ),
                    )
                } catch (_: Throwable) {
                    destination.delete()
                }
            }
            if (incoming.isEmpty()) return@withContext 0

            val merged = (incoming + current).sortedByDescending { it.addedAt }
            val kept = merged.take(MAX_FILES)
            merged.drop(MAX_FILES).forEach { old ->
                old.file.delete()
            }
            persist(kept)
            _files.value = kept
            incoming.size
        }

    fun remove(item: IncomingFile) {
        item.file.delete()
        val next = _files.value.filterNot { it.id == item.id }
        persist(next)
        _files.value = next
    }

    fun clear() {
        _files.value.forEach { it.file.delete() }
        persist(emptyList())
        _files.value = emptyList()
    }

    private fun resolveMime(uri: Uri, hint: String?): String? {
        val type = hint ?: try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        if (type == MIME_PDF || type == MIME_DOCX) return type
        val name = queryDisplayName(uri) ?: uri.lastPathSegment ?: return null
        return when {
            name.endsWith(".pdf", ignoreCase = true) -> MIME_PDF
            name.endsWith(".docx", ignoreCase = true) -> MIME_DOCX
            else -> null
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) {
                    cursor.getString(0)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun sanitizeFileName(name: String): String {
        val cleaned = name.trim()
            .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_")
            .trim('.', ' ')
        if (cleaned.isEmpty()) return "documento"
        if (cleaned.length <= 90) return cleaned
        val extension = cleaned.substringAfterLast('.', "")
        val stem = cleaned.substringBeforeLast('.', cleaned).take(80)
        return if (extension.isEmpty()) cleaned.take(90) else "$stem.$extension"
    }

    private fun withExtension(name: String, extension: String): String {
        val trimmed = name.trim().ifEmpty { "documento" }
        return if (trimmed.endsWith(".$extension", ignoreCase = true)) {
            trimmed
        } else {
            "$trimmed.$extension"
        }
    }

    private fun load(): List<IncomingFile> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val fileName = obj.optString("fileName")
                    val file = File(dir, fileName)
                    if (fileName.isBlank() || !file.exists()) continue
                    add(
                        IncomingFile(
                            id = obj.optLong("id", 0L),
                            file = file,
                            name = obj.optString("name", file.name),
                            mime = obj.optString("mime", MIME_PDF),
                            sizeBytes = file.length(),
                            addedAt = obj.optLong("addedAt", 0L),
                        ),
                    )
                }
            }.sortedByDescending { it.addedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist(items: List<IncomingFile>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("fileName", item.file.name)
                    put("name", item.name)
                    put("mime", item.mime)
                    put("addedAt", item.addedAt)
                },
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    companion object {
        const val MIME_PDF = "application/pdf"
        const val MIME_DOCX =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        const val MAX_FILES = 20
        private const val KEY = "items"
    }
}
