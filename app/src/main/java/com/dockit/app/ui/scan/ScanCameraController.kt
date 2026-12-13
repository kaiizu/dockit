package com.dockit.app.ui.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.dockit.app.core.scan.Quad
import java.util.concurrent.Executors

class ScanCameraController(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val viewModel: ScanViewModel,
    private val onError: (String) -> Unit,
) {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private var provider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var camera: Camera? = null
    private var analysis: ImageAnalysis? = null
    private var bound = false
    private var capturing = false
    private var flashOn = false
    private var lastQuad: Quad? = null
    private var stableQuad: Quad? = null
    private var stableSince = 0L
    private var autoCaptureTriggered = false
    private var lastAnalysisAt = 0L

    fun bind(previewView: PreviewView) {
        if (bound) return
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val cameraProvider = future.get()
                provider = cameraProvider
                val preview = Preview.Builder()
                    .setResolutionSelector(aspectSelector())
                    .build()
                    .also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setResolutionSelector(
                        aspectSelector(
                            ResolutionStrategy(
                                Size(1280, 960),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                            ),
                        ),
                    )
                    .build()
                imageAnalysis.setAnalyzer(executor, ::analyze)
                val capture = ImageCapture.Builder()
                    .setResolutionSelector(
                        aspectSelector(
                            ResolutionStrategy(
                                Size(4000, 3000),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                            ),
                        ),
                    )
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .build()
                camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageAnalysis,
                    capture,
                )
                camera?.cameraControl?.enableTorch(flashOn)
                imageCapture = capture
                analysis = imageAnalysis
                bound = true
            } catch (t: Throwable) {
                onError("No pudimos abrir la cámara. Revisa los permisos.")
            }
        }, mainExecutor)
    }

    private fun aspectSelector(strategy: ResolutionStrategy? = null): ResolutionSelector {
        val builder = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
        if (strategy != null) builder.setResolutionStrategy(strategy)
        return builder.build()
    }

    fun setFlash(on: Boolean) {
        flashOn = on
        camera?.cameraControl?.enableTorch(on)
    }

    fun capture() {
        captureInternal()
    }

    private fun captureInternal() {
        if (capturing) return
        val capture = imageCapture
        if (capture == null) {
            onError("La cámara todavía se está preparando.")
            return
        }
        capturing = true
        viewModel.onCaptureStarted()
        val quad = lastQuad
        capture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                try {
                    val bitmap = image.toBitmap()
                    val rotated = rotate(bitmap, image.imageInfo.rotationDegrees)
                    mainExecutor.execute {
                        capturing = false
                        viewModel.onCaptured(rotated, quad)
                    }
                } catch (t: Throwable) {
                    mainExecutor.execute {
                        capturing = false
                        viewModel.onCaptureError("No pudimos tomar la foto. Inténtalo de nuevo.")
                    }
                } finally {
                    image.close()
                }
            }

            override fun onError(exception: ImageCaptureException) {
                capturing = false
                mainExecutor.execute {
                    viewModel.onCaptureError("No pudimos tomar la foto. Inténtalo de nuevo.")
                }
            }
        })
    }

    private fun analyze(image: ImageProxy) {
        try {
            val now = SystemClock.elapsedRealtime()
            if (!bound || capturing || now - lastAnalysisAt < 120L) return
            lastAnalysisAt = now
            val bitmap = image.toBitmap()
            val rotated = rotate(bitmap, image.imageInfo.rotationDegrees)
            try {
                val aspect = rotated.width.toFloat() / rotated.height.toFloat()
                mainExecutor.execute { viewModel.setPreviewAspect(aspect) }
                val quad = viewModel.detect(rotated)
                lastQuad = quad
                updateAutoCapture(quad, now)
                mainExecutor.execute { viewModel.onQuadDetected(quad) }
            } finally {
                rotated.recycle()
            }
        } catch (t: Throwable) {
            // Un frame fallido no debe tumbar la cámara.
        } finally {
            image.close()
        }
    }

    private fun updateAutoCapture(quad: Quad?, now: Long) {
        if (quad == null || !quad.isUsable() || quad.area() < 0.12f) {
            stableQuad = null
            stableSince = 0L
            return
        }
        val previous = stableQuad
        if (previous == null || previous.maxCornerDistance(quad) > 0.025f) {
            stableQuad = quad
            stableSince = now
            return
        }
        if (!autoCaptureTriggered && stableSince > 0L && now - stableSince > 850L) {
            autoCaptureTriggered = true
            mainExecutor.execute { captureInternal() }
        }
    }

    private fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true,
        )
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    fun close() {
        bound = false
        analysis?.clearAnalyzer()
        analysis = null
        provider?.unbindAll()
        provider = null
        imageCapture = null
        camera = null
        executor.shutdownNow()
    }
}