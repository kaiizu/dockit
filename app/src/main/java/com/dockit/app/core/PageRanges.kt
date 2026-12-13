package com.dockit.app.core

object PageRanges {

    fun parse(input: String, pageCount: Int): List<Int> {
        val cleaned = input.replace(" ", "")
        if (cleaned.isBlank()) {
            throw ToolException("Escribe las páginas que quieres, por ejemplo 1-3, 5.")
        }
        val pages = sortedSetOf<Int>()
        cleaned.split(',').forEach { part ->
            if (part.isBlank()) return@forEach
            if (part.contains('-')) {
                val pieces = part.split('-')
                if (pieces.size != 2) {
                    throw ToolException("El rango %s no es válido.", listOf(part))
                }
                val start = pieces[0].toIntOrNull()
                    ?: throw ToolException("El rango %s no es válido.", listOf(part))
                val end = pieces[1].toIntOrNull()
                    ?: throw ToolException("El rango %s no es válido.", listOf(part))
                if (start < 1 || end < start || end > pageCount) {
                    throw ToolException(
                    "El rango %s no existe en este PDF (tiene %d páginas).",
                    listOf(part, pageCount),
                )
                }
                for (page in start..end) pages.add(page)
            } else {
                val page = part.toIntOrNull()
                ?: throw ToolException("El número %s no es válido.", listOf(part))
                if (page < 1 || page > pageCount) {
                    throw ToolException(
                    "La página %d no existe en este PDF (tiene %d páginas).",
                    listOf(page, pageCount),
                )
                }
                pages.add(page)
            }
        }
        if (pages.isEmpty()) {
            throw ToolException("Escribe las páginas que quieres, por ejemplo 1-3, 5.")
        }
        return pages.toList()
    }

    fun distribute(pageCount: Int, parts: Int): List<String> {
        if (pageCount <= 0) return emptyList()
        val count = parts.coerceIn(1, pageCount)
        fun boundary(index: Int): Int =
            ((index.toLong() * pageCount + count - 1) / count).toInt()
        return (0 until count).map { index ->
            val start = boundary(index) + 1
            val end = boundary(index + 1)
            if (start == end) "$start" else "$start-$end"
        }
    }

    fun formatPreview(pages: List<Int>): String {
        if (pages.isEmpty()) return ""
        val sorted = pages.sorted()
        val parts = mutableListOf<String>()
        var start = sorted.first()
        var previous = start
        for (index in 1 until sorted.size) {
            val current = sorted[index]
            if (current == previous + 1) {
                previous = current
            } else {
                parts.add(if (start == previous) "$start" else "$start-$previous")
                start = current
                previous = current
            }
        }
        parts.add(if (start == previous) "$start" else "$start-$previous")
        return parts.joinToString(", ")
    }
}
