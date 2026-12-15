package com.HrshD1eux.DocLite

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.HrshD1eux.DocLite.models.AnnotationType
import com.HrshD1eux.DocLite.models.DrawingPoint
import com.HrshD1eux.DocLite.models.PdfAnnotation
import com.HrshD1eux.DocLite.office.pdf.PdfEngine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfiumDeviceInstrumentedTest {

    private lateinit var context: Context
    private lateinit var pdfEngine: PdfEngine
    private lateinit var samplePdfFile: File

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        pdfEngine = PdfEngine(context)
        samplePdfFile = File(context.cacheDir, "device_pdfium_verify.pdf")
        if (samplePdfFile.exists()) samplePdfFile.delete()

        // Generate a crisp 2-page PDF with vector text via Android PdfDocument
        val doc = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 24f
        }
        for (p in 1..2) {
            val info = PdfDocument.PageInfo.Builder(595, 842, p).create()
            val page = doc.startPage(info)
            page.canvas.drawColor(Color.WHITE)
            page.canvas.drawText("DocLite PDFium Native Page $p", 60f, 120f, paint)
            page.canvas.drawText("Vector selection verification line", 60f, 180f, paint)
            doc.finishPage(page)
        }
        samplePdfFile.outputStream().use { doc.writeTo(it) }
        doc.close()
    }

    @After
    fun tearDown() {
        pdfEngine.close()
        if (samplePdfFile.exists()) samplePdfFile.delete()
    }

    @Test
    fun verifyNativePdfiumRenderTilingTextSelectionAndExportOnDevice() = runBlocking {
        val uri = Uri.fromFile(samplePdfFile)
        val pageCount = pdfEngine.openPdf(uri)
        assertEquals(2, pageCount)

        // 1. Base page render
        val baseBitmap = pdfEngine.renderPage(0, targetWidthPx = 1080)
        assertNotNull("Base bitmap must render on Android PDFium", baseBitmap)
        assertEquals(1080, baseBitmap!!.width)
        assertTrue(bitmapHasDarkPixels(baseBitmap))

        // 2. Cropped deep-zoom vector tile render via PDFium region rendering
        val tile = pdfEngine.renderPageRegion(
            pageIndex = 0,
            leftRatio = 0.05f,
            topRatio = 0.08f,
            rightRatio = 0.65f,
            bottomRatio = 0.30f,
            fullPageTargetWidthPx = 4800
        )
        assertNotNull("PDFium cropped region tile must render on device", tile)
        assertTrue("Tile width must be crisp high resolution", tile!!.bitmap.width >= 800)
        assertTrue("Tile must contain rendered text pixels", bitmapHasDarkPixels(tile.bitmap))

        // 2b. Ultra-deep 2000% (20x) zoom vector crop via PDFium region rendering
        val deepTile = pdfEngine.renderPageRegion(
            pageIndex = 0,
            leftRatio = 0.095f,
            topRatio = 0.115f,
            rightRatio = 0.155f,
            bottomRatio = 0.175f,
            fullPageTargetWidthPx = 24_000
        )
        assertNotNull("2000% zoom PDFium region tile must render on device", deepTile)
        assertTrue("Effective width must sustain 20x zoom (${deepTile!!.effectiveWidthPx})", deepTile.effectiveWidthPx >= 22_000)
        assertTrue("20x tile width must stay crisp (${deepTile.bitmap.width})", deepTile.bitmap.width >= 1000)
        assertTrue("20x tile crop over text must contain dark ink pixels", bitmapHasDarkPixels(deepTile.bitmap))

        // 3. Text extraction & search via PdfTextPage
        val extracted = pdfEngine.getPageText(0)
        assertTrue("Extracted text mismatch: $extracted", extracted.contains("DocLite PDFium Native Page 1"))
        val hits = pdfEngine.searchInPdf("verification")
        assertEquals(2, hits.size)

        // 4. Native character-level inline text selection via PDFium coordinates
        // Text starts at (60/595 ~= 0.10, 120/842 ~= 0.14)
        var startSel = pdfEngine.startTextSelectionAtNormPos(0, 0.16f, 0.14f)
        if (startSel == null) {
            startSel = pdfEngine.startTextSelectionAtNormPos(0, 0.22f, 0.14f)
        }
        assertNotNull("PDFium must locate character at normalized coordinates", startSel)
        assertTrue("Selected word must be non-blank", startSel!!.selectedText.isNotBlank())
        assertTrue("Selection must return normalized bounding rects", startSel.rects.isNotEmpty())

        val expandedSel = pdfEngine.updateTextSelectionToNormPos(
            pageIndex = 0,
            anchorCharIndex = startSel.anchorCharIndex,
            normX = 0.55f,
            normY = 0.14f
        )
        assertNotNull("Expanded PDFium selection must succeed", expandedSel)
        assertTrue(expandedSel!!.selectedText.length >= startSel.selectedText.length)

        // 5. Annotated PDF export + reopen with PDFium
        val annotations = listOf(
            PdfAnnotation(
                fileUri = uri.toString(),
                pageIndex = 0,
                type = AnnotationType.HIGHLIGHT,
                colorHex = "#FFEB3B",
                boundsLeftRatio = expandedSel.rects.first().leftRatio,
                boundsTopRatio = expandedSel.rects.first().topRatio,
                boundsWidthRatio = (expandedSel.rects.first().rightRatio - expandedSel.rects.first().leftRatio).coerceAtLeast(0.05f),
                boundsHeightRatio = (expandedSel.rects.first().bottomRatio - expandedSel.rects.first().topRatio).coerceAtLeast(0.02f)
            ),
            PdfAnnotation(
                fileUri = uri.toString(),
                pageIndex = 0,
                type = AnnotationType.UNDERLINE,
                colorHex = "#1A73E8",
                boundsLeftRatio = 0.10f,
                boundsTopRatio = 0.20f,
                boundsWidthRatio = 0.45f,
                boundsHeightRatio = 0.02f
            ),
            PdfAnnotation(
                fileUri = uri.toString(),
                pageIndex = 0,
                type = AnnotationType.FREE_DRAW,
                colorHex = "#F44336",
                points = listOf(DrawingPoint(0.1f, 0.3f), DrawingPoint(0.5f, 0.35f))
            )
        )

        val exportedUri = pdfEngine.exportAnnotatedPdf(uri, annotations)
        val verifyEngine = PdfEngine(context)
        try {
            val exportedPages = verifyEngine.openPdf(exportedUri)
            assertEquals(2, exportedPages)
            val reRendered = verifyEngine.renderPage(0, 1080)
            assertNotNull(reRendered)
        } finally {
            verifyEngine.close()
            exportedUri.path?.let { File(it).delete() }
        }
    }

    private fun bitmapHasDarkPixels(bitmap: Bitmap): Boolean {
        val stepX = (bitmap.width / 40).coerceAtLeast(1)
        val stepY = (bitmap.height / 40).coerceAtLeast(1)
        for (y in 0 until bitmap.height step stepY) {
            for (x in 0 until bitmap.width step stepX) {
                val px = bitmap.getPixel(x, y)
                if (Color.red(px) < 200 || Color.green(px) < 200 || Color.blue(px) < 200) {
                    return true
                }
            }
        }
        return false
    }
}
