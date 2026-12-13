package com.dockit.app.ui.scan

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.viewModelScope
import com.dockit.app.core.scan.DocumentDetector
import com.dockit.app.core.scan.NormPoint
import com.dockit.app.core.scan.PendingScan
import com.dockit.app.core.scan.Quad
import com.dockit.app.core.scan.ScanExporter
import com.dockit.app.core.scan.ScanFilter
import com.dockit.app.core.scan.ScanPage
import com.dockit.app.core.scan.ScanProcessor
import com.dockit.app.core.timestampName
import com.dockit.app.data.LocalizedText
import com.dockit.app.data.ToolKind
import com.dockit.app.data.ToolResult
import com.dockit.app.ui.text.AppStrings
import com.dockit.app.ui.tools.BaseToolViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicLong

enum class ScanStep { Camera, Adjust, Review }

data class ScanUiState(
    val step: ScanStep = ScanStep.Camera,
    val pages: List<ScanPage> = emptyList(),
    val quad: Quad? = null,
    val previewAspect: Float = 0.75f,
    val filter: ScanFilter = ScanFilter.Auto,
    val filteredPreviews: Map<Long, File> = emptyMap(),
    val filtering: Boolean = false,
    val flashOn: Boolean = false,
    val capturing: Boolean = false,
    val processing: Boolean = false,
    val pending: PendingScan? = null,
    val error: String? = null,
    val warning: String? = null,
)

class ScanViewModel(application: Application) : BaseToolViewModel(application) {

    override val tool = ToolKind.Scan

    private val processor = ScanProcessor()
    private val detector = DocumentDetector(application)
    private val exporter = ScanExporter(container.temp, container.files, processor)
    private val pageIds = AtomicLong(0L)
    private var previewJob: Job? = null
    private var previewGeneration = 0L

    private val _state = MutableStateFlow(ScanUiState())
    val state = _state.asStateFlow()

    fun detect(bitmap: Bitmap): Quad? = runCatching { detector.detect(bitmap) }.getOrNull()

    fun onQuadDetected(quad: Quad?) {
        _state.update { current ->
            val previous = current.quad
            val smoothed = if (
                quad != null &&
                previous != null &&
                previous.maxCornerDistance(quad) < 0.18f
            ) {
                blend(previous, quad, 0.45f)
            } else {
                quad
            }
            current.copy(quad = smoothed, warning = null)
        }
    }

    fun setPreviewAspect(aspect: Float) {
        if (!aspect.isFinite() || aspect <= 0f) return
        _state.update { current ->
            if (kotlin.math.abs(current.previewAspect - aspect) < 0.001f) {
                current
            } else {
                current.copy(previewAspect = aspect)
            }
        }
    }

    fun setFilter(filter: ScanFilter) {
        if (_state.value.filter == filter) return
        previewJob?.cancel()
        previewGeneration += 1
        clearFilteredPreviewFiles()
        _state.update {
            it.copy(
                filter = filter,
                filteredPreviews = emptyMap(),
                filtering = false,
            )
        }
        if (filter != ScanFilter.Auto) regenerateFilterPreviews()
    }

