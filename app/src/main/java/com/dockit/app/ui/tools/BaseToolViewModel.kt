package com.dockit.app.ui.tools

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dockit.app.AppContainer
import com.dockit.app.DocKitApp
import com.dockit.app.core.friendlyError
import com.dockit.app.data.OperationState
import com.dockit.app.data.ToolKind
import com.dockit.app.data.ToolResult
import com.dockit.app.ui.text.AppStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

abstract class BaseToolViewModel(application: Application) : AndroidViewModel(application) {

    protected val container: AppContainer
        get() = (getApplication<Application>() as DocKitApp).container

    protected abstract val tool: ToolKind

    protected fun tr(spanish: String, vararg args: Any): String =
        AppStrings.format(getApplication(), spanish, *args)

    private val _operation = MutableStateFlow(OperationState())
    val operation = _operation.asStateFlow()
    private var operationJob: Job? = null

    protected fun startOperation(
        status: String,
        block: suspend (progress: (Float, String) -> Unit) -> ToolResult,
    ) {
        if (_operation.value.working) return
        operationJob?.cancel()
        _operation.value = OperationState(working = true, status = status)
        operationJob = viewModelScope.launch {
            val currentJob = coroutineContext.job
            try {
                val result = withContext(Dispatchers.IO) {
                    block { progress, text ->
                        if (operationJob === currentJob) {
                            _operation.update {
                                it.copy(
                                    progress = progress.coerceIn(0f, 1f),
                                    status = text,
                                )
                            }
                        }
                    }
                }
                if (operationJob === currentJob) {
                    container.recents.add(tool, result.file)
                    _operation.value = OperationState(result = result)
                }
            } catch (cancelled: CancellationException) {
                if (operationJob === currentJob) {
                    _operation.value = OperationState()
                }
                throw cancelled
            } catch (t: Throwable) {
                if (operationJob === currentJob) {
                    val message = friendlyError(t)
                    _operation.value = OperationState(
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

    fun clearError() {
        _operation.update { it.copy(error = null) }
    }

    fun resetOperation() {
        operationJob?.cancel()
        operationJob = null
        _operation.value = OperationState()
    }
}
