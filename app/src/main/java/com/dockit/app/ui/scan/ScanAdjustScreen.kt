package com.dockit.app.ui.scan

import android.app.Activity
import android.content.res.Configuration
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.tr
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.dockit.app.core.scan.NormPoint
import com.dockit.app.core.scan.PendingScan
import com.dockit.app.core.scan.Quad
import com.dockit.app.ui.components.AppIconButton
import com.dockit.app.ui.components.PrimaryButton
import com.dockit.app.ui.components.TextLinkButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val AdjustBackground = Color(0xFF0E0F12)
private val AdjustText = Color(0xFFF8F8FA)
private val AdjustMuted = Color(0xFFB7BAC4)
private val AdjustAccent = Color(0xFF70F3BC)
private val AdjustWarning = Color(0xFFFFC66D)
private val AdjustError = Color(0xFFFFB4AB)

@Composable
fun ScanAdjustScreen(
    pending: PendingScan,
    processing: Boolean,
    onCornerMove: (Int, NormPoint) -> Unit,
    onConfirm: () -> Unit,
    onReset: () -> Unit,
    onRetake: () -> Unit,
) {
    val view = LocalView.current
    val context = LocalContext.current
    var showRetakeDialog by remember { mutableStateOf(false) }
    val valid = pending.quad.isValidCrop()

    // Copia reducida para la lupa de precisión (evita cargar 12 MP en el Canvas).
    val loupeBitmap by produceState<ImageBitmap?>(initialValue = null, pending.file) {
        value = withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(pending.file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            var sample = 1
            while (bounds.outWidth / sample > 1800 || bounds.outHeight / sample > 1800) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(pending.file.absolutePath, options)?.asImageBitmap()
        }
    }

    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, view) }
        insets?.isAppearanceLightStatusBars = false
        insets?.isAppearanceLightNavigationBars = false
        onDispose {
            val dark = (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            insets?.isAppearanceLightStatusBars = !dark
            insets?.isAppearanceLightNavigationBars = !dark
        }
    }

    BackHandler(enabled = !processing) { showRetakeDialog = true }

    Box(modifier = Modifier.fillMaxSize().background(AdjustBackground)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = tr("Repetir captura"),
                    onClick = { showRetakeDialog = true },
                    container = Color.White.copy(alpha = 0.08f),
                    tint = AdjustText,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Ajustar bordes"),
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                        color = AdjustText,
                    )
                    Text(
                        text = tr("Arrastra las esquinas hasta el borde del documento."),
                        style = MaterialTheme.typography.labelMedium,
                        color = AdjustMuted,
                    )
                }
                AppIconButton(
                    icon = Icons.Rounded.RestartAlt,
                    contentDescription = tr("Reiniciar bordes"),
                    onClick = onReset,
                    container = Color.White.copy(alpha = 0.08f),
                    tint = AdjustText,
                    size = 40.dp,
                    iconSize = 19.dp,
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp, vertical = 10.dp),
            ) {
                val aspect = pending.width.toFloat() / pending.height.toFloat()
                val contentWidth = if (maxWidth / maxHeight > aspect) maxHeight * aspect else maxWidth
                val contentHeight = contentWidth / aspect
                Box(
                    modifier = Modifier
                        .size(contentWidth, contentHeight)
                        .align(Alignment.Center),
                ) {
                    AsyncImage(
                        model = pending.file,
                        contentDescription = tr("Documento capturado"),
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black),
                    )
                    CropEditorOverlay(
                        quad = pending.quad,
                        loupeBitmap = loupeBitmap,
                        onCornerMove = onCornerMove,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                if (pending.detected == null) {
                    Text(
                        text = tr("No se detectó el borde. Coloca las esquinas a mano."),
                        style = MaterialTheme.typography.labelMedium,
                        color = AdjustWarning,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                if (!valid) {
                    Text(
                        text = tr("Marca las cuatro esquinas sin cruzar los lados."),
                        style = MaterialTheme.typography.labelMedium,
                        color = AdjustError,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                PrimaryButton(
                    text = if (processing) tr("Preparando página.") else tr("Listo"),
                    onClick = onConfirm,
                    enabled = valid && !processing,
                    icon = if (processing) null else Icons.Rounded.Check,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextLinkButton(
                        text = tr("Reiniciar bordes"),
                        onClick = onReset,
                        color = AdjustText,
                    )
                    Spacer(Modifier.width(4.dp))
                    TextLinkButton(
                        text = tr("Repetir captura"),
                        onClick = { showRetakeDialog = true },
                        color = AdjustMuted,
                    )
                }
            }
        }

        if (processing) {
            val interaction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = {},
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = AdjustAccent, strokeWidth = 3.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = tr("Preparando página."),
                        style = MaterialTheme.typography.labelLarge,
                        color = AdjustText,
                    )
                }
            }
        }
    }

    if (showRetakeDialog) {
        AlertDialog(
            onDismissRequest = { showRetakeDialog = false },
            title = { Text(tr("¿Repetir la captura?")) },
            text = { Text(tr("Se perderán los ajustes de bordes de esta página.")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRetakeDialog = false
                        onRetake()
                    },
                ) {
                    Text(tr("Repetir"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRetakeDialog = false }) {
                    Text(tr("Cancelar"))
                }
            },
            shape = RoundedCornerShape(24.dp),
        )
    }
}

