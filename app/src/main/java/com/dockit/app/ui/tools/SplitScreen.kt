package com.dockit.app.ui.tools

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dockit.app.core.PageRanges
import com.dockit.app.ui.components.AppIconButton
import com.dockit.app.ui.components.InfoNote
import com.dockit.app.ui.components.InlineMessage
import com.dockit.app.ui.components.OperationOverlay
import com.dockit.app.ui.components.PdfFileRow
import com.dockit.app.ui.components.PickerCard
import com.dockit.app.ui.components.PrimaryButton
import com.dockit.app.ui.components.SectionTitle
import com.dockit.app.ui.components.SuccessScreen
import com.dockit.app.ui.components.TextLinkButton
import com.dockit.app.ui.components.ToolBottomBar
import com.dockit.app.ui.components.ToolScreen
import com.dockit.app.ui.theme.ToolTeal

@Composable
fun SplitScreen(onBack: () -> Unit) {
    val viewModel: SplitViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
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
                title = "Separar PDF",
                subtitle = "Elige un PDF y reparte sus páginas como quieras.",
                onBack = onBack,
                backEnabled = !operation.working,
                error = operation.error ?: state.pickError,
                onDismissError = {
                    viewModel.clearError()
                    viewModel.dismissError()
                },
                bottomBar = {
                    val pdf = state.pdf
                    val hint = when {
                        pdf == null -> "Elige un PDF para empezar."
                        !state.everyPage && state.partErrors.any { it != null } ->
                            "Revisa las páginas marcadas."
                        state.duplicateError != null -> "Hay páginas repetidas entre partes."
                        else -> null
                    }
                    val buttonText = when {
                        pdf == null -> "Separar PDF"
                        state.everyPage -> {
                            if (pdf.pages == 1) "Guardar PDF" else "Separar en ${pdf.pages} PDF"
                        }
                        state.partsCount == 1 -> "Guardar páginas"
                        else -> "Separar en ${state.partsCount} partes"
                    }
                    ToolBottomBar(hint = hint) {
                        PrimaryButton(
                            text = buttonText,
                            onClick = viewModel::split,
                            enabled = state.canSplit && !state.inspecting && !operation.working,
                        )
                    }
                },
            ) {
                val pdf = state.pdf
                if (pdf == null) {
                    PickerCard(
                        title = "Elegir un PDF",
                        subtitle = "Toca para buscar en tu teléfono.",
                        icon = Icons.Rounded.CallSplit,
                        accent = ToolTeal,
                        onClick = { picker.launch(arrayOf("application/pdf")) },
                    )
                } else {
                    PdfFileRow(
                        name = pdf.name,
                        sizeBytes = pdf.sizeBytes,
                        pages = pdf.pages,
                        onRemove = viewModel::remove,
                    )
                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Una página por archivo",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Crea un PDF por cada página.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.everyPage,
                            onCheckedChange = viewModel::setEveryPage,
                            enabled = !state.inspecting,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }

                    if (state.everyPage) {
                        Spacer(Modifier.height(12.dp))
                        val note = if (pdf.pages == 1) {
                            "Este PDF tiene 1 página. Se guardará un PDF."
                        } else {
                            "Se creará un ZIP con ${pdf.pages} PDF, uno por página. El PDF original no se modifica."
                        }
                        InfoNote(text = note, icon = Icons.Rounded.Info)
                    } else {
                        Spacer(Modifier.height(18.dp))
                        SectionTitle("¿En cuántas partes?")
                        Spacer(Modifier.height(10.dp))
                        PartsStepper(
                            count = state.partsCount,
                            max = minOf(pdf.pages, 10).coerceAtLeast(1),
                            onChange = viewModel::setPartsCount,
                        )

                        if (state.partsCount > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextLinkButton(
                                    text = "Repartir automáticamente",
                                    onClick = viewModel::repartirAutomaticamente,
                                )
                            }
                        } else {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Se guardará un PDF con las páginas que elijas.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.partInputs.forEachIndexed { index, input ->
                                PartCard(
                                    index = index,
                                    input = input,
                                    pageCount = state.partPageCounts.getOrElse(index) { 0 },
                                    error = state.partErrors.getOrNull(index),
                                    onChange = { viewModel.setPartInput(index, it) },
                                )
                            }
                        }

                        state.duplicateError?.let { error ->
                            Spacer(Modifier.height(12.dp))
                            InlineMessage(text = error, isError = true)
                        }

                        if (state.missingPages.isNotEmpty() && state.duplicateError == null) {
                            Spacer(Modifier.height(12.dp))
                            val missing = PageRanges.formatPreview(state.missingPages)
                            InlineMessage(
                                text = "Quedan fuera las páginas $missing. Se guardarán solo las que elegiste.",
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        InfoNote(
                            text = "El PDF original no se modifica. Si hay más de una parte, se guardan en un ZIP.",
                            icon = Icons.Rounded.Info,
                        )
                    }
                }

                if (state.inspecting) {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(17.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = "Leyendo el PDF…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            OperationOverlay(operation)
        }
    }
}

@Composable
private fun PartsStepper(
    count: Int,
    max: Int,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (count == 1) "1 parte" else "$count partes",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (count == 1) {
                    "Puedes elegir un rango de páginas."
                } else {
                    "Toca + o − para cambiar el número."
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppIconButton(
            icon = Icons.Rounded.Remove,
            contentDescription = "Quitar una parte",
            onClick = { onChange(count - 1) },
            enabled = count > 1,
            container = MaterialTheme.colorScheme.surfaceVariant,
            size = 40.dp,
            iconSize = 20.dp,
        )
        Box(modifier = Modifier.width(42.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        AppIconButton(
            icon = Icons.Rounded.Add,
            contentDescription = "Añadir una parte",
            onClick = { onChange(count + 1) },
            enabled = count < max,
            container = MaterialTheme.colorScheme.surfaceVariant,
            size = 40.dp,
            iconSize = 20.dp,
        )
    }
}

@Composable
private fun PartCard(
    index: Int,
    input: String,
    pageCount: Int,
    error: String?,
    onChange: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Parte ${index + 1}",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (pageCount > 0) {
                    if (pageCount == 1) "1 página" else "$pageCount páginas"
                } else {
                    "Sin páginas"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (pageCount > 0) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = input,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Páginas") },
            placeholder = { Text("Ej. 1-6") },
            singleLine = true,
            isError = error != null,
            supportingText = if (error != null) {
                {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            } else {
                null
            },
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                errorContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                errorBorderColor = MaterialTheme.colorScheme.error,
            ),
        )
    }
}
