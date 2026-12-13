package com.dockit.app.ui.home

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.ZoomInMap
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.dockit.app.R
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.AppStrings
import com.dockit.app.ui.text.tr
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dockit.app.DocKitApp
import com.dockit.app.data.toSavedFile
import com.dockit.app.data.RecentFile
import com.dockit.app.ui.components.AppIconButton
import com.dockit.app.ui.components.HeroToolCard
import com.dockit.app.ui.components.IncomingBanner
import com.dockit.app.ui.components.RecentRow
import com.dockit.app.ui.components.ScanBanner
import com.dockit.app.ui.components.SectionTitle
import com.dockit.app.ui.components.SmallToolCard
import com.dockit.app.ui.components.TextLinkButton
import com.dockit.app.ui.components.TrustFooter
import com.dockit.app.ui.files.RecentsViewModel
import com.dockit.app.ui.nav.Routes
import com.dockit.app.ui.theme.ToolAmber
import com.dockit.app.ui.theme.ToolBlue
import com.dockit.app.ui.theme.ToolRose
import com.dockit.app.ui.theme.ToolTeal

private data class HomeTool(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
)

@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    receivedCount: Int = 0,
    onOpenReceived: () -> Unit = {},
) {
    val viewModel: RecentsViewModel = viewModel()
    val recents by viewModel.recents.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val store = remember { (context.applicationContext as DocKitApp).container.files }

    val tools = listOf(
        HomeTool(Routes.Split, tr("Separar PDF"), tr("Divide un PDF en páginas."), Icons.Rounded.CallSplit, ToolTeal),
        HomeTool(Routes.Photo, tr("Fotos a PDF"), tr("Tus fotos, en un PDF."), Icons.Rounded.PhotoLibrary, ToolAmber),
        HomeTool(Routes.Word, tr("Word a PDF"), tr("Tu Word, en PDF."), Icons.Rounded.Description, ToolBlue),
        HomeTool(Routes.Compress, tr("Comprimir PDF"), tr("Reduce el peso del archivo."), Icons.Rounded.ZoomInMap, ToolRose),
    )

    fun open(recent: RecentFile) {
        if (!store.open(recent.toSavedFile())) {
            Toast.makeText(
                context,
                AppStrings.translate(context, "No hay una app para abrir este archivo."),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun share(recent: RecentFile) {
        if (!store.share(recent.toSavedFile())) {
            Toast.makeText(
                context,
                AppStrings.translate(context, "No hay una app para compartir."),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp),
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.ic_logo_mark),
                    contentDescription = "DocKit",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp)),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "DocKit",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, letterSpacing = (-0.2).sp),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.weight(1f))
                Box {
                    AppIconButton(
                        icon = Icons.Rounded.Inbox,
                        contentDescription = tr("Recibidos"),
                        onClick = onOpenReceived,
                        container = MaterialTheme.colorScheme.surface,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 42.dp,
                        iconSize = 20.dp,
                    )
                    if (receivedCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (receivedCount > 9) "9+" else receivedCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                AppIconButton(
                    icon = Icons.Rounded.History,
                    contentDescription = tr("Recientes"),
                    onClick = { onNavigate(Routes.Recents) },
                    container = MaterialTheme.colorScheme.surface,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 42.dp,
                    iconSize = 20.dp,
                )
            }
        }
        item {
            Spacer(Modifier.height(26.dp))
            Text(
                text = tr("¿Qué quieres hacer?"),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = tr("Herramientas simples para tus documentos. Todo se queda en tu teléfono."),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Spacer(Modifier.height(24.dp))
            HeroToolCard(
                title = tr("Unir PDF"),
                subtitle = tr("Junta varios archivos en uno solo."),
                onClick = { onNavigate(Routes.Merge) },
            )
        }
        item {
            Spacer(Modifier.height(12.dp))
            ScanBanner(onClick = { onNavigate(Routes.Scan) })
        }
        if (receivedCount > 0) {
            item {
                Spacer(Modifier.height(12.dp))
                IncomingBanner(count = receivedCount, onClick = onOpenReceived)
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            tools.chunked(2).forEachIndexed { index, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { tool ->
                        SmallToolCard(
                            title = tool.title,
                            subtitle = tool.subtitle,
                            icon = tool.icon,
                            accent = tool.accent,
                            onClick = { onNavigate(tool.route) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
                if (index < tools.chunked(2).lastIndex) {
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
        if (recents.isNotEmpty()) {
            item {
                Spacer(Modifier.height(28.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(tr("Recientes"))
                    Spacer(Modifier.weight(1f))
                    TextLinkButton(
                        text = tr("Ver todo"),
                        onClick = { onNavigate(Routes.Recents) },
                    )
                }
            }
            items(count = minOf(3, recents.size), key = { recents[it].uri }) { index ->
                val recent = recents[index]
                Column {
                    Spacer(Modifier.height(if (index == 0) 6.dp else 8.dp))
                    RecentRow(
                        recent = recent,
                        onClick = { open(recent) },
                        onShare = { share(recent) },
                    )
                }
            }
        }
        item {
            Spacer(Modifier.height(26.dp))
            TrustFooter()
            Spacer(Modifier.height(12.dp))
        }
    }
}
