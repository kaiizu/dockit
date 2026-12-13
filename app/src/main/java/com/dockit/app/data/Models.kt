package com.dockit.app.data

import android.net.Uri

data class SavedFile(
    val uri: Uri,
    val name: String,
    val mime: String,
    val sizeBytes: Long,
    val location: String,
)

data class LocalizedText(
    val spanish: String,
    val args: List<Any> = emptyList(),
)

data class ToolResult(
    val file: SavedFile,
    val detail: LocalizedText? = null,
)

data class RecentFile(
    val uri: String,
    val name: String,
    val mime: String,
    val sizeBytes: Long,
    val tool: String,
    val timestamp: Long,
)

data class PdfItem(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val pages: Int,
    val error: String? = null,
)

data class WordItem(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val valid: Boolean,
    val error: String? = null,
)

data class PhotoItem(
    val uri: Uri,
    val name: String,
)

enum class ToolKind(val key: String, val label: String) {
    Merge("merge", "Unir PDF"),
    Split("split", "Separar PDF"),
    Photo("photo", "Fotos a PDF"),
    Word("word", "Word a PDF"),
    Compress("compress", "Comprimir PDF"),
    Scan("scan", "Escanear documento");

    companion object {
        fun labelFor(key: String): String = entries.firstOrNull { it.key == key }?.label ?: "PDF"
    }
}

enum class CompressMode { Balanced, Maximum }

data class SplitPart(
    val label: String,
    val pages: List<Int>,
)
