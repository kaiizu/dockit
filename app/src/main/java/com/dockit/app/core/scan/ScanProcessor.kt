package com.dockit.app.core.scan

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.dockit.app.core.ToolException
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfFloat
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

class ScanProcessor {

    fun cropPerspective(source: Bitmap, quad: Quad, maxSide: Int = 2600): Bitmap {
        val src = Mat()
        val output = Mat()
        val sourcePoints = MatOfPoint2f()
        val targetPoints = MatOfPoint2f()
        var transform: Mat? = null
        try {
            Utils.bitmapToMat(source, src)
            val width = source.width.toFloat()
            val height = source.height.toFloat()
            val points = quad.points.map {
                Point(
                    (it.x.coerceIn(0f, 1f) * width).toDouble(),
                    (it.y.coerceIn(0f, 1f) * height).toDouble(),
                )
            }
            val topWidth = distance(points[0], points[1])
            val bottomWidth = distance(points[3], points[2])
            val leftHeight = distance(points[0], points[3])
            val rightHeight = distance(points[1], points[2])
            var outWidth = max(topWidth, bottomWidth).roundToInt().coerceAtLeast(32)
            var outHeight = max(leftHeight, rightHeight).roundToInt().coerceAtLeast(32)
            val scale = min(1f, maxSide.toFloat() / max(outWidth, outHeight).toFloat())
            outWidth = (outWidth * scale).roundToInt().coerceAtLeast(32)
            outHeight = (outHeight * scale).roundToInt().coerceAtLeast(32)

            sourcePoints.fromArray(*points.toTypedArray())
            targetPoints.fromArray(
                Point(0.0, 0.0),
                Point(outWidth - 1.0, 0.0),
                Point(outWidth - 1.0, outHeight - 1.0),
                Point(0.0, outHeight - 1.0),
            )
            val matrix = Imgproc.getPerspectiveTransform(sourcePoints, targetPoints)
            transform = matrix
            Imgproc.warpPerspective(
                src,
                output,
                matrix,
                Size(outWidth.toDouble(), outHeight.toDouble()),
                Imgproc.INTER_CUBIC,
            )
            val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(output, bitmap)
            return bitmap
        } catch (t: Throwable) {
            throw ToolException("No pudimos recortar el documento.")
        } finally {
            sourcePoints.release()
            targetPoints.release()
            transform?.release()
            output.release()
            src.release()
        }
    }

