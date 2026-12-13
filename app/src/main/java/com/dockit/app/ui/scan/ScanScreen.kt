package com.dockit.app.ui.scan

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.AppStrings
import com.dockit.app.ui.text.tr
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.dockit.app.core.scan.Quad
import com.dockit.app.core.scan.ScanFilter
import com.dockit.app.core.scan.ScanPage
import com.dockit.app.ui.components.AppCard
import com.dockit.app.ui.components.AppIconButton
import com.dockit.app.ui.components.IconTile
import com.dockit.app.ui.components.InlineMessage
import com.dockit.app.ui.components.OperationOverlay
import com.dockit.app.ui.components.PrimaryButton
import com.dockit.app.ui.components.SecondaryButton
import com.dockit.app.ui.components.SuccessScreen
import com.dockit.app.ui.components.TextLinkButton
import com.dockit.app.ui.theme.EaseOut
import com.dockit.app.ui.theme.pressScale
import java.io.File

@Composable
fun ScanScreen(onBack: () -> Unit) {
    val viewModel: ScanViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val operation by viewModel.operation.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (!granted) {
            Toast.makeText(context, AppStrings.translate(context, "Sin cámara no podemos escanear."), Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA,
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.error) {
        val message = state.error
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.dismissError()
        }
    }
    LaunchedEffect(operation.error) {
        val message = operation.error
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.clearError()
        }
    }

    BackHandler(enabled = operation.working) { }

    val result = operation.result
    if (result != null) {
        SuccessScreen(result) {
            viewModel.discard()
            onBack()
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                !hasPermission -> ScanPermissionScreen(
                    onRequest = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onOpenSettings = { openAppSettings(context) },
                    onBack = {
                        viewModel.discard()
                        onBack()
                    },
                )
                state.step == ScanStep.Adjust && state.pending != null -> ScanAdjustScreen(
                    pending = state.pending!!,
                    processing = state.processing,
                    onCornerMove = viewModel::updateCorner,
                    onConfirm = viewModel::confirmAdjust,
                    onReset = viewModel::resetAdjust,
                    onRetake = viewModel::retake,
                )
                state.step == ScanStep.Review -> ScanReviewScreen(
                    state = state,
                    onAddPage = viewModel::addPage,
                    onRemovePage = viewModel::removePage,
                    onFilter = viewModel::setFilter,
                    onSavePdf = viewModel::savePdf,
                    onSavePhotos = viewModel::savePhotos,
                    onExit = {
                        viewModel.discard()
                        onBack()
                    },
                    saving = operation.working,
                )
                else -> ScanCameraScreen(
                    viewModel = viewModel,
                    state = state,
                    onExit = {
                        viewModel.discard()
                        onBack()
                    },
                )
            }
            OperationOverlay(operation)
        }
    }
}

