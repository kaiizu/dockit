package com.dockit.app.ui.tools

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.dockit.app.core.PdfCompressor
import com.dockit.app.core.PdfInspector
import com.dockit.app.core.baseName
import com.dockit.app.data.CompressMode
import com.dockit.app.data.PdfItem
import com.dockit.app.data.ToolKind
import com.dockit.app.ui.text.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CompressUiState(
    val pdf: PdfItem? = null,
    val mode: CompressMode = CompressMode.Balanced,
    val inspecting: Boolean = false,
    val pickError: String? = null,
)

class CompressViewModel(application: Application) : BaseToolViewModel(application) {

    override val tool = ToolKind.Compress

    private val _state = MutableStateFlow(CompressUiState())
    val state = _state.asStateFlow()

    init {
        container.pending.takeCompress()?.let(::chooseFile)
    }

    fun chooseFile(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(inspecting = true, pickError = null) }
            try {
                val item = withContext(Dispatchers.IO) {
                    PdfInspector.inspect(getApplication(), uri, container.temp)
                }
                if (item.error != null) {
                    _state.update {
                        it.copy(
                            pdf = null,
                            pickError = AppStrings.translate(getApplication(), item.error),
                        )
                    }
                } else {
                    _state.update { it.copy(pdf = item) }
                }
            } finally {
                _state.update { it.copy(inspecting = false) }
            }
        }
    }

    fun setMode(mode: CompressMode) {
        _state.update { it.copy(mode = mode) }
    }

    fun remove() {
        _state.value = CompressUiState()
    }

    fun compress() {
        val current = _state.value
        val pdf = current.pdf ?: return
        val suffix = if (AppStrings.isEnglish(getApplication())) "_compressed.pdf" else "_comprimido.pdf"
        val name = baseName(pdf.name) + suffix
        startOperation(tr("Comprimiendo PDF.")) { progress ->
            PdfCompressor(container.temp, container.files).compress(
                uri = pdf.uri,
                mode = current.mode,
                outputName = name,
            ) { p ->
                val label = if (current.mode == CompressMode.Maximum) {
                    tr("Optimizando páginas.")
                } else {
                    tr("Reduciendo imágenes.")
                }
                progress(p, label)
            }
        }
    }

    fun dismissError() {
        _state.update { it.copy(pickError = null) }
    }
}