    /**
     * Escáner "Magic Color" en miniatura:
     * 1. Estima la iluminación del papel y la divide (sombras y luz desigual).
     * 2. Aplica una ganancia única sobre RGB para no torcer los colores.
     * 3. Neutraliza el color del papel (balance de blancos).
     * 4. Curva de tonos: papel blanco, tinta oscura.
     * 5. Saturación ligera, limpieza de grano y máscara de enfoque.
     */
    fun enhance(source: Bitmap, filter: ScanFilter): Bitmap {
        if (filter == ScanFilter.Color) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }
        val src = Mat()
        val gray = Mat()
        val grayF = Mat()
        val rgba = Mat()
        var rgb: Mat? = null
        try {
            Utils.bitmapToMat(source, src)
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGBA2GRAY)
            gray.convertTo(grayF, CvType.CV_32F)
            val gain = illuminationGain(grayF)
            try {
                when (filter) {
                    ScanFilter.Auto -> {
                        rgb = Mat()
                        Imgproc.cvtColor(src, rgb, Imgproc.COLOR_RGBA2RGB)
                        val wb = whiteBalance(rgb, gray)
                        applyColorGain(rgb, gain, wb)
                        applyTone(rgb)
                        applySaturation(rgb, 1.05)
                        Imgproc.medianBlur(rgb, rgb, 3)
                        unsharp(rgb)
                        Imgproc.cvtColor(rgb, rgba, Imgproc.COLOR_RGB2RGBA)
                    }
                    ScanFilter.Gray -> {
                        val gray8 = grayFromGain(grayF, gain)
                        try {
                            applyTone(gray8)
                            Imgproc.medianBlur(gray8, gray8, 3)
                            unsharp(gray8)
                            Imgproc.cvtColor(gray8, rgba, Imgproc.COLOR_GRAY2RGBA)
                        } finally {
                            gray8.release()
                        }
                    }
                    ScanFilter.Bw -> {
                        val flat = Mat()
                        val binary = Mat()
                        try {
                            Core.multiply(grayF, gain, flat)
                            sauvola(flat, binary)
                            Imgproc.cvtColor(binary, rgba, Imgproc.COLOR_GRAY2RGBA)
                        } finally {
                            flat.release()
                            binary.release()
                        }
                    }
                    ScanFilter.Color -> Unit
                }
            } finally {
                gain.release()
            }
            val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(rgba, result)
            return result
        } catch (t: Throwable) {
            throw ToolException("No pudimos mejorar la imagen.")
        } finally {
            rgb?.release()
            grayF.release()
            gray.release()
            rgba.release()
            src.release()
        }
    }

    /**
     * Ganancia por píxel que lleva el papel a ~248. Primero un cierre
     * morfológico a 1/8 (elimina el texto y conserva la iluminación) y luego
     * una segunda pasada suave que quita el gradiente que queda en el borde
     * de las sombras.
     */
    private fun illuminationGain(grayF: Mat): Mat {
        val background = paperBackground(grayF)
        val flat = Mat()
        Core.divide(grayF, background, flat, 246.0)
        val residual = residualBackground(flat)
        flat.release()

        val gain = Mat()
        val second = Mat()
        val c246 = Mat(grayF.size(), CvType.CV_32F, Scalar(246.0))
        val c248 = Mat(grayF.size(), CvType.CV_32F, Scalar(248.0))
        try {
            Core.divide(c246, background, gain)
            Core.divide(c248, residual, second)
            Core.multiply(gain, second, gain)
            val minGain = Mat(grayF.size(), CvType.CV_32F, Scalar(0.5))
            val maxGain = Mat(grayF.size(), CvType.CV_32F, Scalar(6.0))
            try {
                Core.max(gain, minGain, gain)
                Core.min(gain, maxGain, gain)
            } finally {
                minGain.release()
                maxGain.release()
            }
            return gain
        } finally {
            c246.release()
            c248.release()
            second.release()
            background.release()
            residual.release()
        }
    }

    private fun paperBackground(grayF: Mat): Mat {
        val small = Mat()
        val background = Mat()
        try {
            Imgproc.resize(
                grayF,
                small,
                Size(max(1.0, grayF.cols() / 8.0), max(1.0, grayF.rows() / 8.0)),
                0.0,
                0.0,
                Imgproc.INTER_AREA,
            )
            var k = (min(small.cols(), small.rows()) / 6).coerceIn(7, 61)
            if (k % 2 == 0) k += 1
            val rect = Imgproc.getStructuringElement(
                Imgproc.MORPH_RECT,
                Size(k.toDouble(), k.toDouble()),
            )
            try {
                Imgproc.dilate(small, small, rect)
                Imgproc.erode(small, small, rect)
            } finally {
                rect.release()
            }
            Imgproc.GaussianBlur(small, small, Size(0.0, 0.0), max(2.0, k / 5.0))
            Imgproc.resize(small, background, grayF.size(), 0.0, 0.0, Imgproc.INTER_LINEAR)
        } finally {
            small.release()
        }
        return background
    }

    private fun residualBackground(flat: Mat): Mat {
        val small = Mat()
        val background = Mat()
        try {
            Imgproc.resize(
                flat,
                small,
                Size(max(1.0, flat.cols() / 4.0), max(1.0, flat.rows() / 4.0)),
                0.0,
                0.0,
                Imgproc.INTER_AREA,
            )
            val sigmaFull = max(8.0, min(flat.cols(), flat.rows()) * 0.007)
            Imgproc.GaussianBlur(small, small, Size(0.0, 0.0), sigmaFull / 4.0)
            Imgproc.resize(small, background, flat.size(), 0.0, 0.0, Imgproc.INTER_LINEAR)
        } finally {
            small.release()
        }
        return background
    }

    /**
     * Balance de blancos usando el color del papel (percentil 80 de brillo).
     * Se calcula sobre la foto original, antes de la ganancia, para no perder
     * información cuando algún canal se satura.
     */
    private fun whiteBalance(rgb: Mat, gray: Mat): DoubleArray {
        val threshold = brightThreshold(gray)
        val mask = Mat()
        try {
            Core.compare(gray, Scalar(threshold.toDouble()), mask, Core.CMP_GT)
            if (Core.countNonZero(mask) < 200) return doubleArrayOf(1.0, 1.0, 1.0)
            val means = Core.mean(rgb, mask).`val`
            if (means[0] < 1.0 || means[1] < 1.0 || means[2] < 1.0) {
                return doubleArrayOf(1.0, 1.0, 1.0)
            }
            val target = (means[0] + means[1] + means[2]) / 3.0
            return doubleArrayOf(
                (target / means[0]).coerceIn(0.82, 1.22),
                (target / means[1]).coerceIn(0.82, 1.22),
                (target / means[2]).coerceIn(0.82, 1.22),
            )
        } finally {
            mask.release()
        }
    }

    private fun brightThreshold(gray: Mat): Int {
        val hist = Mat()
        var threshold = 180
        try {
            Imgproc.calcHist(
                listOf(gray),
                MatOfInt(0),
                Mat(),
                hist,
                MatOfInt(256),
                MatOfFloat(0f, 256f),
            )
            val total = gray.rows().toDouble() * gray.cols()
            var accumulated = 0.0
            for (i in 0 until 256) {
                accumulated += hist.get(i, 0)[0]
                if (accumulated >= total * 0.8) {
                    threshold = i
                    break
                }
            }
        } finally {
            hist.release()
        }
        return threshold
    }

    private fun applyColorGain(rgb: Mat, gain: Mat, wb: DoubleArray) {
        val channels = mutableListOf<Mat>()
        val work = Mat()
        try {
            Core.split(rgb, channels)
            for (index in channels.indices) {
                channels[index].convertTo(work, CvType.CV_32F)
                Core.multiply(work, gain, work)
                work.convertTo(work, -1, wb[index], 0.0)
                work.convertTo(channels[index], CvType.CV_8U)
            }
            Core.merge(channels, rgb)
        } finally {
            work.release()
            channels.forEach { it.release() }
        }
    }

    private fun grayFromGain(grayF: Mat, gain: Mat): Mat {
        val flat = Mat()
        try {
            Core.multiply(grayF, gain, flat)
            val gray8 = Mat()
            flat.convertTo(gray8, CvType.CV_8U)
            return gray8
        } finally {
            flat.release()
        }
    }

    private fun applyTone(mat: Mat) {
        val lutValues = ByteArray(256)
        for (i in 0 until 256) {
            val normalized = ((i / 255.0 - TONE_BLACK) / (TONE_WHITE - TONE_BLACK))
                .coerceIn(0.0, 1.0)
            lutValues[i] = (Math.pow(normalized, TONE_GAMMA) * 255.0).roundToInt().toByte()
        }
        val lut = Mat(1, 256, CvType.CV_8U)
        try {
            lut.put(0, 0, lutValues)
            Core.LUT(mat, lut, mat)
        } finally {
            lut.release()
        }
    }

    private fun applySaturation(rgb: Mat, factor: Double) {
        val hsv = Mat()
        val channels = mutableListOf<Mat>()
        try {
            Imgproc.cvtColor(rgb, hsv, Imgproc.COLOR_RGB2HSV)
            Core.split(hsv, channels)
            channels[1].convertTo(channels[1], -1, factor, 0.0)
            Core.merge(channels, hsv)
            Imgproc.cvtColor(hsv, rgb, Imgproc.COLOR_HSV2RGB)
        } finally {
            hsv.release()
            channels.forEach { it.release() }
        }
    }

    private fun unsharp(mat: Mat) {
        val blurred = Mat()
        try {
            Imgproc.GaussianBlur(mat, blurred, Size(0.0, 0.0), 1.0)
            Core.addWeighted(mat, 1.25, blurred, -0.25, 0.0, mat)
        } finally {
            blurred.release()
        }
    }

    /**
     * Binarización Sauvola: umbral local a partir de la media y la desviación
     * estándar de la ventana. Conserva texto fino incluso con luz desigual.
     */
    private fun sauvola(flat: Mat, output: Mat) {
        var window = (min(flat.cols(), flat.rows()) / 40).coerceIn(15, 61)
        if (window % 2 == 0) window += 1
        val mean = Mat()
        val squared = Mat()
        val meanSquared = Mat()
        val meanOfMean = Mat()
        val variance = Mat()
        val deviation = Mat()
        val bracket = Mat()
        val threshold = Mat()
        val zeros = Mat.zeros(flat.size(), CvType.CV_32F)
        try {
            Imgproc.blur(flat, mean, Size(window.toDouble(), window.toDouble()))
            Core.multiply(flat, flat, squared)
            Imgproc.blur(squared, meanSquared, Size(window.toDouble(), window.toDouble()))
            Core.multiply(mean, mean, meanOfMean)
            Core.subtract(meanSquared, meanOfMean, variance)
            Core.max(variance, zeros, variance)
            Core.sqrt(variance, deviation)
            deviation.convertTo(bracket, -1, 1.0 / 128.0, -1.0)
            bracket.convertTo(bracket, -1, SAUVOLA_K, 0.0)
            bracket.convertTo(bracket, -1, 1.0, 1.0)
            Core.multiply(mean, bracket, threshold)
            Core.compare(flat, threshold, output, Core.CMP_GT)
            Imgproc.medianBlur(output, output, 3)
        } finally {
            zeros.release()
            threshold.release()
            bracket.release()
            deviation.release()
            variance.release()
            meanOfMean.release()
            meanSquared.release()
            squared.release()
            mean.release()
        }
    }

    fun saveJpeg(bitmap: Bitmap, file: File, quality: Int = 92) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                throw ToolException("No pudimos guardar la imagen.")
            }
        }
    }

    fun loadBitmap(file: File): Bitmap {
        return BitmapFactory.decodeFile(file.absolutePath)
            ?: throw ToolException("No pudimos leer una página escaneada.")
    }

    /** Carga reducida para miniaturas de filtro; no toca el archivo original. */
    fun loadScaledBitmap(file: File, maxSide: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw ToolException("No pudimos leer una página escaneada.")
        }
        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, options)
            ?: throw ToolException("No pudimos leer una página escaneada.")
        val largest = max(decoded.width, decoded.height)
        if (largest <= maxSide) return decoded
        val scale = maxSide.toFloat() / largest
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).roundToInt().coerceAtLeast(1),
            (decoded.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun distance(a: Point, b: Point): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return sqrt((dx * dx + dy * dy).toFloat())
    }

    private companion object {
        const val TONE_BLACK = 0.21
        const val TONE_WHITE = 0.94
        const val TONE_GAMMA = 1.68
        const val SAUVOLA_K = 0.34
    }
}
