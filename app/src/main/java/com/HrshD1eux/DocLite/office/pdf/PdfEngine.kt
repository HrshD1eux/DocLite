package com.HrshD1eux.DocLite.office.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.HrshD1eux.DocLite.core.utils.UriResolver
import com.HrshD1eux.DocLite.models.AnnotationType
import com.HrshD1eux.DocLite.models.PdfAnnotation
import com.HrshD1eux.DocLite.models.PdfNormalizedRect
import com.HrshD1eux.DocLite.models.PdfRenderedTile
import com.HrshD1eux.DocLite.models.PdfSearchResult
import com.HrshD1eux.DocLite.models.PdfTextSelection
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.legere.pdfiumandroid.PdfDocument
import io.legere.pdfiumandroid.PdfPasswordException
import io.legere.pdfiumandroid.PdfTextPage
import io.legere.pdfiumandroid.PdfiumCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

class PasswordRequiredException(message: String) : Exception(message)

class PdfEngine(private val context: Context) {

    private var pdfiumCore: PdfiumCore? = null
    private var pdfiumDoc: PdfDocument? = null
    private var parcelFileDescriptor: ParcelFileDescriptor? = null
    private var pdfiumAvailable: Boolean = probeNativePdfium()

    private var currentUri: Uri? = null
    private var currentPassword: String? = null
    private var tempSeekableFile: File? = null
    private var cachedPageCount: Int = 0
    private val aspectRatioMap = mutableMapOf<Int, Float>()
    private val pageTextCache = mutableMapOf<Int, String>()
    private val renderLock = Any()