    private fun regenerateFilterPreviews() {
        val filter = _state.value.filter
        if (filter == ScanFilter.Auto) return
        val pages = _state.value.pages
        if (pages.isEmpty()) return
        previewJob?.cancel()
        previewGeneration += 1
        val generation = previewGeneration
        clearFilteredPreviewFiles()
        _state.update {
            it.copy(filteredPreviews = emptyMap(), filtering = true)
        }
        previewJob = viewModelScope.launch {
            val generated = mutableMapOf<Long, File>()
            try {
                for (page in pages) {
                    if (!isActive || previewGeneration != generation) break
                    val file = withContext(Dispatchers.IO) {
                        val source = processor.loadScaledBitmap(page.rawFile, 900)
                        var enhanced: Bitmap? = null
                        try {
                            enhanced = processor.enhance(source, filter)
                            val target = container.temp.newFile(".jpg")
                            try {
                                processor.saveJpeg(enhanced, target, 86)
                            } catch (t: Throwable) {
                                target.delete()
                                throw t
                            }
                            target
                        } finally {
                            source.recycle()
                            enhanced?.recycle()
                        }
                    }
                    if (previewGeneration != generation) {
                        file.delete()
                        break
                    }
                    generated[page.id] = file
                    _state.update {
                        it.copy(filteredPreviews = it.filteredPreviews + (page.id to file))
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // La vista previa es opcional; el filtro se aplica igual al guardar.
            } finally {
                if (previewGeneration == generation) {
                    _state.update { it.copy(filtering = false) }
                } else {
                    generated.values.forEach { it.delete() }
                }
            }
        }
    }

    private fun clearFilteredPreviewFiles() {
        _state.value.filteredPreviews.values.forEach { it.delete() }
    }

    fun setFlash(on: Boolean) {
        _state.update { it.copy(flashOn = on) }
    }

    fun onCaptureStarted() {
        _state.update { it.copy(capturing = true, error = null) }
    }

    fun onCaptureError(message: String) {
        _state.update {
            it.copy(
                capturing = false,
                error = AppStrings.translate(getApplication(), message),
            )
        }
    }

    fun onCaptured(bitmap: Bitmap, quad: Quad?) {
        if (_state.value.step != ScanStep.Camera) {
            bitmap.recycle()
            return
        }
        if (_state.value.pages.size >= MAX_PAGES) {
            bitmap.recycle()
            onCaptureError(tr("Puedes escanear hasta %d páginas por documento.", MAX_PAGES))
            return
        }
        val width = bitmap.width
        val height = bitmap.height
        _state.update { it.copy(capturing = true, error = null) }
        viewModelScope.launch {
            var file: File? = null
            try {
                file = withContext(Dispatchers.IO) {
                    val target = container.temp.newFile(".jpg")
                    try {
                        processor.saveJpeg(bitmap, target, 95)
                    } catch (t: Throwable) {
                        target.delete()
                        throw t
                    }
                    target
                }
                if (_state.value.step != ScanStep.Camera) {
                    file.delete()
                    return@launch
                }
                val detected = quad?.takeIf { it.isValidCrop() }
                _state.update {
                    it.copy(
                        step = ScanStep.Adjust,
                        pending = PendingScan(
                            file = file,
                            width = width,
                            height = height,
                            quad = detected ?: Quad.centerFallback(),
                            detected = detected,
                        ),
                        capturing = false,
                        processing = false,
                    )
                }
            } catch (t: Throwable) {
                file?.delete()
                _state.update {
                    val message = com.dockit.app.core.friendlyError(t)
                    it.copy(
                        capturing = false,
                        error = AppStrings.format(
                            getApplication(),
                            message.spanish,
                            *message.args.toTypedArray(),
                        ),
                    )
                }
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun updateCorner(index: Int, point: NormPoint) {
        _state.update { current ->
            val pending = current.pending ?: return@update current
            val safe = NormPoint(
                point.x.coerceIn(0.002f, 0.998f),
                point.y.coerceIn(0.002f, 0.998f),
            )
            val quad = pending.quad
            val next = when (index) {
                0 -> quad.copy(tl = safe)
                1 -> quad.copy(tr = safe)
                2 -> quad.copy(br = safe)
                3 -> quad.copy(bl = safe)
                else -> quad
            }
            current.copy(pending = pending.copy(quad = next))
        }
    }

    fun resetAdjust() {
        _state.update { current ->
            val pending = current.pending ?: return@update current
            current.copy(
                pending = pending.copy(
                    quad = pending.detected ?: Quad.centerFallback(),
                ),
            )
        }
    }

    fun retake() {
        _state.value.pending?.file?.delete()
        _state.update {
            it.copy(
                step = ScanStep.Camera,
                pending = null,
                quad = null,
                capturing = false,
                processing = false,
                error = null,
                warning = null,
            )
        }
    }

    fun confirmAdjust() {
        val pending = _state.value.pending ?: return
        if (_state.value.processing) return
        if (!pending.quad.isValidCrop()) {
            _state.update {
                it.copy(error = tr("Mueve las esquinas hasta que el documento quede bien marcado."))
            }
            return
        }
        if (_state.value.pages.size >= MAX_PAGES) {
            _state.update {
                it.copy(error = tr("Puedes escanear hasta %d páginas por documento.", MAX_PAGES))
            }
            return
        }
        _state.update { it.copy(processing = true, error = null) }
        viewModelScope.launch {
            try {
                val page = withContext(Dispatchers.IO) {
                    val source = processor.loadBitmap(pending.file)
                    var cropped: Bitmap? = null
                    var preview: Bitmap? = null
                    try {
                        cropped = processor.cropPerspective(source, pending.quad)
                        preview = processor.enhance(cropped, ScanFilter.Auto)
                        val id = pageIds.incrementAndGet()
                        val raw = container.temp.newFile(".jpg")
                        val previewFile = container.temp.newFile(".jpg")
                        try {
                            processor.saveJpeg(cropped, raw, 94)
                            processor.saveJpeg(preview, previewFile, 90)
                            ScanPage(
                                id = id,
                                rawFile = raw,
                                previewFile = previewFile,
                                width = cropped.width,
                                height = cropped.height,
                            )
                        } catch (t: Throwable) {
                            raw.delete()
                            previewFile.delete()
                            throw t
                        }
                    } finally {
                        source.recycle()
                        cropped?.recycle()
                        preview?.recycle()
                    }
                }
                pending.file.delete()
                _state.update { current ->
                    current.copy(
                        step = ScanStep.Review,
                        pages = current.pages + page,
                        pending = null,
                        quad = null,
                        processing = false,
                        warning = null,
                    )
                }
                if (_state.value.filter != ScanFilter.Auto) {
                    regenerateFilterPreviews()
                }
            } catch (t: Throwable) {
                _state.update {
                    val message = com.dockit.app.core.friendlyError(t)
                    it.copy(
                        processing = false,
                        error = AppStrings.format(
                            getApplication(),
                            message.spanish,
                            *message.args.toTypedArray(),
                        ),
                    )
                }
            }
        }
    }

    fun addPage() {
        _state.update {
            it.copy(
                step = ScanStep.Camera,
                quad = null,
                error = null,
                warning = null,
            )
        }
    }

    fun toReview() {
        if (_state.value.pages.isNotEmpty()) {
            _state.update { it.copy(step = ScanStep.Review, quad = null, error = null) }
        }
    }

    fun removePage(page: ScanPage) {
        previewJob?.cancel()
        previewGeneration += 1
        page.rawFile.delete()
        page.previewFile.delete()
        _state.value.filteredPreviews[page.id]?.delete()
        _state.update { current ->
            val pages = current.pages.filterNot { it.id == page.id }
            current.copy(
                pages = pages,
                filteredPreviews = current.filteredPreviews - page.id,
                step = if (pages.isEmpty()) ScanStep.Camera else current.step,
                filtering = false,
            )
        }
        if (_state.value.filter != ScanFilter.Auto && _state.value.pages.isNotEmpty()) {
            regenerateFilterPreviews()
        }
    }

    fun savePdf() {
        val pages = _state.value.pages
        if (pages.isEmpty()) return
        previewJob?.cancel()
        previewGeneration += 1
        _state.update { it.copy(filtering = false) }
        val filter = _state.value.filter
        startOperation(tr("Creando el PDF.")) { progress ->
            val file = exporter.savePdf(
                pages = pages,
                filter = filter,
                outputName = timestampName(if (AppStrings.isEnglish(getApplication())) "DocKit_scan" else "DocKit_escaneo", "pdf"),
            ) { p -> progress(p, tr("Creando el PDF.")) }
            ToolResult(
                file,
                LocalizedText(
                    if (pages.size == 1) "1 página · PDF" else "%d páginas · PDF",
                    listOf(pages.size),
                ),
            )
        }
    }

    fun savePhotos() {
        val pages = _state.value.pages
        if (pages.isEmpty()) return
        previewJob?.cancel()
        previewGeneration += 1
        _state.update { it.copy(filtering = false) }
        val filter = _state.value.filter
        startOperation(tr("Guardando las fotos.")) { progress ->
            val file = exporter.savePhotos(
                pages = pages,
                filter = filter,
                outputBaseName = timestampName(if (AppStrings.isEnglish(getApplication())) "DocKit_scan" else "DocKit_escaneo", "jpg"),
            ) { p -> progress(p, tr("Guardando las fotos.")) }
            ToolResult(
                file,
                LocalizedText(
                    if (pages.size == 1) "1 foto" else "%d fotos",
                    listOf(pages.size),
                ),
            )
        }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    fun resetScan() {
        previewJob?.cancel()
        previewGeneration += 1
        clearFilteredPreviewFiles()
        _state.value.pending?.file?.delete()
        _state.value.pages.forEach { page ->
            page.rawFile.delete()
            page.previewFile.delete()
        }
        _state.value = ScanUiState()
    }

    fun discard() {
        resetScan()
        resetOperation()
    }

    override fun onCleared() {
        previewJob?.cancel()
        previewGeneration += 1
        clearFilteredPreviewFiles()
        _state.value.pending?.file?.delete()
        _state.value.pages.forEach { page ->
            page.rawFile.delete()
            page.previewFile.delete()
        }
        detector.close()
        super.onCleared()
    }

    private fun blend(a: Quad, b: Quad, amount: Float): Quad {
        fun mix(x: Float, y: Float) = x + (y - x) * amount
        return Quad(
            tl = com.dockit.app.core.scan.NormPoint(mix(a.tl.x, b.tl.x), mix(a.tl.y, b.tl.y)),
            tr = com.dockit.app.core.scan.NormPoint(mix(a.tr.x, b.tr.x), mix(a.tr.y, b.tr.y)),
            br = com.dockit.app.core.scan.NormPoint(mix(a.br.x, b.br.x), mix(a.br.y, b.br.y)),
            bl = com.dockit.app.core.scan.NormPoint(mix(a.bl.x, b.bl.x), mix(a.bl.y, b.bl.y)),
        )
    }

    private companion object {
        const val MAX_PAGES = 30
    }
}