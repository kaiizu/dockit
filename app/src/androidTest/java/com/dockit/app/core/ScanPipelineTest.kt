package com.dockit.app.core

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.dockit.app.core.scan.DocumentDetector
import com.dockit.app.core.scan.ScanExporter
import com.dockit.app.core.scan.ScanFilter
import com.dockit.app.core.scan.ScanPage
import com.dockit.app.core.scan.ScanProcessor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipFile

/**
 * Pruebas del pipeline del escáner con una foto realista de una hoja suelta:
 * detección de esquinas, recorte de perspectiva, filtros y exportación.
 */
@RunWith(AndroidJUnit4::class)
class ScanPipelineTest {

    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val testContext = InstrumentationRegistry.getInstrumentation().context
    private lateinit var temp: TempFiles
    private lateinit var store: FileStore
    private lateinit var processor: ScanProcessor
    private var detector: DocumentDetector? = null
    private val cleanUp = mutableListOf<Uri>()

    @Before
    fun setUp() {
        PDFBoxResourceLoader.init(target)
        runCatching { org.opencv.android.OpenCVLoader.initLocal() }
        temp = TempFiles(target)
        store = FileStore(target)
        processor = ScanProcessor()
    }

    @After
    fun tearDown() {
        detector?.close()
        cleanUp.forEach { uri -> runCatching { target.contentResolver.delete(uri, null, null) } }
    }

    private fun photo(): Bitmap {
        testContext.assets.open("hoja_contrato.jpg").use { input ->
            return BitmapFactory.decodeStream(input)
                ?: error("No se pudo leer hoja_contrato.jpg")
        }
    }

    private fun detect(bitmap: Bitmap): com.dockit.app.core.scan.Quad {
        val local = DocumentDetector(target).also { detector = it }
        val quad = local.detect(bitmap)
        assertNotNull("El detector debe encontrar la hoja", quad)
        return quad!!
    }

