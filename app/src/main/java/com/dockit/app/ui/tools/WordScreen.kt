package com.dockit.app.ui.tools

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.tr
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dockit.app.core.formatBytes
import com.dockit.app.ui.components.InfoNote
import com.dockit.app.ui.components.OperationOverlay
import com.dockit.app.ui.components.PickerCard
import com.dockit.app.ui.components.PrimaryButton
import com.dockit.app.ui.components.SimpleFileRow
import com.dockit.app.ui.components.SuccessScreen
import com.dockit.app.ui.components.ToolBottomBar
import com.dockit.app.ui.components.ToolScreen
import com.dockit.app.ui.theme.ToolBlue

private const val DOCX_MIME = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

@Composable
fun WordScreen(onBack: () -> Unit) {
    val viewModel: WordViewModel = viewModel()
    val doc by viewModel.doc.collectAsStateWithLifecycle()
    val inspecting by viewModel.inspecting.collectAsStateWithLifecycle()
    val pickError by viewModel.pickError.collectAsStateWithLifecycle()
    val operation by viewModel.operation.collectAsStateWithLifecycle()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.chooseFile(uri)
    }

    BackHandler(enabled = operation.working) { }

    val result = operation.result
    if (result != null) {
        SuccessScreen(result = result) {
            viewModel.resetOperation()
            onBack()
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            ToolScreen(
                title = tr("Word a PDF"),
                subtitle = tr("Convierte tu documento de Word a PDF sin internet."),
                onBack = onBack,
                backEnabled = !operation.working,
                error = operation.error ?: pickError,
                onDismissError = {
                    viewModel.clearError()
                    viewModel.dismissError()
                },
                bottomBar = {
                    ToolBottomBar(
                        hint = if (doc == null) tr("Elige un documento de Word.") else null,
                    ) {
                        PrimaryButton(
                            text = tr("Convertir a PDF"),
                            onClick = viewModel::convert,
                            enabled = doc != null && !inspecting && !operation.working,
                        )
                    }
                },
            ) {
                if (doc == null) {
                    PickerCard(
                        title = tr("Elegir un documento de Word"),
                        subtitle = tr("Solo documentos .docx. Los .doc antiguos no funcionan."),
                        icon = Icons.Rounded.Description,
                        accent = ToolBlue,
                        onClick = { picker.launch(arrayOf(DOCX_MIME, "application/zip", "application/octet-stream")) },
                    )
                } else {
                    SimpleFileRow(
                        name = doc!!.name,
                        meta = formatBytes(doc!!.sizeBytes),
                        icon = Icons.Rounded.Description,
                        accent = ToolBlue,
                        onRemove = viewModel::remove,
                    )
                }

                if (inspecting) {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(17.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = tr("Revisando el documento."),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                InfoNote(
                    text = tr("Las tablas y las imágenes pueden verse mal o no aparecer en el PDF."),
                    icon = Icons.Rounded.Info,
                )
            }
            OperationOverlay(operation)
        }
    }
}
