package com.dockit.app.ui.tools

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.dockit.app.core.PdfInspector
import com.dockit.app.core.PdfMerger
import com.dockit.app.core.baseName
import com.dockit.app.data.LocalizedText
import com.dockit.app.data.PdfItem
import com.dockit.app.data.ToolKind
import com.dockit.app.data.ToolResult
import com.dockit.app.ui.text.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MergeViewModel(application: Application) : BaseToolViewModel(application) {

    override val tool = ToolKind.Merge

    private val _files = MutableStateFlow<List<PdfItem>>(emptyList())
    val files = _files.asStateFlow()

    private val _inspecting = MutableStateFlow(false)
    val inspecting = _inspecting.asStateFlow()

    private val _pickError = MutableStateFlow<String?>(null)
    val pickError = _pickError.asStateFlow()

    init {
        val pending = container.pending.takeMerge()
        if (pending.isNotEmpty()) addFiles(pending)
    }

    fun addFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _pickError.value = null
            _inspecting.value = true
            try {
                val existing = _files.value.map { it.uri }.toSet()
                val inspected = withContext(Dispatchers.IO) {
                    uris.filterNot { it in existing }.map {
                        PdfInspector.inspect(getApplication(), it, container.temp)
                    }
                }
                val firstError = inspected.firstOrNull { it.error != null }?.error
                _files.update { current ->
                    current + inspected.filter { it.error == null && current.none { c -> c.uri == it.uri } }
                }
                if (firstError != null) {
                    _pickError.value = AppStrings.translate(getApplication(), firstError)
                }
            } finally {
                _inspecting.value = false
            }
        }
    }

    fun remove(item: PdfItem) {
        _files.update { list -> list.filterNot { it.uri == item.uri } }
    }

    fun move(from: Int, to: Int) {
        _files.update { list ->
            if (from !in list.indices || to !in list.indices) return@update list
            list.toMutableList().apply { add(to, removeAt(from)) }
        }
    }

    fun merge() {
        val items = _files.value
        if (items.size < 2) return
        val totalPages = items.sumOf { it.pages }
        val suffix = if (AppStrings.isEnglish(getApplication())) "_merged.pdf" else "_unido.pdf"
        val name = baseName(items.first().name) + suffix
        startOperation(tr("Uniendo PDFs.")) { progress ->
            val file = PdfMerger(container.temp, container.files).merge(
                uris = items.map { it.uri },
                outputName = name,
            ) { p -> progress(p, tr("Uniendo PDFs.")) }
            ToolResult(
                file,
                LocalizedText(
                    "%d archivos · %d páginas",
                    listOf(items.size, totalPages),
                ),
            )
        }
    }

    fun dismissPickError() {
        _pickError.value = null
    }
}
