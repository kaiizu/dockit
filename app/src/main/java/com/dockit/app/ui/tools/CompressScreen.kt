package com.dockit.app.ui.tools

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ZoomInMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.tr
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dockit.app.data.CompressMode
import com.dockit.app.ui.components.InfoNote
import com.dockit.app.ui.components.OperationOverlay
import com.dockit.app.ui.components.PdfFileRow
import com.dockit.app.ui.components.PickerCard
import com.dockit.app.ui.components.PrimaryButton
import com.dockit.app.ui.components.SectionTitle
import com.dockit.app.ui.components.SuccessScreen
import com.dockit.app.ui.components.ToolBottomBar
import com.dockit.app.ui.components.ToolScreen
import com.dockit.app.ui.theme.EaseOut
import com.dockit.app.ui.theme.ToolRose
import com.dockit.app.ui.theme.pressScale

@Composable
fun CompressScreen(onBack: () -> Unit) {
    val viewModel: CompressViewModel = viewModel()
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
                title = tr("Comprimir PDF"),
                subtitle = tr("Reduce el peso para compartirlo más rápido."),
                onBack = onBack,
                backEnabled = !operation.working,
                error = operation.error ?: state.pickError,
                onDismissError = {
                    viewModel.clearError()
                    viewModel.dismissError()
                },
                bottomBar = {
                    ToolBottomBar(
                        hint = if (state.pdf == null) tr("Elige un PDF para empezar.") else null,
                    ) {
                        PrimaryButton(
                            text = tr("Comprimir PDF"),
                            onClick = viewModel::compress,
                            enabled = state.pdf != null && !state.inspecting && !operation.working,
                        )
                    }
                },
            ) {
                val pdf = state.pdf
                if (pdf == null) {
                    PickerCard(
                        title = tr("Elegir un PDF"),
                        subtitle = tr("Toca para buscar en tu teléfono."),
                        icon = Icons.Rounded.ZoomInMap,
                        accent = ToolRose,
                        onClick = { picker.launch(arrayOf("application/pdf")) },
                    )
                } else {
                    PdfFileRow(
                        name = pdf.name,
                        sizeBytes = pdf.sizeBytes,
                        pages = pdf.pages,
                        onRemove = viewModel::remove,
                    )
                    Spacer(Modifier.height(18.dp))
                    SectionTitle(tr("Nivel de compresión"))
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CompressOption(
                            title = tr("Equilibrado"),
                            subtitle = tr("Mantiene el texto nítido y reduce las imágenes."),
                            selected = state.mode == CompressMode.Balanced,
                            recommended = true,
                            onClick = { viewModel.setMode(CompressMode.Balanced) },
                        )
                        CompressOption(
                            title = tr("Máxima reducción"),
                            subtitle = tr("Convierte las páginas en imagen. No podrás copiar ni buscar el texto."),
                            selected = state.mode == CompressMode.Maximum,
                            recommended = false,
                            onClick = { viewModel.setMode(CompressMode.Maximum) },
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    InfoNote(
                        text = tr("El PDF original no se modifica. Guardamos una copia nueva."),
                        icon = Icons.Rounded.Info,
                    )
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
                            text = tr("Leyendo el PDF."),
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
private fun CompressOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    recommended: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(140, easing = EaseOut),
        label = "compressBorder",
    )
    val backgroundColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(140, easing = EaseOut),
        label = "compressBackground",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .clip(RoundedCornerShape(18.dp))
            .background(backgroundColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (recommended) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = tr("Recomendado"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(10.dp))
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.outline,
            ),
        )
    }
}
