package com.dockit.app.core

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.util.Locale

data class DocxRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val sizeHalfPoints: Int? = null,
)

enum class DocxStyle { Normal, Title, Heading1, Heading2, Heading3 }
enum class DocxAlignment { Left, Center, Right }

data class DocxParagraph(
    val runs: List<DocxRun>,
    val style: DocxStyle,
    val alignment: DocxAlignment,
    val bullet: Boolean,
    val pageBreakAfter: Boolean,
)

data class DocxDocument(val paragraphs: List<DocxParagraph>)

object DocxParser {

    private const val W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

    fun parse(input: InputStream): DocxDocument {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(input, null)

        val paragraphs = mutableListOf<DocxParagraph>()
        var runs = mutableListOf<DocxRun>()
        var runText = StringBuilder()
        var runBold = false
        var runItalic = false
        var runSize: Int? = null
        var inRun = false
        var inText = false

        var styleId: String? = null
        var alignment = DocxAlignment.Left
        var bullet = false
        var outlineLevel: Int? = null
        var pageBreakAfter = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "p" -> {
                        runs = mutableListOf()
                        styleId = null
                        alignment = DocxAlignment.Left
                        bullet = false
                        outlineLevel = null
                        pageBreakAfter = false
                    }
                    "pStyle" -> styleId = parser.getAttributeValue(W, "val")
                    "jc" -> alignment = when (parser.getAttributeValue(W, "val")) {
                        "center" -> DocxAlignment.Center
                        "right", "end" -> DocxAlignment.Right
                        else -> DocxAlignment.Left
                    }
                    "numPr" -> bullet = true
                    "outlineLvl" -> outlineLevel = parser.getAttributeValue(W, "val")?.toIntOrNull()
                    "r" -> {
                        inRun = true
                        runText = StringBuilder()
                        runBold = false
                        runItalic = false
                        runSize = null
                    }
                    "b" -> if (inRun && isOn(parser)) runBold = true
                    "i" -> if (inRun && isOn(parser)) runItalic = true
                    "sz" -> if (inRun) {
                        runSize = parser.getAttributeValue(W, "val")?.toIntOrNull()
                    }
                    "t" -> inText = true
                    "br" -> if (inRun) {
                        if (parser.getAttributeValue(W, "type") == "page") pageBreakAfter = true
                        else runText.append(' ')
                    }
                    "tab" -> if (inRun) runText.append(' ')
                }

                XmlPullParser.TEXT -> {
                    if (inText && inRun) runText.append(parser.text ?: "")
                }

                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inText = false
                    "r" -> {
                        if (inRun) {
                            val text = runText.toString()
                            if (text.isNotEmpty()) {
                                runs.add(DocxRun(text, runBold, runItalic, runSize))
                            }
                        }
                        inRun = false
                    }
                    "p" -> {
                        if (runs.isEmpty() && !pageBreakAfter) {
                            runs.add(DocxRun(" ", false, false, null))
                        }
                        paragraphs.add(
                            DocxParagraph(
                                runs = runs.toList(),
                                style = styleFor(styleId, outlineLevel),
                                alignment = alignment,
                                bullet = bullet,
                                pageBreakAfter = pageBreakAfter,
                            )
                        )
                        runs = mutableListOf()
                    }
                }
            }
            event = parser.next()
        }
        return DocxDocument(paragraphs)
    }

    private fun isOn(parser: XmlPullParser): Boolean {
        val value = parser.getAttributeValue(W, "val")
        return value == null || (value != "0" && value != "false" && value != "off")
    }

    private fun styleFor(styleId: String?, outlineLevel: Int?): DocxStyle {
        val id = styleId?.lowercase(Locale.ROOT)
        if (id != null) {
            if (id == "title" || id == "titulo" || id == "ttulo" || id == "título") {
                return DocxStyle.Title
            }
            val isHeading = id.contains("heading") || id.contains("titulo") || id.contains("ttulo") ||
                id.contains("título") || id.contains("berschrift")
            if (isHeading) {
                return when {
                    id.contains("3") -> DocxStyle.Heading3
                    id.contains("2") -> DocxStyle.Heading2
                    else -> DocxStyle.Heading1
                }
            }
        }
        return when (outlineLevel) {
            0 -> DocxStyle.Heading1
            1 -> DocxStyle.Heading2
            2 -> DocxStyle.Heading3
            else -> DocxStyle.Normal
        }
    }
}
