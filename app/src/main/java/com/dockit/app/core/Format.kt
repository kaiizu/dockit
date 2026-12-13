package com.dockit.app.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private fun isEnglish(): Boolean = Locale.getDefault().language == "en"

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 KB"
    val kb = bytes / 1024.0
    return when {
        kb < 1000 -> String.format(Locale.getDefault(), "%.0f KB", kb.coerceAtLeast(1.0))
        kb < 1024 * 1000 -> String.format(Locale.getDefault(), "%.1f MB", kb / 1024.0)
        else -> String.format(Locale.getDefault(), "%.2f GB", kb / (1024.0 * 1024.0))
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
    return withoutExt.ifBlank { if (isEnglish()) "Document" else "Documento" }.take(60)
}

fun timestampName(prefix: String, extension: String): String {
    val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
    return sanitizeFileName("${prefix}_$stamp.$extension")
}

fun formatRelativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = abs(now - timestamp)
    val minutes = diff / 60_000
    val days = diff / (24 * 60 * 60 * 1000)
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
    return when {
        minutes < 1 -> if (isEnglish()) "Just now" else "Hace un momento"
        minutes < 60 -> if (isEnglish()) "$minutes min ago" else "Hace $minutes min"
        days == 0L -> if (isEnglish()) "Today, $time" else "Hoy, $time"
        days == 1L -> if (isEnglish()) "Yesterday, $time" else "Ayer, $time"
        days < 7 -> if (isEnglish()) "$days days ago" else "Hace $days días"
        else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(timestamp))
    }
}

fun shortDate(timestamp: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(timestamp))
