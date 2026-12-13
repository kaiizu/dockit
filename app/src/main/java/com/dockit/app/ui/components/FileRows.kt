package com.dockit.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import android.net.Uri
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.tr
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dockit.app.core.formatBytes
import com.dockit.app.core.formatRelativeTime
import com.dockit.app.data.RecentFile
import com.dockit.app.data.ToolKind
import com.dockit.app.ui.theme.EaseOut
import com.dockit.app.ui.theme.ToolBlue
import com.dockit.app.ui.theme.ToolViolet
import com.dockit.app.ui.theme.pressScale

@Composable
fun FileRow(
    name: String,
    meta: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.PictureAsPdf,
    accent: Color = ToolViolet,
    thumbnail: (@Composable () -> Unit)? = null,
    controls: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumbnail != null) {
            thumbnail()
        } else {
            IconTile(icon = icon, tint = accent, size = 46.dp)
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = meta,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            content = controls,
        )
    }
}

@Composable
fun PdfFileRow(
    name: String,
    sizeBytes: Long,
    pages: Int,
    index: Int? = null,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val meta = buildString {
        if (index != null) append("${index + 1} · ")
        append(formatBytes(sizeBytes))
        if (pages > 0) {
            append(" · ")
            append(tr(if (pages == 1) "1 página" else "%d páginas", pages))
        }
    }
    FileRow(
        name = name,
        meta = meta,
        modifier = modifier,
        controls = {
            if (onMoveUp != null) {
                RowIconButton(Icons.Rounded.KeyboardArrowUp, tr("Mover arriba"), canMoveUp, onMoveUp)
            }
            if (onMoveDown != null) {
                RowIconButton(Icons.Rounded.KeyboardArrowDown, tr("Mover abajo"), canMoveDown, onMoveDown)
            }
            if (onRemove != null) {
                RowIconButton(Icons.Rounded.Close, tr("Quitar"), true, onRemove, tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f))
            }
        },
    )
}

@Composable
fun PhotoFileRow(
    uri: Uri,
    index: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FileRow(
        name = tr("Foto %d", index + 1),
        meta = tr("Se ajustará a una página"),
        modifier = modifier,
        thumbnail = {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp),
                )
                AsyncImage(
                    model = uri,
                    contentDescription = tr("Foto %d", index + 1),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
        controls = {
            RowIconButton(Icons.Rounded.KeyboardArrowUp, tr("Mover arriba"), canMoveUp, onMoveUp)
            RowIconButton(Icons.Rounded.KeyboardArrowDown, tr("Mover abajo"), canMoveDown, onMoveDown)
            RowIconButton(Icons.Rounded.Close, tr("Quitar"), true, onRemove, tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f))
        },
    )
}

@Composable
fun SimpleFileRow(
    name: String,
    meta: String,
    icon: ImageVector,
    accent: Color = ToolBlue,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FileRow(
        name = name,
        meta = meta,
        modifier = modifier,
        icon = icon,
        accent = accent,
        controls = {
            RowIconButton(Icons.Rounded.Close, tr("Quitar"), true, onRemove, tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f))
        },
    )
}

@Composable
fun RecentRow(
    recent: RecentFile,
    onClick: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        pressedColor = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(Icons.Rounded.PictureAsPdf, ToolViolet, size = 42.dp)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = recent.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tr(ToolKind.labelFor(recent.tool)) + " · " + formatRelativeTime(recent.timestamp),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            AppIconButton(
                icon = Icons.Rounded.Share,
                contentDescription = tr("Compartir %s", recent.name),
                onClick = onShare,
                container = Color.Transparent,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                size = 44.dp,
                iconSize = 19.dp,
            )
        }
    }
}

@Composable
private fun RowIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = if (pressed && enabled) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
        animationSpec = tween(110, easing = EaseOut),
        label = "rowIcon",
    )
    val color = if (enabled) tint else tint.copy(alpha = 0.25f)
    Box(
        modifier = Modifier
            .size(44.dp)
            .pressScale(interaction, enabled)
            .clip(CircleShape)
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = color, modifier = Modifier.size(19.dp))
    }
}
