package com.dockit.app.core

import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dockit.app.data.CompressMode
import com.dockit.app.data.SplitPart
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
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

@RunWith(AndroidJUnit4::class)
class DocumentEnginesTest {

    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val testContext = InstrumentationRegistry.getInstrumentation().context
    private lateinit var temp: TempFiles
    private lateinit var store: FileStore
    private val cleanUp = mutableListOf<Uri>()

    @Before
    fun setUp() {
        PDFBoxResourceLoader.init(target)
        temp = TempFiles(target)
        store = FileStore(target)
    }

    @After
    fun tearDown() {
        cleanUp.forEach { uri ->
            runCatching { target.contentResolver.delete(uri, null, null) }
        }
    }

    private fun assetUri(name: String): Uri {
        val dir = File(target.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "test_" + name)
        testContext.assets.open(name).use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        return FileProvider.getUriForFile(target, target.packageName + ".fileprovider", file)
    }

    private fun copyToTemp(uri: Uri, suffix: String): File {
        val file = temp.newFile(suffix)
        target.contentResolver.openInputStream(uri)!!.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        return file
    }

    private fun pageCount(file: File): Int =
        PDDocument.load(file).use { it.numberOfPages }

    private fun textOf(file: File): String =
        PDDocument.load(file).use { PDFTextStripper().getText(it) }

    @Test
    fun mergeCreatesOnePdfWithAllPages() = runBlocking {
        val result = PdfMerger(temp, store).merge(
            uris = listOf(assetUri("uno.pdf"), assetUri("dos.pdf")),
            outputName = "test_merge.pdf",
        ) { }
        cleanUp.add(result.uri)
        val file = copyToTemp(result.uri, ".pdf")
        assertEquals(5, pageCount(file))
    }

    @Test
    fun splitEveryPageCreatesZip() = runBlocking {
        val parts = (1..12).map { page ->
            SplitPart(
                label = "pagina_${page.toString().padStart(2, '0')}",
                pages = listOf(page),
            )
        }
        val result = PdfSplitter(temp, store).split(
            uri = assetUri("doce.pdf"),
            baseName = "test_split",
            parts = parts,
            zipLabel = "paginas",
        ) { }
        cleanUp.add(result.file.uri)
        val file = copyToTemp(result.file.uri, ".zip")
        ZipFile(file).use { zip ->
            assertEquals(12, zip.size())
        }
    }

    @Test
    fun extractSelectedPagesCreatesOnePdf() = runBlocking {
        val result = PdfSplitter(temp, store).split(
            uri = assetUri("doce.pdf"),
            baseName = "test_extract",
            parts = listOf(SplitPart("parte_1", listOf(1, 2, 3, 5))),
            zipLabel = "partes",
        ) { }
        cleanUp.add(result.file.uri)
        val file = copyToTemp(result.file.uri, ".pdf")
        assertEquals(4, pageCount(file))
    }

    @Test
    fun splitIntoTwoPartsCreatesZipWithEachPart() = runBlocking {
        val parts = listOf(
            SplitPart("parte_1", (1..6).toList()),
            SplitPart("parte_2", (7..12).toList()),
        )
        val result = PdfSplitter(temp, store).split(
            uri = assetUri("doce.pdf"),
            baseName = "test_parts",
            parts = parts,
            zipLabel = "partes",
        ) { }
        cleanUp.add(result.file.uri)
        val zipFile = copyToTemp(result.file.uri, ".zip")
        ZipFile(zipFile).use { zip ->
            assertEquals(2, zip.size())
            val entry = zip.getEntry("test_parts_parte_1.pdf")
            assertNotNull(entry)
            val extracted = temp.newFile(".pdf")
            zip.getInputStream(entry!!).use { input ->
                extracted.outputStream().use { output -> input.copyTo(output) }
            }
            assertEquals(6, pageCount(extracted))
            assertTrue(extracted.delete())
        }
    }

    @Test
    fun photosBecomePages() = runBlocking {
        val result = PhotoPdfBuilder(target, temp, store).create(
            uris = listOf(assetUri("foto1.jpg"), assetUri("foto2.jpg")),
            outputName = "test_photos.pdf",
        ) { }
        cleanUp.add(result.file.uri)
        val file = copyToTemp(result.file.uri, ".pdf")
        assertEquals(2, pageCount(file))
    }

    @Test
    fun wordBecomesReadablePdf() = runBlocking {
        val result = WordToPdfConverter(temp, store).convert(
            uri = assetUri("documento.docx"),
            outputName = "test_word.pdf",
        ) { }
        cleanUp.add(result.file.uri)
        val file = copyToTemp(result.file.uri, ".pdf")
        val text = textOf(file)
        assertTrue("Debe conservar el título. Texto extraído: $text", text.contains("Guía rápida"))
        assertTrue("Debe conservar la segunda página. Texto extraído: $text", text.contains("Segunda página"))
        assertTrue("Debe tener al menos dos páginas", pageCount(file) >= 2)
    }

    @Test
    fun balancedCompressionKeepsValidPdf() = runBlocking {
        val result = PdfCompressor(temp, store).compress(
            uri = assetUri("escaneado.pdf"),
            mode = CompressMode.Balanced,
            outputName = "test_compress.pdf",
        ) { }
        cleanUp.add(result.file.uri)
        val file = copyToTemp(result.file.uri, ".pdf")
        assertEquals(3, pageCount(file))
    }

    @Test
    fun maximumCompressionKeepsValidPdf() = runBlocking {
        val result = PdfCompressor(temp, store).compress(
            uri = assetUri("escaneado.pdf"),
            mode = CompressMode.Maximum,
            outputName = "test_compress_max.pdf",
        ) { }
        cleanUp.add(result.file.uri)
        val file = copyToTemp(result.file.uri, ".pdf")
        assertEquals(3, pageCount(file))
        assertTrue(file.length() > 0)
    }

    @Test
    fun encryptedPdfIsReportedFriendly() = runBlocking {
        val item = PdfInspector.inspect(target, assetUri("protegido.pdf"), temp)
        assertNotNull(item.error)
        assertEquals(0, item.pages)
    }
}