    private fun probeNativePdfium(): Boolean {
        return try {
            val fingerprint = android.os.Build.FINGERPRINT ?: ""
            if (fingerprint.equals("robolectric", ignoreCase = true)) return false
            System.loadLibrary("pdfium")
            System.loadLibrary("pdfiumandroid")
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun openPdf(uri: Uri, password: String? = null): Int = withContext(Dispatchers.IO) {
        PDFBoxResourceLoader.init(context.applicationContext)
        synchronized(renderLock) {
            closeLocked()
            currentUri = uri
            currentPassword = password

            // Copy to a fast seekable local file so ParcelFileDescriptor + PDFium/PDFBox both work reliably
            val seekableFile = File.createTempFile("pdf_view_", ".pdf", context.cacheDir)
            try {
                UriResolver.openInputStream(context, uri)?.use { input ->
                    seekableFile.outputStream().use { out -> input.copyTo(out) }
                } ?: throw IllegalArgumentException("Could not open PDF stream.")
            } catch (e: Throwable) {
                seekableFile.delete()
                throw e
            }

            if (!seekableFile.exists() || seekableFile.length() == 0L) {
                seekableFile.delete()
                throw IllegalArgumentException("The PDF file is empty or unreadable.")
            }
            tempSeekableFile = seekableFile

            // Attempt native PDFium open first
            if (pdfiumAvailable) {
                try {
                    val pfd = ParcelFileDescriptor.open(seekableFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    parcelFileDescriptor = pfd
                    val core = PdfiumCore(context.applicationContext)
                    pdfiumCore = core
                    val doc = if (password.isNullOrEmpty()) {
                        core.newDocument(pfd)
                    } else {
                        core.newDocument(pfd, password)
                    }
                    pdfiumDoc = doc
                    cachedPageCount = doc.getPageCount()
                    if (cachedPageCount <= 0) {
                        throw IllegalArgumentException("This PDF contains zero renderable pages.")
                    }
                    return@withContext cachedPageCount
                } catch (pw: PdfPasswordException) {
                    closeLocked()
                    throw PasswordRequiredException(
                        if (password.isNullOrEmpty()) "Password required to unlock this PDF"
                        else "Invalid password. Please try again."
                    )
                } catch (err: UnsatisfiedLinkError) {
                    // Host JVM / Robolectric unit tests lack Android JNI libpdfium.so; fall back safely
                    pdfiumAvailable = false
                    cleanupPdfiumOnlyLocked()
                } catch (err: NoClassDefFoundError) {
                    pdfiumAvailable = false
                    cleanupPdfiumOnlyLocked()
                } catch (err: ExceptionInInitializerError) {
                    pdfiumAvailable = false
                    cleanupPdfiumOnlyLocked()
                } catch (t: Throwable) {
                    val msg = t.message.orEmpty()
                    if (msg.contains("password", ignoreCase = true) || msg.contains("encrypted", ignoreCase = true)) {
                        closeLocked()
                        throw PasswordRequiredException(
                            if (password.isNullOrEmpty()) "Password required to unlock this PDF"
                            else "Invalid password. Please try again."
                        )
                    }
                    cleanupPdfiumOnlyLocked()
                }
            }

            // JVM / fallback metadata validation via PDFBox
            val document = try {
                if (password.isNullOrEmpty()) {
                    PDDocument.load(seekableFile)
                } else {
                    PDDocument.load(seekableFile, password)
                }
            } catch (e: InvalidPasswordException) {
                closeLocked()
                throw PasswordRequiredException("Password required to unlock this PDF")
            }

            document.use { pdDoc ->
                if (pdDoc.isEncrypted && password.isNullOrEmpty()) {
                    closeLocked()
                    throw PasswordRequiredException("Password required to unlock this PDF")
                }
                for (i in 0 until pdDoc.numberOfPages) {
                    val mediaBox = pdDoc.getPage(i).mediaBox
                    val ratio = if (mediaBox.height > 0f) (mediaBox.width / mediaBox.height) else (1f / 1.414f)
                    aspectRatioMap[i] = ratio.coerceIn(0.4f, 2.5f)
                }
                cachedPageCount = pdDoc.numberOfPages
            }
            cachedPageCount
        }
    }

    suspend fun getPageAspectRatio(pageIndex: Int): Float = withContext(Dispatchers.IO) {
        synchronized(renderLock) {
            aspectRatioMap[pageIndex]?.let { return@withContext it }
            val doc = pdfiumDoc
            if (doc != null && pageIndex in 0 until cachedPageCount) {
                try {
                    doc.openPage(pageIndex).use { page ->
                        val w = page.getPageWidthPoint().toFloat()
                        val h = page.getPageHeightPoint().toFloat()
                        val ratio = if (w > 0f && h > 0f) (w / h).coerceIn(0.4f, 2.5f) else (1f / 1.414f)
                        aspectRatioMap[pageIndex] = ratio
                        return@withContext ratio
                    }
                } catch (_: Throwable) {}
            }
            (1f / 1.414f)
        }
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int = 1500): Bitmap? = withContext(Dispatchers.IO) {
        synchronized(renderLock) {
            if (pageIndex < 0 || pageIndex >= cachedPageCount) return@withContext null

            val doc = pdfiumDoc
            if (doc != null) {
                return@withContext try {
                    doc.openPage(pageIndex).use { page ->
                        val ptW = page.getPageWidthPoint().coerceAtLeast(1)
                        val ptH = page.getPageHeightPoint().coerceAtLeast(1)
                        val ratio = ptW.toFloat() / ptH.toFloat()
                        aspectRatioMap[pageIndex] = ratio.coerceIn(0.4f, 2.5f)

                        var reqWidth = targetWidthPx.coerceIn(320, 4200)
                        var reqHeight = (reqWidth / ratio).roundToInt().coerceAtLeast(1)
                        val maxPixels = 18_000_000L
                        if (reqWidth.toLong() * reqHeight.toLong() > maxPixels) {
                            val shrink = kotlin.math.sqrt(maxPixels.toDouble() / (reqWidth.toLong() * reqHeight.toLong()))
                            reqWidth = (reqWidth * shrink).toInt().coerceAtLeast(1)
                            reqHeight = (reqHeight * shrink).toInt().coerceAtLeast(1)
                        }

                        val bitmap = Bitmap.createBitmap(reqWidth, reqHeight, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.renderPageBitmap(
                            bitmap = bitmap,
                            startX = 0,
                            startY = 0,
                            drawSizeX = reqWidth,
                            drawSizeY = reqHeight,
                            renderAnnot = true
                        )
                        bitmap
                    }
                } catch (e: OutOfMemoryError) {
                    System.gc()
                    null
                } catch (e: Throwable) {
                    null
                }
            }

            // JVM/Robolectric fallback bitmap (PDFium unavailable on Windows host tests)
            renderFallbackBitmap(pageIndex, targetWidthPx)
        }
    }

    /**
     * Renders ONLY the requested normalized crop region [leftRatio..rightRatio] x [topRatio..bottomRatio]
     * at true vector PDFium resolution matching [fullPageTargetWidthPx], bounded by [maxTileDimPx]
     * per edge and [maxTilePixels] total pixels so 115%-2000% zoom stays sharp without OOM.
     */
    suspend fun renderPageRegion(
        pageIndex: Int,
        leftRatio: Float,
        topRatio: Float,
        rightRatio: Float,
        bottomRatio: Float,
        fullPageTargetWidthPx: Int,
        maxTileDimPx: Int = 3072,
        maxTilePixels: Long = 7_500_000L
    ): PdfRenderedTile? = withContext(Dispatchers.IO) {
        synchronized(renderLock) {
            val doc = pdfiumDoc ?: return@withContext null
            if (pageIndex < 0 || pageIndex >= cachedPageCount) return@withContext null

            val l = leftRatio.coerceIn(0f, 0.996f)
            val t = topRatio.coerceIn(0f, 0.996f)
            val r = rightRatio.coerceIn((l + 0.004f).coerceAtMost(1f), 1f)
            val b = bottomRatio.coerceIn((t + 0.004f).coerceAtMost(1f), 1f)

            return@withContext try {
                doc.openPage(pageIndex).use { page ->
                    val ptW = page.getPageWidthPoint().coerceAtLeast(1)
                    val ptH = page.getPageHeightPoint().coerceAtLeast(1)
                    val ratio = ptW.toFloat() / ptH.toFloat()

                    val clampedFullW = fullPageTargetWidthPx.coerceIn(1080, 40_000)
                    val clampedFullH = (clampedFullW / ratio).roundToInt().coerceAtLeast(1)

                    var tileW = ((r - l) * clampedFullW).roundToInt().coerceAtLeast(32)
                    var tileH = ((b - t) * clampedFullH).roundToInt().coerceAtLeast(32)

                    val maxEdge = maxOf(tileW, tileH)
                    var tileScale = if (maxEdge > maxTileDimPx) maxTileDimPx.toFloat() / maxEdge else 1f
                    val scaledPixels = (tileW * tileScale).toLong() * (tileH * tileScale).toLong()
                    if (scaledPixels > maxTilePixels && scaledPixels > 0L) {
                        tileScale *= kotlin.math.sqrt(maxTilePixels.toDouble() / scaledPixels).toFloat()
                    }
                    if (tileScale < 1f) {
                        tileW = (tileW * tileScale).roundToInt().coerceAtLeast(32)
                        tileH = (tileH * tileScale).roundToInt().coerceAtLeast(32)
                    }

                    val effectiveFullW = (tileW / (r - l)).roundToInt().coerceAtLeast(tileW)
                    val effectiveFullH = (tileH / (b - t)).roundToInt().coerceAtLeast(tileH)
                    val startX = -(l * effectiveFullW).roundToInt()
                    val startY = -(t * effectiveFullH).roundToInt()

                    val tileBitmap = Bitmap.createBitmap(tileW, tileH, Bitmap.Config.ARGB_8888)
                    tileBitmap.eraseColor(Color.WHITE)
                    page.renderPageBitmap(
                        bitmap = tileBitmap,
                        startX = startX,
                        startY = startY,
                        drawSizeX = effectiveFullW,
                        drawSizeY = effectiveFullH,
                        renderAnnot = true
                    )

                    PdfRenderedTile(
                        pageIndex = pageIndex,
                        leftRatio = l,
                        topRatio = t,
                        rightRatio = r,
                        bottomRatio = b,
                        effectiveWidthPx = effectiveFullW,
                        bitmap = tileBitmap
                    )
                }
            } catch (_: OutOfMemoryError) {
                System.gc()
                null
            } catch (_: Throwable) {
                null
            }
        }
    }

    suspend fun startTextSelectionAtNormPos(pageIndex: Int, normX: Float, normY: Float): PdfTextSelection? =
        withContext(Dispatchers.IO) {
            synchronized(renderLock) {
                val doc = pdfiumDoc ?: return@withContext null
                if (pageIndex < 0 || pageIndex >= cachedPageCount) return@withContext null
                try {
                    doc.openPage(pageIndex).use { page ->
                        page.openTextPage().use { textPage ->
                            val totalChars = textPage.textPageCountChars()
                            if (totalChars <= 0) return@withContext null

                            val devX = (normX.coerceIn(0f, 1f) * 10_000f).roundToInt()
                            val devY = (normY.coerceIn(0f, 1f) * 10_000f).roundToInt()
                            val pdfPt = page.mapDeviceCoordsToPage(0, 0, 10_000, 10_000, 0, devX, devY)

                            val hitIdx = textPage.textPageGetCharIndexAtPos(
                                pdfPt.x.toDouble(),
                                pdfPt.y.toDouble(),
                                24.0,
                                24.0
                            )
                            if (hitIdx < 0 || hitIdx >= totalChars) return@withContext null

                            // Expand cleanly to the enclosing word boundaries
                            var startIdx = hitIdx
                            var endIdx = hitIdx
                            while (startIdx > 0 && !textPage.textPageGetUnicode(startIdx - 1).isWhitespace()) {
                                startIdx--
                            }
                            while (endIdx + 1 < totalChars && !textPage.textPageGetUnicode(endIdx + 1).isWhitespace()) {
                                endIdx++
                            }

                            buildSelectionFromCharRange(pageIndex, page, textPage, startIdx, endIdx)
                        }
                    }
                } catch (_: Throwable) {
                    null
                }
            }
        }

    suspend fun updateTextSelectionToNormPos(
        pageIndex: Int,
        anchorCharIndex: Int,
        normX: Float,
        normY: Float
    ): PdfTextSelection? = withContext(Dispatchers.IO) {
        synchronized(renderLock) {
            val doc = pdfiumDoc ?: return@withContext null
            if (pageIndex < 0 || pageIndex >= cachedPageCount) return@withContext null
            try {
                doc.openPage(pageIndex).use { page ->
                    page.openTextPage().use { textPage ->
                        val totalChars = textPage.textPageCountChars()
                        if (totalChars <= 0) return@withContext null

                        val devX = (normX.coerceIn(0f, 1f) * 10_000f).roundToInt()
                        val devY = (normY.coerceIn(0f, 1f) * 10_000f).roundToInt()
                        val pdfPt = page.mapDeviceCoordsToPage(0, 0, 10_000, 10_000, 0, devX, devY)

                        val hitIdx = textPage.textPageGetCharIndexAtPos(
                            pdfPt.x.toDouble(),
                            pdfPt.y.toDouble(),
                            28.0,
                            28.0
                        )
                        val clampedEnd = if (hitIdx >= 0) hitIdx.coerceIn(0, totalChars - 1) else return@withContext null
                        buildSelectionFromCharRange(
                            pageIndex = pageIndex,
                            page = page,
                            textPage = textPage,
                            anchorIndex = anchorCharIndex.coerceIn(0, totalChars - 1),
                            endIndex = clampedEnd
                        )
                    }
                }
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun buildSelectionFromCharRange(
        pageIndex: Int,
        page: io.legere.pdfiumandroid.PdfPage,
        textPage: PdfTextPage,
        anchorIndex: Int,
        endIndex: Int
    ): PdfTextSelection? {
        val lo = minOf(anchorIndex, endIndex)
        val hi = maxOf(anchorIndex, endIndex)
        val count = (hi - lo + 1).coerceAtLeast(1)
        val text = textPage.textPageGetText(lo, count) ?: ""
        val rectCount = textPage.textPageCountRects(lo, count)
        val rects = ArrayList<PdfNormalizedRect>(rectCount.coerceAtLeast(0))
        for (i in 0 until rectCount) {
            val pdfR = textPage.textPageGetRect(i) ?: continue
            val devRect = page.mapRectToDevice(0, 0, 10_000, 10_000, 0, pdfR)
            val left = (minOf(devRect.left, devRect.right) / 10_000f).coerceIn(0f, 1f)
            val right = (maxOf(devRect.left, devRect.right) / 10_000f).coerceIn(0f, 1f)
            val top = (minOf(devRect.top, devRect.bottom) / 10_000f).coerceIn(0f, 1f)
            val bottom = (maxOf(devRect.top, devRect.bottom) / 10_000f).coerceIn(0f, 1f)
            if (right > left && bottom > top) {
                rects.add(PdfNormalizedRect(left, top, right, bottom))
            }
        }
        return PdfTextSelection(
            pageIndex = pageIndex,
            anchorCharIndex = anchorIndex,
            endCharIndex = endIndex,
            selectedText = text,
            rects = rects
        )
    }

    private fun renderFallbackBitmap(pageIndex: Int, targetWidthPx: Int): Bitmap? {
        val file = tempSeekableFile ?: return null
        return try {
            val ratio = aspectRatioMap[pageIndex] ?: (1f / 1.414f)
            val reqW = targetWidthPx.coerceIn(320, 4200)
            val reqH = (reqW / ratio).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(reqW, reqH, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            canvas.drawColor(Color.WHITE)

            val doc = if (!currentPassword.isNullOrEmpty()) PDDocument.load(file, currentPassword) else PDDocument.load(file)
            doc.use { pd ->
                if (pageIndex in 0 until pd.numberOfPages) {
                    val stripper = PDFTextStripper().apply {
                        startPage = pageIndex + 1
                        endPage = pageIndex + 1
                    }
                    val pageText = stripper.getText(pd) ?: ""
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.BLACK
                        textSize = (reqW / 45f).coerceIn(14f, 36f)
                    }
                    var y = 60f
                    for (line in pageText.lines().take(50)) {
                        canvas.drawText(line.take(90), 40f, y, paint)
                        y += paint.textSize * 1.35f
                    }
                }
            }
            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun getPageText(pageIndex: Int): String = withContext(Dispatchers.IO) {
        pageTextCache[pageIndex]?.let { return@withContext it }

        synchronized(renderLock) {
            pageTextCache[pageIndex]?.let { return@withContext it }
            val doc = pdfiumDoc
            if (doc != null && pageIndex in 0 until cachedPageCount) {
                try {
                    doc.openPage(pageIndex).use { page ->
                        page.openTextPage().use { tp ->
                            val count = tp.textPageCountChars()
                            val extracted = if (count > 0) (tp.textPageGetText(0, count) ?: "") else ""
                            pageTextCache[pageIndex] = extracted
                            return@withContext extracted
                        }
                    }
                } catch (_: Throwable) {}
            }
        }

        // Fallback via PDFBox for Robolectric JVM tests
        val file = tempSeekableFile ?: return@withContext ""
        try {
            val pd = if (!currentPassword.isNullOrEmpty()) PDDocument.load(file, currentPassword) else PDDocument.load(file)
            pd.use { document ->
                if (pageIndex in 0 until document.numberOfPages) {
                    val stripper = PDFTextStripper().apply {
                        startPage = pageIndex + 1
                        endPage = pageIndex + 1
                    }
                    val text = stripper.getText(document) ?: ""
                    pageTextCache[pageIndex] = text
                    return@withContext text
                }
            }
        } catch (_: Exception) {}
        ""
    }

    suspend fun searchInPdf(query: String): List<PdfSearchResult> = withContext(Dispatchers.IO) {
        val results = mutableListOf<PdfSearchResult>()
        if (query.isBlank() || cachedPageCount <= 0) return@withContext results

        for (pageIndex0 in 0 until cachedPageCount) {
            currentCoroutineContext().ensureActive()
            val pageText = getPageText(pageIndex0)
            var startIndex = 0
            while (startIndex < pageText.length) {
                val index = pageText.indexOf(query, startIndex, ignoreCase = true)
                if (index == -1) break
                val start = maxOf(0, index - 30)
                val end = minOf(pageText.length, index + query.length + 30)
                val snippet = "... " + pageText.substring(start, end).replace("\n", " ").trim() + " ..."
                results.add(
                    PdfSearchResult(
                        pageIndex = pageIndex0,
                        snippet = snippet,
                        matchIndex = index
                    )
                )
                startIndex = index + query.length.coerceAtLeast(1)
            }
        }
        results
    }

    suspend fun exportAnnotatedPdf(originalUri: Uri, annotations: List<PdfAnnotation>): Uri = withContext(Dispatchers.IO) {
        if (annotations.isEmpty()) return@withContext originalUri

        PDFBoxResourceLoader.init(context.applicationContext)

        var scratchSrcFile: File? = null
        val sourceFile = tempSeekableFile?.takeIf { originalUri == currentUri && it.exists() && it.length() > 0L }
            ?: run {
                val inputStream = UriResolver.openInputStream(context, originalUri)
                    ?: return@withContext originalUri
                val tmp = File.createTempFile("pdf_export_src_", ".pdf", context.cacheDir)
                inputStream.use { src ->
                    tmp.outputStream().use { dst -> src.copyTo(dst) }
                }
                scratchSrcFile = tmp
                tmp
            }

        try {
            val memSetting = MemoryUsageSetting.setupMixed(12L * 1024L * 1024L)
            val doc = if (!currentPassword.isNullOrEmpty()) {
                PDDocument.load(sourceFile, currentPassword, memSetting)
            } else {
                PDDocument.load(sourceFile, memSetting)
            }

            doc.use { pdDoc ->
                if (pdDoc.isEncrypted) {
                    pdDoc.isAllSecurityToBeRemoved = true
                }

                val highlightGs = PDExtendedGraphicsState().apply {
                    nonStrokingAlphaConstant = 0.38f
                    alphaSourceFlag = true
                }

                val annotationsByPage = annotations.groupBy { it.pageIndex }
                for ((pageIdx, pageAnnotations) in annotationsByPage) {
                    if (pageIdx in 0 until pdDoc.numberOfPages) {
                        val page = pdDoc.getPage(pageIdx)
                        val pageWidth = page.mediaBox.width
                        val pageHeight = page.mediaBox.height

                        val contentStream = PDPageContentStream(
                            pdDoc,
                            page,
                            PDPageContentStream.AppendMode.APPEND,
                            true,
                            true
                        )

                        contentStream.use { cs ->
                            for (ann in pageAnnotations) {
                                when (ann.type) {
                                    AnnotationType.HIGHLIGHT -> {
                                        val parsedColor = parseAnnotationColor(ann.colorHex, Color.parseColor("#FFEB3B"))
                                        val x = ann.boundsLeftRatio * pageWidth
                                        val y = (1f - ann.boundsTopRatio - ann.boundsHeightRatio) * pageHeight
                                        val w = ann.boundsWidthRatio * pageWidth
                                        val h = ann.boundsHeightRatio * pageHeight

                                        cs.saveGraphicsState()
                                        cs.setGraphicsStateParameters(highlightGs)
                                        cs.setNonStrokingColor(
                                            Color.red(parsedColor) / 255f,
                                            Color.green(parsedColor) / 255f,
                                            Color.blue(parsedColor) / 255f
                                        )
                                        cs.addRect(x, y, w, h)
                                        cs.fill()
                                        cs.restoreGraphicsState()
                                    }
                                    AnnotationType.UNDERLINE -> {
                                        val parsedColor = parseAnnotationColor(ann.colorHex, Color.parseColor("#1A73E8"))
                                        val x1 = ann.boundsLeftRatio * pageWidth
                                        val x2 = (ann.boundsLeftRatio + ann.boundsWidthRatio) * pageWidth
                                        val underlineY = (1f - ann.boundsTopRatio - ann.boundsHeightRatio) * pageHeight

                                        cs.setStrokingColor(
                                            Color.red(parsedColor) / 255f,
                                            Color.green(parsedColor) / 255f,
                                            Color.blue(parsedColor) / 255f
                                        )
                                        cs.setLineCapStyle(1)
                                        cs.setLineWidth(1.6f)
                                        cs.moveTo(x1, underlineY)
                                        cs.lineTo(x2, underlineY)
                                        cs.stroke()
                                    }
                                    AnnotationType.FREE_DRAW -> {
                                        if (ann.points.size >= 2) {
                                            val parsedColor = parseAnnotationColor(ann.colorHex, Color.RED)
                                            cs.setStrokingColor(
                                                Color.red(parsedColor) / 255f,
                                                Color.green(parsedColor) / 255f,
                                                Color.blue(parsedColor) / 255f
                                            )
                                            cs.setLineCapStyle(1)
                                            cs.setLineJoinStyle(1)
                                            cs.setLineWidth(ann.strokeWidthDp.coerceAtLeast(1f))
                                            val first = ann.points.first()
                                            cs.moveTo(first.xRatio * pageWidth, (1f - first.yRatio) * pageHeight)
                                            for (pt in ann.points.drop(1)) {
                                                cs.lineTo(pt.xRatio * pageWidth, (1f - pt.yRatio) * pageHeight)
                                            }
                                            cs.stroke()
                                        }
                                    }
                                    AnnotationType.STICKY_NOTE -> {
                                        val x = ann.boundsLeftRatio * pageWidth
                                        val y = (1f - ann.boundsTopRatio - 0.04f) * pageHeight
                                        cs.saveGraphicsState()
                                        cs.setGraphicsStateParameters(highlightGs)
                                        cs.setNonStrokingColor(33f / 255f, 150f / 255f, 243f / 255f)
                                        cs.addRect(x, y, 28f, 14f)
                                        cs.fill()
                                        cs.restoreGraphicsState()
                                    }
                                }
                            }
                        }
                    }
                }

                val exportDir = File(context.cacheDir, "pdf_exports").apply { mkdirs() }
                // Clean up stale prior exports older than 10 minutes
                val cutoff = System.currentTimeMillis() - 10 * 60_000L
                exportDir.listFiles()?.forEach { old ->
                    if (old.lastModified() < cutoff) old.delete()
                }
                val exportFile = File(exportDir, "annotated_${System.currentTimeMillis()}.pdf")
                pdDoc.save(exportFile)
                Uri.fromFile(exportFile)
            }
        } finally {
            scratchSrcFile?.delete()
        }
    }

    private fun parseAnnotationColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try { Color.parseColor(hex) } catch (_: Exception) { fallback }
    }

    fun close() {
        synchronized(renderLock) {
            closeLocked()
        }
    }

    private fun cleanupPdfiumOnlyLocked() {
        try { pdfiumDoc?.close() } catch (_: Throwable) {}
        pdfiumDoc = null
        pdfiumCore = null
        try { parcelFileDescriptor?.close() } catch (_: Throwable) {}
        parcelFileDescriptor = null
    }

    private fun closeLocked() {
        try {
            aspectRatioMap.clear()
            pageTextCache.clear()
            cachedPageCount = 0
            cleanupPdfiumOnlyLocked()
            tempSeekableFile?.delete()
            tempSeekableFile = null
            currentPassword = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