private fun openAppSettings(context: android.content.Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        android.net.Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@Composable
private fun ScanPermissionScreen(
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            AppIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = tr("Cerrar"),
                onClick = onBack,
                container = MaterialTheme.colorScheme.surfaceVariant,
            )
        }
        Spacer(Modifier.weight(1f))
        IconTile(
            icon = Icons.Rounded.PhotoCamera,
            tint = MaterialTheme.colorScheme.tertiary,
            size = 88.dp,
            iconSize = 40.dp,
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = tr("Activa la cámara"),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = tr("Usamos la cámara solo mientras escaneas. Todo se procesa en tu teléfono."),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        PrimaryButton(
            text = tr("Permitir cámara"),
            onClick = onRequest,
            icon = Icons.Rounded.PhotoCamera,
        )
        Spacer(Modifier.height(10.dp))
        TextLinkButton(text = tr("Abrir ajustes de la app"), onClick = onOpenSettings)
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ScanCameraScreen(
    viewModel: ScanViewModel,
    state: ScanUiState,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FIT_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var controller by remember { mutableStateOf<ScanCameraController?>(null) }

    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, view) }
        insets?.isAppearanceLightStatusBars = false
        insets?.isAppearanceLightNavigationBars = false
        val cameraController = ScanCameraController(
            context = context,
            lifecycleOwner = lifecycleOwner,
            viewModel = viewModel,
            onError = { message -> viewModel.onCaptureError(message) },
        )
        controller = cameraController
        cameraController.bind(previewView)
        onDispose {
            cameraController.close()
            controller = null
            val dark = (context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            insets?.isAppearanceLightStatusBars = !dark
            insets?.isAppearanceLightNavigationBars = !dark
        }
    }

    LaunchedEffect(state.flashOn) {
        controller?.setFlash(state.flashOn)
    }

    val close = {
        if (state.pages.isNotEmpty()) viewModel.toReview()
        else {
            viewModel.discard()
            onExit()
        }
    }
    BackHandler {
        if (state.pages.isNotEmpty()) viewModel.toReview()
        else {
            viewModel.discard()
            onExit()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )
        ScanOverlay(
            quad = state.quad,
            aspect = state.previewAspect,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(190.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(300.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = tr("Cerrar escáner"),
                    onClick = close,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = tr("Escanear"),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
                Spacer(Modifier.weight(1f))
                GlassIconButton(
                    icon = if (state.flashOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    contentDescription = if (state.flashOn) tr("Apagar flash") else tr("Encender flash"),
                    onClick = { viewModel.setFlash(!state.flashOn) },
                )
            }
            Spacer(Modifier.height(10.dp))
            val detected = state.quad != null
            GlassStatusPill(
                text = when {
                    state.capturing -> tr("Capturando.")
                    detected -> tr("Documento detectado")
                    else -> tr("Apunta al documento")
                },
                accent = detected || state.capturing,
                dotColor = if (detected) Color(0xFF70F3BC) else Color.White.copy(alpha = 0.65f),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                if (state.pages.isNotEmpty()) {
                    Box(modifier = Modifier.align(Alignment.CenterStart)) {
                        ScanThumbnail(
                            page = state.pages.last(),
                            count = state.pages.size,
                            onClick = viewModel::toReview,
                        )
                    }
                }
                ShutterButton(
                    capturing = state.capturing,
                    enabled = !state.capturing,
                    onClick = {
                        haptic.performHapticFeedback(
                            androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress
                        )
                        controller?.capture()
                    },
                    modifier = Modifier.align(Alignment.Center),
                )
                if (state.pages.isNotEmpty()) {
                    Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                        GlassTextButton(
                            text = tr("Listo"),
                            onClick = viewModel::toReview,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = tr("Coloca el documento sobre una superficie oscura."),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.62f),
                textAlign = TextAlign.Center,
            )
        }

        if (state.capturing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.04f)),
            )
        }
    }
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(44.dp)
            .pressScale(interaction)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.30f))
            .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun GlassStatusPill(
    text: String,
    accent: Boolean,
    dotColor: Color,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.34f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.92f),
        )
    }
}

