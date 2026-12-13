package com.dockit.app.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.AppStrings
import com.dockit.app.ui.text.tr
import androidx.compose.ui.unit.sp
import com.dockit.app.DocKitApp
import com.dockit.app.core.formatBytes
import com.dockit.app.data.ToolResult
import com.dockit.app.ui.theme.EaseOut
import com.dockit.app.ui.theme.LocalReducedMotion
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.sp

@Composable
fun SuccessScreen(
    result: ToolResult,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { (context.applicationContext as DocKitApp).container.files }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(result.file.mime)
    ) { destination ->
        if (destination != null) {
            scope.launch {
                val saved = store.export(result.file, destination)
                Toast.makeText(
                    context,
                    if (saved) {
                        AppStrings.translate(context, "Archivo guardado")
                    } else {
                        AppStrings.translate(context, "No se pudo guardar el archivo")
                    },
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    LaunchedEffect(result.file.uri) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    BackHandler(onBack = onDone)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(34.dp))
        AnimatedCheck()
        Spacer(Modifier.height(20.dp))
        Text(
            text = tr("¡Listo!"),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = tr("Tu documento está listo."),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(
                icon = Icons.Rounded.PictureAsPdf,
                tint = MaterialTheme.colorScheme.primary,
                size = 46.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = result.file.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${formatBytes(result.file.sizeBytes)} · ${result.file.location}",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        result.detail?.let { detail ->
            Spacer(Modifier.height(12.dp))
            DetailChip(
                AppStrings.format(
                    context,
                    detail.spanish,
                    *detail.args.toTypedArray(),
                ),
            )
        }

        val share = {
            if (!store.share(result.file)) {
                Toast.makeText(
                    context,
                    AppStrings.translate(context, "No hay una app para compartir."),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        val open = {
            if (!store.open(result.file)) {
                Toast.makeText(
                    context,
                    AppStrings.translate(context, "No hay una app para abrir este archivo."),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        val whatsapp = {
            if (!store.shareToWhatsApp(result.file)) {
                Toast.makeText(
                    context,
                    AppStrings.translate(context, "WhatsApp no está instalado en este teléfono."),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }

        Spacer(Modifier.height(30.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SuccessAction(
                label = tr("Abrir"),
                icon = Icons.Rounded.OpenInNew,
                container = MaterialTheme.colorScheme.primary,
                content = MaterialTheme.colorScheme.onPrimary,
                elevation = 10.dp,
                modifier = Modifier.weight(1f),
                onClick = open,
            )
            SuccessAction(
                label = "WhatsApp",
                icon = Icons.Rounded.Chat,
                container = Color(0xFF25D366).copy(alpha = 0.16f),
                content = MaterialTheme.colorScheme.onSurface,
                iconTint = Color(0xFF1FAF5E),
                modifier = Modifier.weight(1f),
                onClick = whatsapp,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SuccessAction(
                label = tr("Guardar en…"),
                icon = Icons.Rounded.FolderOpen,
                container = MaterialTheme.colorScheme.surface,
                content = MaterialTheme.colorScheme.onSurface,
                elevation = 2.dp,
                modifier = Modifier.weight(1f),
                onClick = { exportPicker.launch(result.file.name) },
            )
            SuccessAction(
                label = tr("Compartir"),
                icon = Icons.Rounded.Share,
                container = MaterialTheme.colorScheme.surface,
                content = MaterialTheme.colorScheme.onSurface,
                elevation = 2.dp,
                modifier = Modifier.weight(1f),
                onClick = share,
            )
        }
        Spacer(Modifier.height(14.dp))
        TextLinkButton(text = tr("Volver al inicio"), onClick = onDone)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SuccessAction(
    label: String,
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    iconTint: Color = content,
    elevation: Dp = 0.dp,
    onClick: () -> Unit,
) {
    AppCard(
        onClick = onClick,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(16.dp),
        containerColor = container,
        pressedColor = container.copy(alpha = 0.82f),
        elevation = elevation,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                color = content,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AnimatedCheck() {
    val reduced = LocalReducedMotion.current
    val scale = remember { Animatable(if (reduced) 1f else 0.90f) }
    val alpha = remember { Animatable(if (reduced) 1f else 0f) }
    val checkProgress = remember { Animatable(if (reduced) 1f else 0f) }
    val tertiary = MaterialTheme.colorScheme.tertiary

    LaunchedEffect(reduced) {
        if (!reduced) {
            launch { alpha.animateTo(1f, tween(160, easing = EaseOut)) }
            launch { scale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
            checkProgress.animateTo(1f, tween(420, delayMillis = 60, easing = EaseOut))
        }
    }

    Box(modifier = Modifier.size(150.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(color = tertiary.copy(alpha = 0.055f), radius = size.minDimension / 2f)
            drawCircle(color = tertiary.copy(alpha = 0.08f), radius = size.minDimension * 0.36f)
        }
        Box(
            modifier = Modifier
                .size(84.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    this.alpha = alpha.value
                }
                .shadow(
                    elevation = 18.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = tertiary.copy(alpha = 0.35f),
                    spotColor = tertiary.copy(alpha = 0.40f),
                )
                .clip(CircleShape)
                .background(tertiary),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(48.dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.20f, size.height * 0.52f)
                    lineTo(size.width * 0.42f, size.height * 0.73f)
                    lineTo(size.width * 0.81f, size.height * 0.29f)
                }
                val measure = PathMeasure().apply { setPath(path, false) }
                val destination = Path()
                measure.getSegment(0f, measure.length * checkProgress.value, destination, true)
                drawPath(
                    path = destination,
                    color = Color.White,
                    style = Stroke(
                        width = 4.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }
    }
}
