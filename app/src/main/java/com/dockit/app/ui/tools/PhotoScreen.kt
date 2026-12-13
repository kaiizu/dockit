package com.dockit.app.ui.tools

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.AppStrings
import com.dockit.app.ui.text.tr
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dockit.app.ui.components.CompactButton
import com.dockit.app.ui.components.InfoNote
import com.dockit.app.ui.components.OperationOverlay
import com.dockit.app.ui.components.PhotoFileRow
import com.dockit.app.ui.components.PickerCard
import com.dockit.app.ui.components.PrimaryButton
import com.dockit.app.ui.components.SectionTitle
import com.dockit.app.ui.components.SuccessScreen
import com.dockit.app.ui.components.ToolBottomBar
import com.dockit.app.ui.components.ToolScreen
import com.dockit.app.ui.theme.ToolAmber
import java.io.File

@Composable
fun PhotoScreen(onBack: () -> Unit) {
    val viewModel: PhotoViewModel = viewModel()
    val photos by viewModel.photos.collectAsStateWithLifecycle()
    val operation by viewModel.operation.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var cameraFile by remember { mutableStateOf<File?>(null) }

    val gallery = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(50)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addPhotos(uris)
    }

    val camera = rememberLauncherForActivityResult(TakePictureWithPermission()) { success ->
        val uri = cameraUri
        if (success && uri != null) {
            viewModel.addCameraPhoto(uri)
        } else {
            cameraFile?.delete()
        }
        cameraUri = null
        cameraFile = null
    }

    fun pickGallery() {
        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun takePhoto() {
        try {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "foto_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                context.packageName + ".fileprovider",
                file,
            )
            cameraFile = file
            cameraUri = uri
            camera.launch(uri)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                AppStrings.translate(context, "No encontramos una app de cámara."),
                Toast.LENGTH_SHORT,
            ).show()
        } catch (_: Throwable) {
            Toast.makeText(
                context,
                AppStrings.translate(context, "No pudimos abrir la cámara."),
                Toast.LENGTH_SHORT,
            ).show()
        }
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
                title = tr("Fotos a PDF"),
                subtitle = tr("Elige fotos o toma una nueva. Cada una será una página."),
                onBack = onBack,
                backEnabled = !operation.working,
                error = operation.error,
                onDismissError = viewModel::clearError,
                bottomBar = {
                    ToolBottomBar(
                        hint = if (photos.isEmpty()) tr("Elige al menos una foto.") else null,
                    ) {
                        PrimaryButton(
                            text = when (photos.size) {
                                0 -> tr("Crear PDF")
                                1 -> tr("Crear PDF con 1 foto")
                                else -> tr("Crear PDF con %d fotos", photos.size)
                            },
                            onClick = viewModel::create,
                            enabled = photos.isNotEmpty() && !operation.working,
                        )
                    }
                },
            ) {
                if (photos.isEmpty()) {
                    PickerCard(
                        title = tr("Añadir fotos"),
                        subtitle = tr("Elige de la galería. Hasta 50 a la vez."),
                        icon = Icons.Rounded.PhotoLibrary,
                        accent = ToolAmber,
                        onClick = ::pickGallery,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CompactButton(
                            text = tr("Tomar foto"),
                            onClick = ::takePhoto,
                            icon = Icons.Rounded.PhotoCamera,
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle(tr("Tus fotos"))
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = tr("%d en total", photos.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        photos.forEachIndexed { index, photo ->
                            PhotoFileRow(
                                uri = photo.uri,
                                index = index,
                                canMoveUp = index > 0,
                                canMoveDown = index < photos.lastIndex,
                                onMoveUp = { viewModel.move(index, index - 1) },
                                onMoveDown = { viewModel.move(index, index + 1) },
                                onRemove = { viewModel.remove(photo) },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CompactButton(
                            text = tr("Elegir más"),
                            onClick = ::pickGallery,
                            icon = Icons.Rounded.Add,
                        )
                        CompactButton(
                            text = tr("Tomar foto"),
                            onClick = ::takePhoto,
                            icon = Icons.Rounded.PhotoCamera,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                InfoNote(
                    text = tr("Cada foto será una página. Se ajustan solas y conservan su orientación."),
                    icon = Icons.Rounded.Info,
                )
            }
            OperationOverlay(operation)
        }
    }
}
