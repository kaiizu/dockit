package com.dockit.app.core.scan

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.tensorflow.lite.Interpreter
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max

/**
 * Detección de las cuatro esquinas del documento.
 *
 * Primero usa DocAligner lcnet100 (TFLite, Apache-2.0), un modelo ligero de
 * regresión de heatmaps entrenado para documentos. Si el modelo no está
 * disponible o no ve un cuadrilátero válido, cae a una detección clásica con
 * OpenCV (Canny + contornos) para no dejar al usuario sin recorte.
 */
class DocumentDetector(private val context: Context) : Closeable {

    private var interpreter: Interpreter? = null
    private var loadFailed = false
    private var closed = false
    private val inputBuffer: ByteBuffer = ByteBuffer
        .allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3)
        .order(ByteOrder.nativeOrder())
    private val outputBuffer: ByteBuffer = ByteBuffer
        .allocateDirect(4 * HEATMAP_SIZE * HEATMAP_SIZE * 4)
        .order(ByteOrder.nativeOrder())

    private var lastDebugAt = 0L

    @Synchronized
    fun detect(bitmap: Bitmap): Quad? {
        if (closed) return null
        val started = android.os.SystemClock.elapsedRealtime()
        val modelQuad = runCatching { detectWithModel(bitmap) }.getOrNull()
        if (modelQuad != null && modelQuad.isUsable()) {
            logDebug(started, bitmap, "model", modelQuad)
            return modelQuad
        }
        val fallback = runCatching { detectWithOpenCv(bitmap) }.getOrNull()
        logDebug(started, bitmap, if (fallback != null) "opencv" else "none", fallback)
        return fallback
    }

    private fun logDebug(started: Long, bitmap: Bitmap, source: String, quad: Quad?) {
        if (!DEBUG_LOGGING) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastDebugAt < 800L) return
        lastDebugAt = now
        val corners = quad?.points?.joinToString(" ") {
            "(%.3f,%.3f)".format(it.x, it.y)
        } ?: "-"
        Log.i(
            TAG,
            "detect ${bitmap.width}x${bitmap.height} ${now - started}ms src=$source quad=$corners",
        )
    }

    private fun detectWithModel(bitmap: Bitmap): Quad? {
        val localInterpreter = ensureInterpreter() ?: return null
        val scaled = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true)
        try {
            val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
            scaled.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
            val floats = inputBuffer.asFloatBuffer()
            inputBuffer.rewind()
            floats.rewind()
            for (pixel in pixels) {
                floats.put(((pixel shr 16) and 0xFF) / 255f)
                floats.put(((pixel shr 8) and 0xFF) / 255f)
                floats.put((pixel and 0xFF) / 255f)
            }
            inputBuffer.rewind()
            outputBuffer.rewind()

            localInterpreter.run(inputBuffer, outputBuffer)

            outputBuffer.rewind()
            val output = FloatArray(HEATMAP_SIZE * HEATMAP_SIZE * 4)
            outputBuffer.asFloatBuffer().get(output)

            val corners = FloatArray(8)
            val channelMax = FloatArray(4)
            for (channel in 0 until 4) {
                var weight = 0f
                var sumX = 0f
                var sumY = 0f
                var peak = 0f
                for (y in 0 until HEATMAP_SIZE) {
                    val row = y * HEATMAP_SIZE * 4
                    for (x in 0 until HEATMAP_SIZE) {
                        val value = output[row + x * 4 + channel]
                        if (value > peak) peak = value
                        if (value < HEATMAP_THRESHOLD) continue
                        weight += value
                        sumX += x * value
                        sumY += y * value
                    }
                }
                channelMax[channel] = peak
                if (weight < 1e-4f) {
                    if (DEBUG_LOGGING) {
                        Log.i(TAG, "model ch=$channel dead peak=$peak")
                    }
                    return null
                }
                corners[channel * 2] = (sumX / weight) / HEATMAP_SIZE
                corners[channel * 2 + 1] = (sumY / weight) / HEATMAP_SIZE
            }
            if (DEBUG_LOGGING) {
                Log.i(
                    TAG,
                    "model peaks=${channelMax.joinToString(",")} corners=${corners.joinToString(",") { "%.3f".format(it) }}",
                )
            }

            val quad = Quad(
                tl = NormPoint(corners[0], corners[1]),
                tr = NormPoint(corners[2], corners[3]),
                br = NormPoint(corners[4], corners[5]),
                bl = NormPoint(corners[6], corners[7]),
            )
            if (quad.isUsable()) return quad
            return Quad.ordered(quad.points)
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }

    private fun ensureInterpreter(): Interpreter? {
        interpreter?.let { return it }
        if (loadFailed) return null
        return try {
            val bytes = context.assets.open(MODEL_ASSET).use { it.readBytes() }
            val modelBuffer = ByteBuffer.allocateDirect(bytes.size)
                .order(ByteOrder.nativeOrder())
                .put(bytes)
                .apply { rewind() }
            val options = Interpreter.Options()
                .setNumThreads(2)
                .setUseXNNPACK(true)
            Interpreter(modelBuffer, options).also {
                interpreter = it
                val input = it.getInputTensor(0)
                val output = it.getOutputTensor(0)
                Log.i(
                    TAG,
                    "DocAligner cargado (${bytes.size} bytes) in=${input.shape().contentToString()}/${input.dataType()} out=${output.shape().contentToString()}/${output.dataType()}",
                )
            }
        } catch (t: Throwable) {
            loadFailed = true
            Log.e(TAG, "No se pudo cargar DocAligner", t)
            null
        }
    }

    private fun detectWithOpenCv(bitmap: Bitmap): Quad? {
        val source = Mat()
        val resized = Mat()
        val gray = Mat()
        val blurred = Mat()
        val edges = Mat()
        val hierarchy = Mat()
        val contours = mutableListOf<MatOfPoint>()
        try {
            Utils.bitmapToMat(bitmap, source)
            val scale = 480f / max(bitmap.width, bitmap.height).coerceAtLeast(1)
            if (scale < 1f) {
                Imgproc.resize(
                    source,
                    resized,
                    Size((bitmap.width * scale).toDouble(), (bitmap.height * scale).toDouble()),
                )
            } else {
                source.copyTo(resized)
            }
            Imgproc.cvtColor(resized, gray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.GaussianBlur(gray, blurred, Size(5.0, 5.0), 0.0)
            Imgproc.Canny(blurred, edges, 55.0, 170.0)
            val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
            try {
                Imgproc.dilate(edges, edges, kernel)
            } finally {
                kernel.release()
            }
            Imgproc.findContours(
                edges,
                contours,
                hierarchy,
                Imgproc.RETR_EXTERNAL,
                Imgproc.CHAIN_APPROX_SIMPLE,
            )
            val totalArea = resized.rows().toDouble() * resized.cols()
            val candidates = contours.sortedByDescending { Imgproc.contourArea(it) }
            for (contour in candidates) {
                if (Imgproc.contourArea(contour) < totalArea * 0.05) continue
                val approx = MatOfPoint2f(*contour.toArray())
                val curve = MatOfPoint2f()
                try {
                    val perimeter = Imgproc.arcLength(approx, true)
                    Imgproc.approxPolyDP(approx, curve, perimeter * 0.02, true)
                    if (curve.total() != 4L) continue
                    val curvePoints = curve.toArray()
                    val convex = MatOfPoint(*curvePoints)
                    try {
                        if (!Imgproc.isContourConvex(convex)) continue
                    } finally {
                        convex.release()
                    }
                    val pts = curvePoints.map {
                        NormPoint(
                            (it.x / resized.cols()).toFloat(),
                            (it.y / resized.rows()).toFloat(),
                        )
                    }
                    val quad = Quad.ordered(pts)
                    if (quad != null && quad.isUsable()) return quad
                } finally {
                    approx.release()
                    curve.release()
                }
            }
            return null
        } finally {
            contours.forEach { it.release() }
            hierarchy.release()
            edges.release()
            blurred.release()
            gray.release()
            resized.release()
            source.release()
        }
    }

    @Synchronized
    override fun close() {
        closed = true
        interpreter?.close()
        interpreter = null
    }

    private companion object {
        const val TAG = "DocumentDetector"
        const val MODEL_ASSET = "docaligner_lcnet100.tflite"
        const val INPUT_SIZE = 256
        const val HEATMAP_SIZE = 128
        const val HEATMAP_THRESHOLD = 0.2f
        const val DEBUG_LOGGING = false
    }
}
