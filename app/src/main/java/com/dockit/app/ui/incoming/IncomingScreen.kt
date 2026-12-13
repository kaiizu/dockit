package com.dockit.app.ui.incoming

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ZoomInMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.AppStrings
import com.dockit.app.ui.text.tr
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dockit.app.DocKitApp
import com.dockit.app.core.IncomingFile
import com.dockit.app.core.IncomingStore
import com.dockit.app.core.formatBytes
import com.dockit.app.ui.components.AppIconButton
import com.dockit.app.ui.components.CompactButton
import com.dockit.app.ui.components.IconTile
import com.dockit.app.ui.components.InfoNote
import com.dockit.app.ui.components.PickerCard
import com.dockit.app.ui.components.PrimaryButton
import com.dockit.app.ui.components.SecondaryButton
import com.dockit.app.ui.components.SectionTitle
import com.dockit.app.ui.components.TextLinkButton
import com.dockit.app.ui.components.ToolBottomBar
import com.dockit.app.ui.components.ToolScreen
import com.dockit.app.ui.nav.Routes
import com.dockit.app.ui.theme.ToolAmber
import com.dockit.app.ui.theme.ToolBlue
import com.dockit.app.ui.theme.ToolRose
import kotlinx.coroutines.launch

private data class IncomingAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
fun IncomingScreen(
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DocKitApp
    val store = remember { app.container.incoming }
    val pending = remember { app.container.pending }
    val files by store.files.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var error by remember { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Long>() }
    var knownIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    LaunchedEffect(files) {
        val ids = files.map { it.id }.toSet()
        selected.retainAll { it in ids }
        files.forEach { file ->
            if (file.id !in knownIds && file.id !in selected) selected.add(file.id)
        }
        knownIds = ids
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val added = store.addFromUris(uris)
                if (added == 0) {
                    error = AppStrings.translate(
                        context,
                        "No pudimos leer esos archivos. Deben ser PDF o Word.",
                    )
                }
            }
        }
    }
    val pickMime = arrayOf(IncomingStore.MIME_PDF, IncomingStore.MIME_DOCX)

    val selectedFiles = files.filter { it.id in selected }
    val pdfs = selectedFiles.filter { it.mime == IncomingStore.MIME_PDF }
    val docs = selectedFiles.filter { it.mime == IncomingStore.MIME_DOCX }

    val primary = when {
        pdfs.size >= 2 -> IncomingAction(
            label = tr("Unir %d PDFs", pdfs.size),
            icon = Icons.AutoMirrored.Rounded.CallMerge,
        ) {
            pending.setMerge(pdfs.map { store.uriFor(it) })
            onNavigate(Routes.Merge)
        }
        pdfs.size == 1 -> IncomingAction(
            label = tr("Comprimir PDF"),
            icon = Icons.Rounded.ZoomInMap,
        ) {
            pending.setCompress(store.uriFor(pdfs.first()))
            onNavigate(Routes.Compress)
        }
        docs.size == 1 && pdfs.isEmpty() -> IncomingAction(
            label = tr("Word a PDF"),
            icon = Icons.Rounded.Description,
        ) {
            pending.setWord(store.uriFor(docs.first()))
            onNavigate(Routes.Word)
        }
        else -> null
    }

    val secondary = buildList {
        if (pdfs.size == 1) {
            add(
                IncomingAction(tr("Separar PDF"), Icons.Rounded.CallSplit) {
                    pending.setSplit(store.uriFor(pdfs.first()))
                    onNavigate(Routes.Split)
                },
            )
        }
        if (docs.size == 1 && primary?.label != tr("Word a PDF")) {
            add(
                IncomingAction(tr("Word a PDF"), Icons.Rounded.Description) {
                    pending.setWord(store.uriFor(docs.first()))
                    onNavigate(Routes.Word)
                },
            )
        }
    }

    fun toggle(file: IncomingFile) {
        if (file.id in selected) selected.remove(file.id) else selected.add(file.id)
    }

    ToolScreen(
        title = tr("Recibidos"),
        subtitle = tr("Archivos que compartiste o abriste con DocKit. Elige qué hacer."),
        onBack = onBack,
        error = error,
        onDismissError = { error = null },
        bottomBar = {
            ToolBottomBar(
                hint = when {
                    files.isEmpty() -> tr("Comparte un PDF o Word con DocKit desde WhatsApp.")
                    primary == null -> tr("Marca un PDF o un Word. Para unir, elige al menos 2 PDFs.")
                    else -> null
                },
            ) {
                if (files.isEmpty()) {
                    PrimaryButton(
                        text = tr("Añadir archivos"),
                        onClick = { picker.launch(pickMime) },
                        icon = Icons.Rounded.Add,
                    )
                } else {
                    PrimaryButton(
                        text = primary?.label ?: tr("Elige una acción"),
                        onClick = { primary?.onClick?.invoke() },
                        enabled = primary != null,
                        icon = primary?.icon,
                    )
                }
            }
        },
    ) {
        if (files.isEmpty()) {
            PickerCard(
                title = tr("Añadir archivos"),
                subtitle = tr("PDF o Word desde WhatsApp, Descargas o cualquier app."),
                icon = Icons.Rounded.Inbox,
                accent = ToolBlue,
                onClick = { picker.launch(pickMime) },
            )
            Spacer(Modifier.height(12.dp))
            InfoNote(
                text = tr("Desde WhatsApp también puedes compartir un documento con DocKit; aparecerá aquí."),
                icon = Icons.Rounded.Inbox,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(tr("Archivos recibidos"))
                Spacer(Modifier.weight(1f))
                Text(
                    text = tr(if (files.size == 1) "1 archivo" else "%d archivos", files.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                files.forEach { file ->
                    IncomingFileRow(
                        file = file,
                        checked = file.id in selected,
                        onToggle = { toggle(file) },
                        onRemove = { store.remove(file) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            CompactButton(
                text = tr("Añadir más"),
                onClick = { picker.launch(pickMime) },
                icon = Icons.Rounded.Add,
            )
            Spacer(Modifier.height(8.dp))
            TextLinkButton(text = tr("Vaciar recibidos"), onClick = { showClearDialog = true })

            if (secondary.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SectionTitle(tr("Otras acciones"))
                Spacer(Modifier.height(8.dp))
                secondary.forEach { action ->
                    SecondaryButton(
                        text = action.label,
                        onClick = action.onClick,
                        icon = action.icon,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            InfoNote(
                text = tr("Los archivos se guardan en DocKit hasta que los borres. Elige la acción con la selección de arriba."),
                icon = Icons.Rounded.Inbox,
            )
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(tr("¿Vaciar Recibidos?")) },
            text = { Text(tr("Se eliminarán las copias guardadas en DocKit.")) },
            confirmButton = {
                TextButton(onClick = {
                    store.clear()
                    selected.clear()
                    showClearDialog = false
                }) {
                    Text(tr("Vaciar"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(tr("Cancelar"))
                }
            },
            shape = RoundedCornerShape(24.dp),
        )
    }
}

@Composable
private fun IncomingFileRow(
    file: IncomingFile,
    checked: Boolean,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    val isPdf = file.mime == IncomingStore.MIME_PDF
    val accent = if (isPdf) ToolRose else ToolBlue
    val icon = if (isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Description
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onToggle)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
        )
        Spacer(Modifier.width(4.dp))
        IconTile(icon = icon, tint = accent, size = 42.dp, iconSize = 20.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${formatBytes(file.sizeBytes)} · ${if (isPdf) "PDF" else "Word"}",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = tr("Quitar de Recibidos"),
            onClick = onRemove,
            container = MaterialTheme.colorScheme.errorContainer,
            tint = MaterialTheme.colorScheme.error,
            size = 34.dp,
            iconSize = 16.dp,
        )
    }
}