@Composable
private fun GlassTextButton(text: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(44.dp)
            .pressScale(interaction)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.34f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun ShutterButton(
    capturing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(80.dp)
            .pressScale(interaction, enabled)
            .clip(CircleShape)
            .border(3.dp, Color.White.copy(alpha = 0.90f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.96f)),
            contentAlignment = Alignment.Center,
        ) {
            if (capturing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ScanThumbnail(
    page: ScanPage,
    count: Int,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = page.previewFile,
            contentDescription = tr("Última página escaneada"),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(3.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.70f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun ScanReviewScreen(
    state: ScanUiState,
    onAddPage: () -> Unit,
    onRemovePage: (ScanPage) -> Unit,
    onFilter: (ScanFilter) -> Unit,
    onSavePdf: () -> Unit,
    onSavePhotos: () -> Unit,
    onExit: () -> Unit,
    saving: Boolean,
) {
    var showDiscard by remember { mutableStateOf(false) }
    var previewPage by remember { mutableStateOf<ScanPage?>(null) }
    var previewFile by remember { mutableStateOf<File?>(null) }
    val pages = state.pages
    BackHandler(enabled = previewPage == null && !saving) { showDiscard = true }
    BackHandler(enabled = previewPage != null) {
        previewPage = null
        previewFile = null
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = tr("Añadir otra página"),
                onClick = onAddPage,
                container = MaterialTheme.colorScheme.surfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("Revisar escaneo"),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = tr(if (pages.size == 1) "1 página" else "%d páginas", pages.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AppIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = tr("Descartar escaneo"),
                onClick = { showDiscard = true },
                container = MaterialTheme.colorScheme.surfaceVariant,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = tr("Filtro"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (state.filtering) {
                    Spacer(Modifier.width(8.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.7.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tr("Aplicando."),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScanFilter.entries.forEach { filter ->
                    FilterPill(
                        label = tr(filter.label),
                        selected = state.filter == filter,
                        onClick = { onFilter(filter) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = tr("Vista previa del filtro. Se aplica a todas las páginas al guardar."),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.warning?.let {
                Spacer(Modifier.height(10.dp))
                InlineMessage(text = it, isError = false)
            }
            Spacer(Modifier.height(12.dp))
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                AddPageCard(onClick = onAddPage)
            }
            items(pages, key = { it.id }) { page ->
                ScanPageCard(
                    page = page,
                    previewFile = state.filteredPreviews[page.id] ?: page.previewFile,
                    index = pages.indexOfFirst { it.id == page.id } + 1,
                    onOpen = {
                        previewPage = page
                        previewFile = state.filteredPreviews[page.id] ?: page.previewFile
                    },
                    onRemove = { onRemovePage(page) },
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Column {
                PrimaryButton(
                    text = tr("Guardar PDF"),
                    onClick = onSavePdf,
                    enabled = pages.isNotEmpty() && !saving,
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = tr("Guardar fotos"),
                    onClick = onSavePhotos,
                    enabled = pages.isNotEmpty() && !saving,
                )
            }
        }
    }

        val page = previewPage
        if (page != null) {
            PagePreviewOverlay(
                page = page,
                file = previewFile ?: page.previewFile,
                index = pages.indexOfFirst { it.id == page.id } + 1,
                total = pages.size,
                filter = state.filter,
                onDismiss = {
                    previewPage = null
                    previewFile = null
                },
            )
        }
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text(tr("¿Descartar este escaneo?")) },
            text = { Text(tr("Se eliminarán las páginas que escaneaste.")) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscard = false
                    onExit()
                }) {
                    Text(tr("Descartar"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscard = false }) {
                    Text(tr("Cancelar"))
                }
            },
            shape = RoundedCornerShape(24.dp),
        )
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val background = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .height(36.dp)
            .pressScale(interaction)
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = content)
    }
}

@Composable
private fun AddPageCard(onClick: () -> Unit) {
    AppCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        pressedColor = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(
                icon = Icons.Rounded.Add,
                tint = MaterialTheme.colorScheme.tertiary,
                size = 38.dp,
                iconSize = 20.dp,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = tr("Añadir página"),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ScanPageCard(
    page: ScanPage,
    previewFile: File,
    index: Int,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onOpen),
    ) {
        AsyncImage(
            model = previewFile,
            contentDescription = tr("Página %d", index),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .padding(4.dp),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                text = "$index",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
        }
        AppIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = tr("Eliminar página %d", index),
            onClick = onRemove,
            container = Color.Black.copy(alpha = 0.55f),
            tint = Color.White,
            size = 34.dp,
            iconSize = 16.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
        )
    }
}

@Composable
private fun PagePreviewOverlay(
    page: ScanPage,
    file: File,
    index: Int,
    total: Int,
    filter: ScanFilter,
    onDismiss: () -> Unit,
) {
    var scale by remember(page.id) { mutableStateOf(1f) }
    var offset by remember(page.id) { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, view) }
        insets?.isAppearanceLightStatusBars = false
        insets?.isAppearanceLightNavigationBars = false
        onDispose {
            val dark = (context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            insets?.isAppearanceLightStatusBars = !dark
            insets?.isAppearanceLightNavigationBars = !dark
        }
    }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale * zoomChange).coerceIn(1f, 5f)
        scale = next
        offset = if (next <= 1f) {
            Offset.Zero
        } else {
            clampPreviewOffset(offset + panChange, next, viewport)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0C0F))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        AsyncImage(
            model = file,
            contentDescription = tr("Página %d de %d", index, total),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .onSizeChanged { viewport = it }
                .pointerInput(file) {
                    detectTapGestures(
                        onTap = {
                            if (scale > 1.01f) {
                                scale = 1f
                                offset = Offset.Zero
                            }
                        },
                        onDoubleTap = { tap ->
                            if (scale > 1.01f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                                offset = clampPreviewOffset(
                                    Offset(
                                        x = (viewport.width / 2f - tap.x) * (scale - 1f),
                                        y = (viewport.height / 2f - tap.y) * (scale - 1f),
                                    ),
                                    scale,
                                    viewport,
                                )
                            }
                        },
                    )
                }
                .transformable(transformState)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(150.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.62f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = tr("Cerrar vista previa"),
                onClick = onDismiss,
                container = Color.White.copy(alpha = 0.10f),
                tint = Color.White,
            )
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = tr("Página %d de %d", index, total),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
                Text(
                    text = tr(filter.label),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
        }
        Text(
            text = if (scale > 1.01f) {
                tr("Toca para restablecer")
            } else {
                tr("Pellizca o toca dos veces para acercar")
            },
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.7f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.10f))
                .padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

private fun clampPreviewOffset(offset: Offset, scale: Float, viewport: IntSize): Offset {
    if (scale <= 1f || viewport.width == 0 || viewport.height == 0) return Offset.Zero
    val maxX = viewport.width * (scale - 1f) / 2f
    val maxY = viewport.height * (scale - 1f) / 2f
    return Offset(
        x = offset.x.coerceIn(-maxX, maxX),
        y = offset.y.coerceIn(-maxY, maxY),
    )
}
