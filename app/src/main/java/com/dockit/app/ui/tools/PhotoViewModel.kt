package com.dockit.app.ui.tools

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.dockit.app.core.PhotoPdfBuilder
import com.dockit.app.core.displayName
import com.dockit.app.core.timestampName
import com.dockit.app.data.PhotoItem
import com.dockit.app.data.ToolKind
import com.dockit.app.ui.text.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PhotoViewModel(application: Application) : BaseToolViewModel(application) {

    override val tool = ToolKind.Photo

    private val _photos = MutableStateFlow<List<PhotoItem>>(emptyList())
    val photos = _photos.asStateFlow()

    fun addPhotos(uris: List<Uri>, fromCamera: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val existing = _photos.value.map { it.uri }.toSet()
            val names = withContext(Dispatchers.IO) {
                uris.mapIndexed { index, uri ->
                    val name = if (fromCamera) {
                        tr("Foto %d", _photos.value.size + index + 1)
                    } else {
                        getApplication<Application>().displayName(uri)
                            ?: tr("Foto %d", _photos.value.size + index + 1) + ".jpg"
                    }
                    PhotoItem(uri, name)
                }
            }
            _photos.update { current ->
                current + names.filter { item -> item.uri !in existing && current.none { it.uri == item.uri } }
            }
        }
    }

    fun addCameraPhoto(uri: Uri) {
        _photos.update { it + PhotoItem(uri, tr("Foto %d", it.size + 1)) }
    }

    fun remove(item: PhotoItem) {
        _photos.update { list -> list.filterNot { it.uri == item.uri } }
    }

    fun move(from: Int, to: Int) {
        _photos.update { list ->
            if (from !in list.indices || to !in list.indices) return@update list
            list.toMutableList().apply { add(to, removeAt(from)) }
        }
    }

    fun create() {
        val items = _photos.value
        if (items.isEmpty()) return
        val prefix = if (AppStrings.isEnglish(getApplication())) "DocKit_photos" else "DocKit_fotos"
        val name = timestampName(prefix, "pdf")
        startOperation(tr("Creando tu PDF.")) { progress ->
            PhotoPdfBuilder(getApplication(), container.temp, container.files).create(
                uris = items.map { it.uri },
                outputName = name,
            ) { p -> progress(p, tr("Añadiendo fotos.")) }
        }
    }
}
