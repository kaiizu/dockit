package com.dockit.app.ui.tools

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.tr
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dockit.app.data.PdfItem
import com.dockit.app.ui.components.AppIconButton
import com.dockit.app.ui.components.CompactButton
import com.dockit.app.ui.components.ErrorBanner
import com.dockit.app.ui.components.InfoNote
import com.dockit.app.ui.components.MergePdfRow
import com.dockit.app.ui.components.OperationOverlay
import com.dockit.app.ui.components.PickerCard
import com.dockit.app.ui.components.PrimaryButton
import com.dockit.app.ui.components.SectionTitle
import com.dockit.app.ui.components.SuccessScreen
import com.dockit.app.ui.components.ToolBottomBar
import com.dockit.app.ui.theme.ToolViolet
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun MergeScreen(onBack: () -> Unit) {
    val viewModel: MergeViewModel = viewModel()
    val files by viewModel.files.collectAsStateWithLifecycle()
    val inspecting by viewModel.inspecting.collectAsStateWithLifecycle()
    val pickError by viewModel.pickError.collectAsStateWithLifecycle()
    val operation by viewModel.operation.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    // Lista visible sincronizada con el ViewModel. La librería reordena esta
    // lista y el ViewModel a la vez; el LazyColumn se encarga de las animaciones.
    val displayFiles = remember {
        mutableStateListOf<PdfItem>().apply { addAll(files) }
    }
    LaunchedEffect(files) {
        val changed = displayFiles.size != files.size ||
            displayFiles.indices.any { displayFiles[it].uri != files[it].uri }
        if (changed) {
            displayFiles.clear()
            displayFiles.addAll(files)
        }
    }

    val lazyListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromIndex = displayFiles.indexOfFirst { it.uri.toString() == from.key }
        val toIndex = displayFiles.indexOfFirst { it.uri.toString() == to.key }
        if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
            displayFiles.add(toIndex, displayFiles.removeAt(fromIndex))
            viewModel.move(fromIndex, toIndex)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) viewModel.addFiles(uris)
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
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    ToolBottomBar(
                        hint = if (displayFiles.size < 2) tr("Elige al menos 2 archivos PDF.") else null,
                    ) {
                        PrimaryButton(
                            text = if (displayFiles.size > 1) {
                                tr("Unir %d PDFs", displayFiles.size)
                            } else {
                                tr("Unir PDFs")
                            },
                            onClick = viewModel::merge,
                            enabled = displayFiles.size >= 2 && !inspecting && !operation.working,
                        )
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr("Volver"),
                            onClick = onBack,
                            container = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                            enabled = !operation.working,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "DocKit",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = tr("Unir PDF"),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = tr("Elige dos o más archivos PDF. Puedes cambiar el orden."),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        ErrorBanner(
                            message = operation.error ?: pickError ?: "",
                            onDismiss = {
                                viewModel.clearError()
                                viewModel.dismissPickError()
                            },
                        )
                    }

                    if (inspecting) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(17.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(9.dp))
                            Text(
                                text = tr("Leyendo archivos."),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (displayFiles.isEmpty()) {
                        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                            PickerCard(
                                title = tr("Elegir PDFs"),
                                subtitle = tr("Puedes elegir varios a la vez."),
                                icon = Icons.AutoMirrored.Rounded.CallMerge,
                                accent = ToolViolet,
                                onClick = { picker.launch(arrayOf("application/pdf")) },
                            )
                            Spacer(Modifier.height(12.dp))
                            InfoNote(
                                text = tr("Arrastra el asa de la izquierda o usa Subir y Bajar. Se unen en el orden de la lista."),
                                icon = Icons.Rounded.Info,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionTitle(tr("Tus archivos PDF"))
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = tr("%d elegidos", displayFiles.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(
                            state = lazyListState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(
                                items = displayFiles,
                                key = { _, item -> item.uri.toString() },
                            ) { index, item ->
                                val id = item.uri.toString()
                                ReorderableItem(
                                    state = reorderState,
                                    key = id,
                                ) { isDragging ->
                                    MergePdfRow(
                                        name = item.name,
                                        sizeBytes = item.sizeBytes,
                                        pages = item.pages,
                                        index = index,
                                        total = displayFiles.size,
                                        isDragging = isDragging,
                                        dragHandleModifier = Modifier.draggableHandle(
                                            onDragStarted = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDragStopped = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                        ),
                                        onMoveUp = {
                                            if (index > 0) {
                                                displayFiles.add(index - 1, displayFiles.removeAt(index))
                                                viewModel.move(index, index - 1)
                                            }
                                        },
                                        onMoveDown = {
                                            if (index < displayFiles.lastIndex) {
                                                displayFiles.add(index + 1, displayFiles.removeAt(index))
                                                viewModel.move(index, index + 1)
                                            }
                                        },
                                        onRemove = {
                                            displayFiles.remove(item)
                                            viewModel.remove(item)
                                        },
                                    )
                                }
                            }
                            item(key = "add-more") {
                                Spacer(Modifier.height(2.dp))
                                CompactButton(
                                    text = tr("Añadir más"),
                                    onClick = { picker.launch(arrayOf("application/pdf")) },
                                    icon = Icons.Rounded.Add,
                                )
                            }
                            item(key = "info-note") {
                                InfoNote(
                                    text = tr("Arrastra el asa de la izquierda o usa Subir y Bajar. Se unen en el orden de la lista."),
                                    icon = Icons.Rounded.Info,
                                )
                            }
                        }
                    }
                }
            }
            OperationOverlay(operation)
        }
    }
}
