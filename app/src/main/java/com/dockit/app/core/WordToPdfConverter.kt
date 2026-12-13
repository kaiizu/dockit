package com.dockit.app.core

import android.net.Uri
import com.dockit.app.data.LocalizedText
import com.dockit.app.data.SavedFile
import com.dockit.app.data.ToolResult
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile
import kotlin.math.max
import kotlin.math.min

class WordToPdfConverter(
    private val temp: TempFiles,
    private val store: FileStore,
) {

    private data class StyledText(
        val text: String,
        val bold: Boolean,
        val italic: Boolean,
        val size: Float,
    )

    private data class LayoutLine(
        val segments: List<StyledText>,
        val width: Float,
        val maxSize: Float,
        val align: DocxAlignment,
        val indent: Float,
        val spaceBefore: Float,
        val spaceAfter: Float,
        val bullet: Boolean,
        val pageBreakAfter: Boolean,
    ) {
        val lineHeight: Float get() = maxSize * 1.34f
    }

    private data class PageLine(val line: LayoutLine, val baseline: Float)

    private data class BlockStyle(
        val size: Float,
        val bold: Boolean,
        val spaceBefore: Float,
        val spaceAfter: Float,
    )

    suspend fun convert(
        uri: Uri,
        outputName: String,
        onProgress: (Float) -> Unit,
    ): ToolResult = withContext(Dispatchers.IO) {
        val source = temp.copyFrom(uri, ".docx")
        val output = temp.newFile(".pdf")
        var pageCount = 0
        try {
            val word = openDocument(source)
            val hasText = word.paragraphs.any { paragraph ->
                paragraph.runs.any { it.text.any { ch -> !ch.isWhitespace() } }
            }
            if (!hasText) {
                throw ToolException("Ese Word no tiene texto que podamos convertir.")
            }

            val document = PDDocument(PdfInspector.memorySetting(temp))
            try {
                val lines = layout(word.paragraphs)
                val pages = paginate(lines)
                pageCount = pages.size
                pages.forEachIndexed { index, pageLines ->
                    currentCoroutineContext().ensureActive()
                    val page = PDPage(PDRectangle.A4)
                    document.addPage(page)
                    PDPageContentStream(document, page).use { stream ->
                        drawPage(stream, pageLines)
                    }
                    onProgress((index + 1).toFloat() / pages.size)
                }
                document.documentInformation.title = outputName.substringBeforeLast('.')
                document.documentInformation.creator = "DocKit"
                document.documentInformation.producer = "DocKit"
                document.save(output)
            } finally {
                document.close()
            }

            val saved: SavedFile = store.save(outputName, "application/pdf") { out ->
                output.inputStream().use { it.copyTo(out) }
            }
            val detail = LocalizedText(
                if (pageCount == 1) "1 página · formato básico" else "%d páginas · formato básico",
                listOf(pageCount),
            )
            ToolResult(saved, detail)
        } finally {
            source.delete()
            output.delete()
        }
    }

    private fun openDocument(file: File): DocxDocument {
        return try {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry("word/document.xml")
                    ?: throw ToolException("Ese archivo no parece un Word (.docx).")
                if (entry.size > 30L * 1024 * 1024) {
                    throw ToolException("Ese Word es demasiado grande para convertirlo.")
                }
                zip.getInputStream(entry).use { DocxParser.parse(it) }
            }
        } catch (t: ToolException) {
            throw t
        } catch (_: Throwable) {
            throw ToolException("No pudimos leer este Word. Puede estar dañado o protegido.")
        }
    }

    private fun layout(paragraphs: List<DocxParagraph>): List<LayoutLine> {
        val result = mutableListOf<LayoutLine>()
        paragraphs.forEach { paragraph ->
            val block = blockStyle(paragraph.style)
            val runs = paragraph.runs.ifEmpty {
                listOf(DocxRun(" ", false, false, null))
            }
            val wrapped = wrapParagraph(paragraph, runs, block)
            if (wrapped.isEmpty()) {
                result.add(
                    LayoutLine(
                        segments = listOf(StyledText(" ", false, false, block.size)),
                        width = 0f,
                        maxSize = block.size,
                        align = paragraph.alignment,
                        indent = 0f,
                        spaceBefore = block.spaceBefore,
                        spaceAfter = block.spaceAfter,
                        bullet = false,
                        pageBreakAfter = paragraph.pageBreakAfter,
                    )
                )
            } else {
                wrapped.forEachIndexed { index, line ->
                    result.add(
                        line.copy(
                            spaceBefore = if (index == 0) block.spaceBefore else 0f,
                            spaceAfter = if (index == wrapped.lastIndex) block.spaceAfter else 0f,
                            pageBreakAfter = index == wrapped.lastIndex && paragraph.pageBreakAfter,
                        )
                    )
                }
            }
        }
        return result
    }

    private fun wrapParagraph(
        paragraph: DocxParagraph,
        runs: List<DocxRun>,
        block: BlockStyle,
    ): List<LayoutLine> {
        val indent = if (paragraph.bullet) 18f else 0f
        val available = PAGE_WIDTH - MARGIN * 2 - indent
        val lines = mutableListOf<LayoutLine>()
        val current = mutableListOf<StyledText>()
        var currentWidth = 0f
        var currentMax = block.size
        var firstLine = true

        fun flush() {
            while (current.isNotEmpty() && current.last().text.isBlank()) {
                current.removeAt(current.lastIndex)
            }
            if (current.isEmpty()) {
                currentWidth = 0f
                currentMax = block.size
                return
            }
            lines.add(
                LayoutLine(
                    segments = current.toList(),
                    width = currentWidth,
                    maxSize = currentMax,
                    align = paragraph.alignment,
                    indent = indent,
                    spaceBefore = 0f,
                    spaceAfter = 0f,
                    bullet = paragraph.bullet && firstLine,
                    pageBreakAfter = false,
                )
            )
            firstLine = false
            current.clear()
            currentWidth = 0f
            currentMax = block.size
        }

        fun addToken(text: String, bold: Boolean, italic: Boolean, size: Float) {
            if (text.isEmpty()) return
            val token = StyledText(text, bold, italic, size)
            val tokenWidth = measure(token)
            if (token.text.isBlank()) {
                if (current.isNotEmpty()) {
                    current.add(token)
                    currentWidth += tokenWidth
                }
                return
            }
            if (currentWidth + tokenWidth <= available || current.isEmpty()) {
                if (tokenWidth <= available) {
                    current.add(token)
                    currentWidth += tokenWidth
                    currentMax = max(currentMax, size)
                } else {
                    var buffer = StringBuilder()
                    token.text.forEach { ch ->
                        val candidate = buffer.toString() + ch
                        val candidateToken = token.copy(text = candidate)
                        if (buffer.isNotEmpty() && measure(candidateToken) > available) {
                            current.add(token.copy(text = buffer.toString()))
                            currentWidth += measure(token.copy(text = buffer.toString()))
                            currentMax = max(currentMax, size)
                            flush()
                            buffer = StringBuilder().append(ch)
                        } else {
                            buffer.append(ch)
                        }
                    }
                    if (buffer.isNotEmpty()) {
                        val rest = token.copy(text = buffer.toString())
                        current.add(rest)
                        currentWidth += measure(rest)
                        currentMax = max(currentMax, size)
                    }
                }
            } else {
                flush()
                addToken(text, bold, italic, size)
            }
        }

        runs.forEach { run ->
            val size = run.sizeHalfPoints
                ?.let { it / 2f }
                ?.coerceIn(6f, 48f)
                ?: block.size
            val bold = block.bold || run.bold
            val text = sanitize(run.text)
            if (text.isBlank()) {
                if (run.text.isNotBlank()) {
                    // Run con caracteres no compatibles: se conserva un espacio.
                    addToken(" ", bold, run.italic, size)
                }
                return@forEach
            }
            Regex("\\s+|\\S+").findAll(text).forEach { match ->
                addToken(
                    text = match.value,
                    bold = bold,
                    italic = run.italic,
                    size = size,
                )
            }
        }
        flush()
        return lines
    }

    private fun paginate(lines: List<LayoutLine>): List<List<PageLine>> {
        val pages = mutableListOf<MutableList<PageLine>>()
        var current = mutableListOf<PageLine>()
        var y = PAGE_HEIGHT - MARGIN

        fun newPage() {
            if (current.isNotEmpty()) pages.add(current)
            current = mutableListOf()
            y = PAGE_HEIGHT - MARGIN
        }

        lines.forEach { line ->
            val required = line.spaceBefore + line.lineHeight
            if (current.isNotEmpty() && y - required < MARGIN) {
                newPage()
            }
            y -= line.spaceBefore
            val top = y
            y -= line.lineHeight
            val baseline = top - line.maxSize * 0.82f
            current.add(PageLine(line, baseline))
            y -= line.spaceAfter
            if (line.pageBreakAfter) newPage()
        }
        if (current.isNotEmpty()) pages.add(current)
        return pages
    }

    private fun drawPage(stream: PDPageContentStream, lines: List<PageLine>) {
        lines.forEach { pageLine ->
            val line = pageLine.line
            if (line.segments.isEmpty()) return@forEach
            val available = PAGE_WIDTH - MARGIN * 2 - line.indent
            val alignOffset = when (line.align) {
                DocxAlignment.Center -> ((available - line.width) / 2f).coerceAtLeast(0f)
                DocxAlignment.Right -> (available - line.width).coerceAtLeast(0f)
                DocxAlignment.Left -> 0f
            }
            val x = MARGIN + line.indent + alignOffset

            if (line.bullet) {
                stream.beginText()
                stream.setFont(fontRegular, min(line.maxSize, 12f))
                stream.newLineAtOffset(MARGIN + 4f, pageLine.baseline)
                stream.showText("•")
                stream.endText()
            }

            stream.beginText()
            stream.newLineAtOffset(x, pageLine.baseline)
            line.segments.forEach { segment ->
                if (segment.text.isEmpty()) return@forEach
                val font = fontFor(segment.bold, segment.italic)
                stream.setFont(font, segment.size)
                stream.showText(segment.text)
            }
            stream.endText()
        }
    }

    private fun measure(segment: StyledText): Float {
        return try {
            fontFor(segment.bold, segment.italic).getStringWidth(segment.text) / 1000f * segment.size
        } catch (_: Exception) {
            segment.text.length * segment.size * 0.5f
        }
    }

    private fun fontFor(bold: Boolean, italic: Boolean): PDType1Font = when {
        bold && italic -> fontBoldItalic
        bold -> fontBold
        italic -> fontItalic
        else -> fontRegular
    }

    private fun blockStyle(style: DocxStyle): BlockStyle = when (style) {
        DocxStyle.Title -> BlockStyle(size = 24f, bold = true, spaceBefore = 0f, spaceAfter = 16f)
        DocxStyle.Heading1 -> BlockStyle(size = 18f, bold = true, spaceBefore = 16f, spaceAfter = 8f)
        DocxStyle.Heading2 -> BlockStyle(size = 14.5f, bold = true, spaceBefore = 12f, spaceAfter = 6f)
        DocxStyle.Heading3 -> BlockStyle(size = 12.5f, bold = true, spaceBefore = 10f, spaceAfter = 4f)
        DocxStyle.Normal -> BlockStyle(size = 11f, bold = false, spaceBefore = 0f, spaceAfter = 6f)
    }

    private fun sanitize(input: String): String {
        val out = StringBuilder(input.length)
        input.forEach { ch ->
            when (ch) {
                '\u00A0' -> out.append(' ')
                '\u2018', '\u2019' -> out.append('\'')
                '\u201C', '\u201D' -> out.append('"')
                '\u2013', '\u2014' -> out.append('-')
                '\u2026' -> out.append("...")
                '\t', '\n', '\r' -> out.append(' ')
                else -> when {
                    ch.code in 32..126 -> out.append(ch)
                    ch.code in 160..255 -> out.append(ch)
                    ch == '•' || ch == '€' -> out.append(ch)
                    ch.isWhitespace() -> out.append(' ')
                    else -> Unit
                }
            }
        }
        return out.toString()
    }

    private companion object {
        const val PAGE_WIDTH = 595.28f
        const val PAGE_HEIGHT = 841.89f
        const val MARGIN = 56f

        val fontRegular = PDType1Font.HELVETICA
        val fontBold = PDType1Font.HELVETICA_BOLD
        val fontItalic = PDType1Font.HELVETICA_OBLIQUE
        val fontBoldItalic = PDType1Font.HELVETICA_BOLD_OBLIQUE
    }
}
