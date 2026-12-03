package com.HrshD1eux.DocLite.core.utils

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.HrshD1eux.DocLite.models.PresentationDocument
import com.HrshD1eux.DocLite.models.SpreadsheetDocument
import com.HrshD1eux.DocLite.models.WordDocument
import com.HrshD1eux.DocLite.office.word.WordPdfExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Unified offline system printing utility backed by Android [PrintManager] and [PdfDocument].
 */
object DocumentPrintHelper {

    fun printPdfUri(context: Context, pdfUri: Uri, jobName: String) {
        val hostContext = unwrapActivityContext(context)
        val printManager = hostContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(sanitizeJobName(jobName))
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    val input = UriResolver.openInputStream(hostContext, pdfUri)
                    if (input == null) {
                        callback.onWriteFailed("Unable to read PDF file for printing")
                        return
                    }
                    input.use { src ->
                        FileOutputStream(destination.fileDescriptor).use { dst ->
                            src.copyTo(dst)
                        }
                    }
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                    } else {
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage ?: "Print write error")
                }
            }
        }
        printManager.print(sanitizeJobName(jobName), adapter, PrintAttributes.Builder().build())
    }

    suspend fun printWordDocument(
        context: Context,
        document: WordDocument,
        fontScale: Float = 1.0f
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val printCacheFile = File(context.cacheDir, "print_word_${System.currentTimeMillis()}.pdf")
            val exporter = WordPdfExporter(context)
            val ok = exporter.exportToPdfFile(document, printCacheFile, fontScale)
            if (!ok) {
                return@withContext Result.failure(IllegalStateException("Failed to generate print layout"))
            }
            withContext(Dispatchers.Main) {
                printPdfUri(context, Uri.fromFile(printCacheFile), document.title)
            }
            Result.success(true)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun printPlainText(
        context: Context,
        title: String,
        text: String,
        fontSizeSp: Float = 14f
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val printFile = File(context.cacheDir, "print_text_${System.currentTimeMillis()}.pdf")
            val pdf = PdfDocument()
            try {
                val pageW = 595
                val pageH = 842
                val margin = 42f
                val maxH = pageH - margin * 2f - 18f
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.MONOSPACE
                    textSize = (fontSizeSp * 0.78f).coerceIn(7f, 24f)
                    color = Color.parseColor("#1C1B1F")
                }

                val safeText = text.ifEmpty { " " }
                val layout = StaticLayout.Builder.obtain(
                    safeText, 0, safeText.length, paint, (pageW - margin * 2f).toInt()
                )
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(3f, 1.15f)
                    .build()

                var pageNum = 1
                var startLine = 0
                while (startLine < layout.lineCount) {
                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                    val page = pdf.startPage(pageInfo)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    val pageStartTop = layout.getLineTop(startLine)
                    var endLine = startLine
                    while (endLine < layout.lineCount) {
                        val lineBottom = layout.getLineBottom(endLine) - pageStartTop
                        if (lineBottom > maxH && endLine > startLine) break
                        endLine++
                    }

                    val clipBottom = (layout.getLineBottom(endLine - 1) - pageStartTop).toFloat()
                    canvas.save()
                    canvas.translate(margin, margin - pageStartTop)
                    canvas.clipRect(0f, pageStartTop.toFloat(), pageW - margin * 2f, pageStartTop + clipBottom)
                    layout.draw(canvas)
                    canvas.restore()

                    val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.GRAY
                        textSize = 9f
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("$pageNum", pageW / 2f, pageH - 22f, footerPaint)

                    pdf.finishPage(page)
                    pageNum++
                    startLine = endLine
                }

                printFile.outputStream().use { pdf.writeTo(it) }
            } finally {
                pdf.close()
            }

            withContext(Dispatchers.Main) {
                printPdfUri(context, Uri.fromFile(printFile), title)
            }
            Result.success(true)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun printSpreadsheet(
        context: Context,
        document: SpreadsheetDocument,
        activeSheetIndex: Int = 0
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val printFile = File(context.cacheDir, "print_sheet_${System.currentTimeMillis()}.pdf")
            val sheet = document.sheets.getOrNull(activeSheetIndex) ?: document.sheets.firstOrNull()
                ?: return@withContext Result.failure(IllegalStateException("No sheet to print"))

            val pdf = PdfDocument()
            try {
                // Landscape A4 for wide spreadsheets
                val pageW = 842
                val pageH = 595
                val margin = 32f
                val maxUsedCol = (sheet.cells.values.filter { it.displayValue.isNotBlank() }.maxOfOrNull { it.col } ?: 5)
                    .coerceIn(0, (sheet.colCount - 1).coerceAtLeast(0))
                val maxUsedRow = (sheet.cells.values.filter { it.displayValue.isNotBlank() }.maxOfOrNull { it.row } ?: 10)
                    .coerceIn(0, (sheet.rowCount - 1).coerceAtLeast(0))

                val colCount = (maxUsedCol + 1).coerceIn(1, 14)
                val colWidth = (pageW - margin * 2f) / colCount.toFloat()
                val rowHeight = 20f

                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = Color.parseColor("#CBD5E1")
                    strokeWidth = 0.6f
                }
                val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.parseColor("#EEF2F6")
                }
                val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 8.5f
                    color = Color.parseColor("#1E293B")
                }
                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 11f
                    typeface = Typeface.DEFAULT_BOLD
                    color = Color.parseColor("#1F497D")
                }

                var pageNum = 1
                var r = 0
                while (r <= maxUsedRow) {
                    val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                    val page = pdf.startPage(info)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    canvas.drawText("${document.title} — ${sheet.name}", margin, margin + 8f, titlePaint)
                    var y = margin + 20f

                    while (r <= maxUsedRow && y + rowHeight <= pageH - margin) {
                        for (c in 0 until colCount) {
                            val cell = sheet.getCell(r, c)
                            val x = margin + c * colWidth
                            val rect = RectF(x, y, x + colWidth, y + rowHeight)
                            if (r == 0) canvas.drawRect(rect, headerBgPaint)
                            canvas.drawRect(rect, borderPaint)

                            val cellText = cell.displayValue
                            if (cellText.isNotEmpty()) {
                                canvas.save()
                                canvas.clipRect(x + 2f, y + 1f, x + colWidth - 2f, y + rowHeight - 1f)
                                textPaint.typeface = if (r == 0 || cell.format.isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                                canvas.drawText(cellText, x + 4f, y + rowHeight - 6f, textPaint)
                                canvas.restore()
                            }
                        }
                        y += rowHeight
                        r++
                    }

                    pdf.finishPage(page)
                    pageNum++
                }
                printFile.outputStream().use { pdf.writeTo(it) }
            } finally {
                pdf.close()
            }

            withContext(Dispatchers.Main) {
                printPdfUri(context, Uri.fromFile(printFile), document.title)
            }
            Result.success(true)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun printPresentation(
        context: Context,
        document: PresentationDocument
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val printFile = File(context.cacheDir, "print_slides_${System.currentTimeMillis()}.pdf")
            val pdf = PdfDocument()
            try {
                val pageW = 842
                val pageH = 595
                val margin = 48f

                document.slides.forEachIndexed { idx, slide ->
                    val info = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                    val page = pdf.startPage(info)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        color = Color.parseColor("#CBD5E1")
                        strokeWidth = 1f
                    }
                    canvas.drawRect(margin - 12f, margin - 12f, pageW - margin + 12f, pageH - margin + 12f, framePaint)

                    var y = margin + 12f
                    val maxW = (pageW - margin * 2f).toInt()
                    for (elem in slide.elements) {
                        if (elem.textContent.isBlank()) continue
                        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            textSize = (elem.fontSizeSp * 0.9f).coerceIn(11f, 32f)
                            typeface = if (elem.type.name == "TITLE") Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                            color = try { Color.parseColor(elem.textColorHex) } catch (_: Exception) { Color.parseColor("#1C1B1F") }
                        }
                        val layout = StaticLayout.Builder.obtain(elem.textContent, 0, elem.textContent.length, tp, maxW)
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setLineSpacing(4f, 1.15f)
                            .build()
                        if (y + layout.height <= pageH - margin) {
                            canvas.save()
                            canvas.translate(margin, y)
                            layout.draw(canvas)
                            canvas.restore()
                            y += layout.height + 16f
                        }
                    }

                    val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.GRAY
                        textSize = 10f
                        textAlign = Paint.Align.RIGHT
                    }
                    canvas.drawText("Slide ${idx + 1} / ${document.slides.size}", pageW - margin, pageH - 22f, footerPaint)
                    pdf.finishPage(page)
                }
                printFile.outputStream().use { pdf.writeTo(it) }
            } finally {
                pdf.close()
            }

            withContext(Dispatchers.Main) {
                printPdfUri(context, Uri.fromFile(printFile), document.title)
            }
            Result.success(true)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun printImage(
        context: Context,
        imageUri: Uri,
        title: String,
        rotationDegrees: Float = 0f
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val rawBitmap = UriResolver.openInputStream(context, imageUri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: return@withContext Result.failure(IllegalStateException("Unable to decode image"))

            val rotated = if (rotationDegrees % 360f != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true).also {
                    if (it !== rawBitmap) rawBitmap.recycle()
                }
            } else rawBitmap

            val printFile = File(context.cacheDir, "print_image_${System.currentTimeMillis()}.pdf")
            val pdf = PdfDocument()
            try {
                val isLandscape = rotated.width > rotated.height
                val pageW = if (isLandscape) 842 else 595
                val pageH = if (isLandscape) 595 else 842
                val margin = 36f
                val availW = pageW - margin * 2f
                val availH = pageH - margin * 2f

                val scale = minOf(availW / rotated.width.toFloat(), availH / rotated.height.toFloat())
                val drawW = rotated.width * scale
                val drawH = rotated.height * scale
                val left = (pageW - drawW) / 2f
                val top = (pageH - drawH) / 2f

                val info = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
                val page = pdf.startPage(info)
                page.canvas.drawColor(Color.WHITE)
                page.canvas.drawBitmap(rotated, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
                pdf.finishPage(page)

                printFile.outputStream().use { pdf.writeTo(it) }
            } finally {
                pdf.close()
                rotated.recycle()
            }

            withContext(Dispatchers.Main) {
                printPdfUri(context, Uri.fromFile(printFile), title)
            }
            Result.success(true)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun sanitizeJobName(name: String): String {
        return name.ifBlank { "DocLite Document" }
    }

    private fun unwrapActivityContext(context: Context): Context {
        var current = context
        while (current is ContextWrapper && current !is android.app.Activity) {
            current = current.baseContext
        }
        return current
    }
}