@Composable
private fun CropEditorOverlay(
    quad: Quad,
    loupeBitmap: ImageBitmap?,
    onCornerMove: (Int, NormPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }
    var pressedCorner by remember { mutableIntStateOf(-1) }
    val haptic = LocalHapticFeedback.current

    Box(modifier = modifier.onSizeChanged { overlaySize = it }) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (overlaySize.width <= 0 || overlaySize.height <= 0) return@Canvas
            val points = quad.points.map {
                Offset(it.x * size.width, it.y * size.height)
            }
            val polygon = Path().apply {
                moveTo(points[0].x, points[0].y)
                lineTo(points[1].x, points[1].y)
                lineTo(points[2].x, points[2].y)
                lineTo(points[3].x, points[3].y)
                close()
            }
            val dim = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                addPath(polygon)
            }
            drawPath(dim, Color.Black.copy(alpha = 0.42f))
            drawPath(
                path = polygon,
                color = AdjustAccent.copy(alpha = 0.22f),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
            )
            drawPath(
                path = polygon,
                color = AdjustAccent,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        quad.points.forEachIndexed { index, point ->
            CornerHandle(
                index = index,
                point = point,
                overlaySize = overlaySize,
                pressed = pressedCorner == index,
                onStart = {
                    pressedCorner = index
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onMove = { next -> onCornerMove(index, next) },
                onEnd = { pressedCorner = -1 },
            )
        }

        if (pressedCorner in 0..3 && loupeBitmap != null) {
            CornerLoupe(
                bitmap = loupeBitmap,
                point = quad.points[pressedCorner],
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun CornerLoupe(
    bitmap: ImageBitmap,
    point: NormPoint,
    modifier: Modifier = Modifier,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(120, easing = FastOutSlowInEasing),
        label = "loupeAlpha",
    )

    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val radius = 62.dp.toPx()
        val gap = 34.dp.toPx()
        val margin = 6.dp.toPx()
        val cornerX = point.x * size.width
        val cornerY = point.y * size.height

        val centerX = cornerX.coerceIn(radius + margin, size.width - radius - margin)
        val above = point.y > 0.5f
        var centerY = if (above) cornerY - radius - gap else cornerY + radius + gap
        if (centerY - radius < margin) centerY = cornerY + radius + gap
        if (centerY + radius > size.height - margin) centerY = cornerY - radius - gap
        centerY = centerY.coerceIn(radius + margin, size.height - radius - margin)

        drawCircle(
            color = Color.Black.copy(alpha = 0.38f * alpha),
            radius = radius + 5.dp.toPx(),
            center = Offset(centerX, centerY),
        )

        val diameter = radius * 2f
        val zoom = 2.6f
        val sourceWidth = (diameter / zoom * bitmap.width / size.width)
            .coerceAtMost(bitmap.width.toFloat())
            .coerceAtLeast(1f)
        val sourceHeight = (diameter / zoom * bitmap.height / size.height)
            .coerceAtMost(bitmap.height.toFloat())
            .coerceAtLeast(1f)
        val cornerBitmapX = point.x * bitmap.width
        val cornerBitmapY = point.y * bitmap.height
        val sourceLeft = (cornerBitmapX - sourceWidth / 2f)
            .coerceIn(0f, (bitmap.width - sourceWidth).coerceAtLeast(0f))
        val sourceTop = (cornerBitmapY - sourceHeight / 2f)
            .coerceIn(0f, (bitmap.height - sourceHeight).coerceAtLeast(0f))

        val clip = Path().apply {
            addOval(Rect(centerX - radius, centerY - radius, centerX + radius, centerY + radius))
        }
        clipPath(clip) {
            drawImage(
                image = bitmap,
                srcOffset = IntOffset(sourceLeft.roundToInt(), sourceTop.roundToInt()),
                srcSize = IntSize(sourceWidth.roundToInt(), sourceHeight.roundToInt()),
                dstOffset = IntOffset(
                    (centerX - radius).roundToInt(),
                    (centerY - radius).roundToInt(),
                ),
                dstSize = IntSize(diameter.roundToInt(), diameter.roundToInt()),
                filterQuality = FilterQuality.High,
                alpha = alpha,
            )
        }
        drawCircle(
            color = Color.Black.copy(alpha = 0.55f * alpha),
            radius = radius + 3.dp.toPx(),
            center = Offset(centerX, centerY),
            style = Stroke(2.dp.toPx()),
        )
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = radius,
            center = Offset(centerX, centerY),
            style = Stroke(3.dp.toPx()),
        )
        drawCircle(
            color = AdjustAccent.copy(alpha = alpha),
            radius = radius + 2.dp.toPx(),
            center = Offset(centerX, centerY),
            style = Stroke(1.5.dp.toPx()),
        )

        val crossX = centerX - radius + ((cornerBitmapX - sourceLeft) / sourceWidth) * diameter
        val crossY = centerY - radius + ((cornerBitmapY - sourceTop) / sourceHeight) * diameter
        drawCircle(Color.Black.copy(alpha = 0.85f * alpha), 3.dp.toPx(), Offset(crossX, crossY))
        drawCircle(
            color = Color.White.copy(alpha = 0.92f * alpha),
            radius = 5.dp.toPx(),
            center = Offset(crossX, crossY),
            style = Stroke(1.3.dp.toPx()),
        )
    }
}

@Composable
private fun CornerHandle(
    index: Int,
    point: NormPoint,
    overlaySize: IntSize,
    pressed: Boolean,
    onStart: () -> Unit,
    onMove: (NormPoint) -> Unit,
    onEnd: () -> Unit,
) {
    // El punto de partida se fija al empezar a arrastrar para no acumular
    // deltas sobre una posición que ya cambió.
    val latestPoint by rememberUpdatedState(point)
    var startX = 0f
    var startY = 0f
    var accumulatedX = 0f
    var accumulatedY = 0f
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.28f else 1f,
        animationSpec = tween(140, easing = FastOutSlowInEasing),
        label = "cornerScale",
    )

    Box(
        modifier = Modifier
            .offset {
                if (overlaySize.width <= 0 || overlaySize.height <= 0) {
                    IntOffset.Zero
                } else {
                    IntOffset(
                        (point.x * overlaySize.width - 24.dp.toPx()).roundToInt(),
                        (point.y * overlaySize.height - 24.dp.toPx()).roundToInt(),
                    )
                }
            }
            .size(48.dp)
            .pointerInput(index, overlaySize) {
                detectDragGestures(
                    onDragStart = {
                        startX = latestPoint.x
                        startY = latestPoint.y
                        accumulatedX = 0f
                        accumulatedY = 0f
                        onStart()
                    },
                    onDragEnd = onEnd,
                    onDragCancel = onEnd,
                ) { change, dragAmount ->
                    change.consume()
                    accumulatedX += dragAmount.x
                    accumulatedY += dragAmount.y
                    if (overlaySize.width > 0 && overlaySize.height > 0) {
                        onMove(
                            NormPoint(
                                startX + accumulatedX / overlaySize.width,
                                startY + accumulatedY / overlaySize.height,
                            ),
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .scale(scale)
                .shadow(10.dp, CircleShape)
                .background(Color.White, CircleShape)
                .border(3.dp, AdjustAccent, CircleShape),
        )
    }
}
