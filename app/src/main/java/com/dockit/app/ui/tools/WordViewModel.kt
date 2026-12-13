package com.dockit.app.ui.tools

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.dockit.app.core.PdfInspector
import com.dockit.app.core.WordToPdfConverter
import com.dockit.app.core.baseName
import com.dockit.app.data.ToolKind
import com.dockit.app.data.WordItem
import com.dockit.app.ui.text.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WordViewModel(application: Application) : BaseToolViewModel(application) {

    override val tool = ToolKind.Word

    private val _doc = MutableStateFlow<WordItem?>(null)
    val doc = _doc.asStateFlow()

    private val _inspecting = MutableStateFlow(false)
    val inspecting = _inspecting.asStateFlow()

    private val _pickError = MutableStateFlow<String?>(null)
    val pickError = _pickError.asStateFlow()

    init {
        container.pending.takeWord()?.let(::chooseFile)
    }

    fun chooseFile(uri: Uri) {
        viewModelScope.launch {
            _pickError.value = null
            _inspecting.value = true
            try {
                val item = withContext(Dispatchers.IO) {
                    PdfInspector.inspectWord(getApplication(), uri, container.temp)
                }
                if (item.valid) {
                    _doc.value = item
                } else {
                    _doc.value = null
                    _pickError.value = item.error?.let {
                        AppStrings.translate(getApplication(), it)
                    } ?: tr("No pudimos leer ese Word.")
                }
            } finally {
                _inspecting.value = false
            }
        }
    }

    fun remove() {
        _doc.value = null
    }

    fun convert() {
        val item = _doc.value ?: return
        val name = baseName(item.name) + ".pdf"
        startOperation(tr("Convirtiendo tu Word.")) { progress ->
            WordToPdfConverter(container.temp, container.files).convert(
                uri = item.uri,
                outputName = name,
            ) { p -> progress(p, tr("Convirtiendo tu Word.")) }
        }
    }

    fun dismissError() {
        _pickError.value = null
    }
}
