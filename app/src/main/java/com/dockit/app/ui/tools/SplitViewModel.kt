package com.dockit.app.ui.tools

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.dockit.app.core.PageRanges
import com.dockit.app.core.PdfInspector
import com.dockit.app.core.PdfSplitter
import com.dockit.app.core.ToolException
import com.dockit.app.core.baseName
import com.dockit.app.data.LocalizedText
import com.dockit.app.data.PdfItem
import com.dockit.app.data.SplitPart
import com.dockit.app.data.ToolKind
import com.dockit.app.data.ToolResult
import com.dockit.app.ui.text.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SplitUiState(
    val pdf: PdfItem? = null,
    val everyPage: Boolean = false,
    val partsCount: Int = 1,
    val partInputs: List<String> = emptyList(),
    val partErrors: List<String?> = emptyList(),
    val partPageCounts: List<Int> = emptyList(),
    val duplicateError: String? = null,
    val missingPages: List<Int> = emptyList(),
    val inspecting: Boolean = false,
    val pickError: String? = null,
) {
    val canSplit: Boolean
        get() {
            if (pdf == null) return false
            if (everyPage) return true
            if (partInputs.isEmpty()) return false
            if (partErrors.any { it != null }) return false
            if (duplicateError != null) return false
            return true
        }
}

class SplitViewModel(application: Application) : BaseToolViewModel(application) {

    override val tool = ToolKind.Split

    private val _state = MutableStateFlow(SplitUiState())
    val state = _state.asStateFlow()

    init {
        container.pending.takeSplit()?.let(::chooseFile)
    }

