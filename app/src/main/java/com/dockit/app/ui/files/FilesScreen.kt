package com.dockit.app.ui.files

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.AppStrings
import com.dockit.app.ui.text.tr
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dockit.app.DocKitApp
import com.dockit.app.data.toSavedFile
import com.dockit.app.data.RecentFile
import com.dockit.app.ui.components.AppIconButton
import com.dockit.app.ui.components.IconTile
import com.dockit.app.ui.components.PrimaryButton
import com.dockit.app.ui.components.RecentRow
import com.dockit.app.ui.components.TrustFooter
import com.dockit.app.ui.theme.ToolViolet

@Composable
fun FilesScreen(onBack: () -> Unit) {
    val viewModel: RecentsViewModel = viewModel()
    val recents by viewModel.recents.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val store = remember { (context.applicationContext as DocKitApp).container.files }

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
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = tr("Volver"),
                    onClick = onBack,
                    container = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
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
                text = tr("Recientes"),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = tr("Tus archivos, siempre a mano."),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(22.dp))
        }

        if (recents.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IconTile(
                        icon = Icons.Rounded.PictureAsPdf,
                        tint = ToolViolet,
                        size = 72.dp,
                        iconSize = 34.dp,
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = tr("Aquí verás tus archivos"),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = tr("Cuando crees un PDF, aparecerá en esta lista."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(22.dp))
                    PrimaryButton(
                        text = tr("Crear mi primer PDF"),
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth(0.8f),
                    )
                }
            }
        } else {
            items(count = recents.size, key = { recents[it].uri }) { index ->
                val recent = recents[index]
                Column {
                    if (index > 0) Spacer(Modifier.height(8.dp))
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