    @Test
    fun detectorFindsPageCorners() {
        val bitmap = photo()
        try {
            val quad = detect(bitmap)
            println("QUAD=" + quad.points.joinToString { "(%.3f, %.3f)".format(it.x, it.y) })
            assertTrue("El área debe cubrir la hoja", quad.area() > 0.25f)
            // Esquinas reales de la hoja en la foto sintética.
            val expected = listOf(
                0.174f to 0.130f,
                0.844f to 0.109f,
                0.889f to 0.878f,
                0.208f to 0.901f,
            )
            quad.points.forEachIndexed { index, point ->
                val (x, y) = expected[index]
                val error = kotlin.math.sqrt((point.x - x) * (point.x - x) + (point.y - y) * (point.y - y))
                assertTrue("Esquina $index desviada $error: (${point.x}, ${point.y})", error < 0.12f)
            }
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun cropStraightensPageAndFiltersWork() {
        val bitmap = photo()
        try {
            val quad = detect(bitmap)
            val cropped = processor.cropPerspective(bitmap, quad)
            try {
                val ratio = cropped.width.toFloat() / cropped.height
                println("CROP=${cropped.width}x${cropped.height} ratio=$ratio")
                assertTrue("El recorte debe ser una hoja vertical", ratio in 0.55f..0.85f)
                assertTrue("El recorte debe conservar resolución", cropped.width >= 700)

                val gray = processor.enhance(cropped, ScanFilter.Gray)
                try {
                    val pixels = IntArray(gray.width * gray.height)
                    gray.getPixels(pixels, 0, gray.width, 0, 0, gray.width, gray.height)
                    val deviation = contrast(pixels)
                    println("GRAY_CONTRAST=$deviation")
                    assertTrue("El gris debe tener contraste: $deviation", deviation > 35.0)
                } finally {
                    gray.recycle()
                }

                val bw = processor.enhance(cropped, ScanFilter.Bw)
                try {
                    val pixels = IntArray(bw.width * bw.height)
                    bw.getPixels(pixels, 0, bw.width, 0, 0, bw.width, bw.height)
                    var extremes = 0
                    var dark = 0
                    for (pixel in pixels) {
                        val value = Color.red(pixel)
                        if (value < 40 || value > 215) extremes++
                        if (value < 128) dark++
                    }
                    val ratioExtremes = extremes.toFloat() / pixels.size
                    val ratioDark = dark.toFloat() / pixels.size
                    println("BW extremes=$ratioExtremes dark=$ratioDark")
                    assertTrue("B&N debe quedar casi binario: $ratioExtremes", ratioExtremes > 0.9f)
                    assertTrue("B&N debe conservar texto: dark=$ratioDark", ratioDark in 0.005f..0.40f)
                    val out = File(target.cacheDir, "bw_result.jpg")
                    processor.saveJpeg(bw, out, 92)
                } finally {
                    bw.recycle()
                }
            } finally {
                cropped.recycle()
            }
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun autoFilterFlattensShadows() {
        val bitmap: Bitmap
        testContext.assets.open("hoja_sombra.jpg").use { input ->
            bitmap = BitmapFactory.decodeStream(input) ?: error("No se pudo leer hoja_sombra.jpg")
        }
        val enhanced = processor.enhance(bitmap, ScanFilter.Auto)
        try {
            val pixels = IntArray(enhanced.width * enhanced.height)
            enhanced.getPixels(pixels, 0, enhanced.width, 0, 0, enhanced.width, enhanced.height)
            val shadow = medianLuma(pixels, enhanced.width, enhanced.height, 0.68f, 0.82f, 0.50f, 0.60f)
            val lit = medianLuma(pixels, enhanced.width, enhanced.height, 0.25f, 0.40f, 0.50f, 0.60f)
            println("SHADOW=$shadow LIT=$lit")
            assertTrue("La sombra debe quedar blanca: $shadow", shadow > 225.0)
            assertTrue("La diferencia debe ser pequeña: $shadow vs $lit", kotlin.math.abs(shadow - lit) < 18.0)
            val sorted = pixels.map { Color.red(it) }.sorted()
            val p1 = sorted[sorted.size / 100]
            val p95 = sorted[sorted.size * 19 / 20]
            println("P1=$p1 P95=$p95")
            assertTrue("El texto debe conservar contraste: p1=$p1 p95=$p95", p1 < 120 && p95 > 225)
            val out = File(target.cacheDir, "auto_shadow_result.jpg")
            processor.saveJpeg(enhanced, out, 92)
        } finally {
            enhanced.recycle()
            bitmap.recycle()
        }
    }

    @Test
    fun pdfExportProducesValidA4Page() = runBlocking {
        val bitmap = photo()
        val page: ScanPage
        try {
            val quad = detect(bitmap)
            val cropped = processor.cropPerspective(bitmap, quad)
            val raw = temp.newFile(".jpg")
            val preview = temp.newFile(".jpg")
            processor.saveJpeg(cropped, raw, 94)
            processor.saveJpeg(cropped, preview, 90)
            page = ScanPage(1L, raw, preview, cropped.width, cropped.height)
            cropped.recycle()
        } finally {
            bitmap.recycle()
        }

        val exporter = ScanExporter(temp, store, processor)
        val result = exporter.savePdf(
            pages = listOf(page),
            filter = ScanFilter.Auto,
            outputName = "test_scan.pdf",
        ) { }
        cleanUp.add(result.uri)
        val file = temp.newFile(".pdf")
        target.contentResolver.openInputStream(result.uri)!!.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        PDDocument.load(file).use { document ->
            assertEquals(1, document.numberOfPages)
            val box = document.getPage(0).mediaBox
            assertEquals(595.28f, box.width, 1.5f)
            assertEquals(841.89f, box.height, 1.5f)
        }
        assertTrue("El PDF debe pesar", file.length() > 20_000)
        assertTrue(file.delete())
    }

    @Test
    fun photoExportZipsMultiplePages() = runBlocking {
        val bitmap = photo()
        val pages = mutableListOf<ScanPage>()
        try {
            val quad = detect(bitmap)
            repeat(2) { index ->
                val cropped = processor.cropPerspective(bitmap, quad)
                val raw = temp.newFile(".jpg")
                val preview = temp.newFile(".jpg")
                processor.saveJpeg(cropped, raw, 94)
                processor.saveJpeg(cropped, preview, 90)
                pages.add(ScanPage(index.toLong(), raw, preview, cropped.width, cropped.height))
                cropped.recycle()
            }
        } finally {
            bitmap.recycle()
        }

        val exporter = ScanExporter(temp, store, processor)
        val result = exporter.savePhotos(
            pages = pages,
            filter = ScanFilter.Auto,
            outputBaseName = "test_scan_fotos.jpg",
        ) { }
        cleanUp.add(result.uri)
        val file = temp.newFile(".zip")
        target.contentResolver.openInputStream(result.uri)!!.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        ZipFile(file).use { zip -> assertEquals(2, zip.size()) }
        pages.forEach { it.rawFile.delete(); it.previewFile.delete() }
        assertTrue(file.delete())
    }

    private fun medianLuma(
        pixels: IntArray,
        width: Int,
        height: Int,
        x0: Float,
        x1: Float,
        y0: Float,
        y1: Float,
    ): Double {
        val values = mutableListOf<Int>()
        val left = (width * x0).toInt()
        val right = (width * x1).toInt()
        val top = (height * y0).toInt()
        val bottom = (height * y1).toInt()
        for (y in top until bottom) {
            for (x in left until right) {
                val pixel = pixels[y * width + x]
                values.add((Color.red(pixel) * 299 + Color.green(pixel) * 587 + Color.blue(pixel) * 114) / 1000)
            }
        }
        values.sort()
        return values[values.size / 2].toDouble()
    }

    private fun contrast(pixels: IntArray): Double {
        var sum = 0.0
        var sumSq = 0.0
        for (pixel in pixels) {
            val value = Color.red(pixel).toDouble()
            sum += value
            sumSq += value * value
        }
        val mean = sum / pixels.size
        return kotlin.math.sqrt(sumSq / pixels.size - mean * mean)
    }
}