    fun chooseFile(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(inspecting = true, pickError = null) }
            try {
                val item = withContext(Dispatchers.IO) {
                    PdfInspector.inspect(getApplication(), uri, container.temp)
                }
                if (item.error != null) {
                    _state.value = SplitUiState(
                        inspecting = false,
                        pickError = AppStrings.translate(getApplication(), item.error),
                    )
                } else {
                    _state.value = validate(initialState(item))
                }
            } finally {
                _state.update { it.copy(inspecting = false) }
            }
        }
    }

    fun remove() {
        _state.value = SplitUiState()
    }

    fun setEveryPage(value: Boolean) {
        _state.update { current ->
            validate(current.copy(everyPage = value))
        }
    }

    fun setPartsCount(count: Int) {
        val current = _state.value
        val pdf = current.pdf ?: return
        val max = minOf(pdf.pages, MAX_PARTS).coerceAtLeast(1)
        val clamped = count.coerceIn(1, max)
        if (clamped == current.partsCount && current.partInputs.size == clamped) return
        val inputs = PageRanges.distribute(pdf.pages, clamped)
        _state.value = validate(
            current.copy(
                partsCount = clamped,
                partInputs = inputs,
                everyPage = false,
            )
        )
    }

    fun setPartInput(index: Int, value: String) {
        _state.update { current ->
            if (index !in current.partInputs.indices) return@update current
            val inputs = current.partInputs.toMutableList().apply { set(index, value) }
            validate(current.copy(partInputs = inputs))
        }
    }

    fun repartirAutomaticamente() {
        val current = _state.value
        val pdf = current.pdf ?: return
        val inputs = PageRanges.distribute(pdf.pages, current.partsCount)
        _state.value = validate(current.copy(partInputs = inputs))
    }

    fun split() {
        val current = _state.value
        val pdf = current.pdf ?: return
        if (!current.canSplit) return

        val groups: List<SplitPart>
        val zipLabel: String
        val detail: LocalizedText

        val english = AppStrings.isEnglish(getApplication())
        if (current.everyPage) {
            val width = pdf.pages.toString().length.coerceAtLeast(2)
            groups = (1..pdf.pages).map { page ->
                SplitPart(
                    label = (if (english) "page_" else "pagina_") +
                        page.toString().padStart(width, '0'),
                    pages = listOf(page),
                )
            }
            zipLabel = if (english) "pages" else "paginas"
            detail = LocalizedText(
                if (pdf.pages == 1) "1 página · PDF individuales" else "%d páginas · PDF individuales",
                listOf(pdf.pages),
            )
        } else {
            val parsed = mutableListOf<SplitPart>()
            current.partInputs.forEachIndexed { index, raw ->
                try {
                    parsed.add(
                        SplitPart(
                            label = (if (english) "part_" else "parte_") + (index + 1),
                            pages = PageRanges.parse(raw, pdf.pages),
                        )
                    )
                } catch (t: ToolException) {
                    _state.update { it.copy(partErrors = current.partErrors) }
                    return
                }
            }
            if (parsed.isEmpty()) return
            groups = parsed
            zipLabel = if (english) "parts" else "partes"
            detail = if (parsed.size == 1) {
                val pages = parsed.first().pages
                LocalizedText(
                    "Páginas %s · %d páginas",
                    listOf(PageRanges.formatPreview(pages), pages.size),
                )
            } else {
                val totalPages = parsed.sumOf { it.pages.size }
                LocalizedText(
                    "%d partes · %d páginas",
                    listOf(parsed.size, totalPages),
                )
            }
        }

        startOperation(tr("Separando el PDF.")) { progress ->
            val outcome = PdfSplitter(container.temp, container.files).split(
                uri = pdf.uri,
                baseName = baseName(pdf.name),
                parts = groups,
                zipLabel = zipLabel,
            ) { p ->
                val label = if (current.everyPage) {
                    tr("Creando un PDF por página.")
                } else {
                    tr("Creando las partes.")
                }
                progress(p, label)
            }
            ToolResult(outcome.file, detail)
        }
    }

    fun dismissError() {
        _state.update { it.copy(pickError = null) }
    }

    private fun initialState(pdf: PdfItem): SplitUiState {
        val count = when {
            pdf.pages <= 1 -> 1
            else -> minOf(2, pdf.pages, MAX_PARTS)
        }
        return SplitUiState(
            pdf = pdf,
            partsCount = count,
            partInputs = PageRanges.distribute(pdf.pages, count),
        )
    }

    private fun validate(state: SplitUiState): SplitUiState {
        val pdf = state.pdf
            ?: return state.copy(
                partErrors = List(state.partInputs.size) { null },
                partPageCounts = List(state.partInputs.size) { 0 },
                duplicateError = null,
                missingPages = emptyList(),
            )
        if (state.everyPage) {
            return state.copy(
                partErrors = List(state.partInputs.size) { null },
                partPageCounts = List(state.partInputs.size) { 0 },
                duplicateError = null,
                missingPages = emptyList(),
            )
        }

        val errors = MutableList<String?>(state.partInputs.size) { null }
        val counts = MutableList(state.partInputs.size) { 0 }
        val pageCounts = IntArray(pdf.pages + 1)

        state.partInputs.forEachIndexed { index, raw ->
            if (raw.isBlank()) {
                errors[index] = tr("Escribe al menos una página.")
                return@forEachIndexed
            }
            try {
                val pages = PageRanges.parse(raw, pdf.pages)
                counts[index] = pages.size
                pages.forEach { pageCounts[it]++ }
            } catch (t: ToolException) {
                errors[index] = AppStrings.format(
                    getApplication(),
                    t.spanish,
                    *t.args.toTypedArray(),
                )
            }
        }

        if (errors.any { it != null }) {
            return state.copy(
                partErrors = errors,
                partPageCounts = counts,
                duplicateError = null,
                missingPages = emptyList(),
            )
        }

        val duplicates = (1..pdf.pages).filter { pageCounts[it] > 1 }
        val missing = (1..pdf.pages).filter { pageCounts[it] == 0 }
        val duplicateError = when {
            duplicates.isEmpty() -> null
            duplicates.size == 1 -> {
                tr(
                    "La página %d aparece en más de una parte. Cada página puede estar en una sola parte.",
                    duplicates.first(),
                )
            }
            else -> {
                tr(
                    "Las páginas %s aparecen en más de una parte. Cada página puede estar en una sola parte.",
                    PageRanges.formatPreview(duplicates),
                )
            }
        }

        return state.copy(
            partErrors = errors,
            partPageCounts = counts,
            duplicateError = duplicateError,
            missingPages = if (duplicateError == null) missing else emptyList(),
        )
    }

    private companion object {
        const val MAX_PARTS = 10
    }
}
