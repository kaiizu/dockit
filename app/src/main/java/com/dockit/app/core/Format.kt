package com.dockit.app.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val spanish = Locale("es", "ES")

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 KB"
    val kb = bytes / 1024.0
    return when {
        kb < 1000 -> String.format(spanish, "%.0f KB", kb.coerceAtLeast(1.0))
        kb < 1024 * 1000 -> String.format(spanish, "%.1f MB", kb / 1024.0)
        else -> String.format(spanish, "%.2f GB", kb / (1024.0 * 1024.0))
    }
}

fun sanitizeFileName(raw: String): String {
    val clean = raw
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .replace(Regex("\\s+"), " ")
        .trim()
        .trim('.')
    return if (clean.isBlank()) "DocKit.pdf" else clean.take(96)
}

fun baseName(name: String): String {
    val withoutExt = name.substringBeforeLast('.', name)
    return withoutExt.ifBlank { "Documento" }.take(60)
}

fun timestampName(prefix: String, extension: String): String {
    val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
    return sanitizeFileName("${prefix}_$stamp.$extension")
}

fun formatRelativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = abs(now - timestamp)
    val minutes = diff / 60_000
    val days = diff / (24 * 60 * 60 * 1000)
    val time = SimpleDateFormat("HH:mm", spanish).format(Date(timestamp))
    return when {
        minutes < 1 -> "Hace un momento"
        minutes < 60 -> "Hace $minutes min"
        days == 0L -> "Hoy, $time"
        days == 1L -> "Ayer, $time"
        days < 7 -> "Hace $days días"
        else -> SimpleDateFormat("d MMM", spanish).format(Date(timestamp))
    }
}

fun shortDate(timestamp: Long): String =
    SimpleDateFormat("d MMM yyyy", spanish).format(Date(timestamp))
