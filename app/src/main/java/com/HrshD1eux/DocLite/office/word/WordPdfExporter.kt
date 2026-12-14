package com.HrshD1eux.DocLite.office.word

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.core.graphics.ColorUtils
import com.HrshD1eux.DocLite.core.utils.UriResolver
import com.HrshD1eux.DocLite.models.Paragraph
import com.HrshD1eux.DocLite.models.TextAlignment
import com.HrshD1eux.DocLite.models.WordBodyElement
import com.HrshD1eux.DocLite.models.WordDocument
import com.HrshD1eux.DocLite.models.WordTable
import com.HrshD1eux.DocLite.ui.screens.word.computeColumnWeights
import com.HrshD1eux.DocLite.ui.screens.word.paginateDocumentElements
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * Renders a parsed [WordDocument] onto authentic A4 PDF pages (595 x 842 pt) using
 * Android's built-in [PdfDocument]. Used for both DOCX-to-PDF export and system printing.
 */
class WordPdfExporter(private val context: Context) {

    companion object {
        const val PAGE_WIDTH_PT = 595
        const val PAGE_HEIGHT_PT = 842
        private const val MARGIN_H = 42f
        private const val MARGIN_TOP = 42f
        private const val FOOTER_Y = 816f
        private const val MAX_CONTENT_Y = 790f
        private const val CONTENT_WIDTH = PAGE_WIDTH_PT - (MARGIN_H * 2f)
        private const val UI_SP_TO_PDF_PT = 0.85f
    }

    suspend fun exportToPdfFile(
        document: WordDocument,
        targetFile: File,
        fontScale: Float = 1.0f
    ): Boolean = withContext(Dispatchers.IO) {
        targetFile.parentFile?.mkdirs()
        targetFile.outputStream().use { out ->
            renderToStream(document, out, fontScale)
        }
        targetFile.exists() && targetFile.length() > 0L
    }

    suspend fun exportToPdfUri(
        document: WordDocument,
        targetUri: Uri,
        fontScale: Float = 1.0f
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val out = UriResolver.openOutputStream(context, targetUri)
                ?: return@withContext Result.failure(java.io.IOException("Could not open destination stream for $targetUri"))
            out.use { stream ->
                renderToStream(document, stream, fontScale)
            }
            Result.success(true)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun renderToStream(
        document: WordDocument,
        outputStream: OutputStream,
        fontScale: Float
    ) {
        try {
            renderWithNativePdfDocument(document, outputStream, fontScale)
        } catch (nativeErr: Throwable) {
            // Fallback for headless/test environments lacking native Skia PdfDocument JNI
            renderWithPdfBoxFallback(document, outputStream, fontScale)
        }
    }

    private fun renderWithNativePdfDocument(
        document: WordDocument,
        outputStream: OutputStream,
        fontScale: Float
    ) {
        val pdfDoc = PdfDocument()
        try {
            val logicalPages = paginateDocumentElements(document.bodyElements)
            var physicalPageIndex = 1

            for (docPage in logicalPages) {
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, PAGE_HEIGHT_PT, physicalPageIndex).create()
                var page = pdfDoc.startPage(info)
                var canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                drawPageHeader(canvas, document.headerText)
                var cursorY = MARGIN_TOP

                val nextPage = {
                    drawPageFooter(canvas, docPage.pageNumber, document.footerText)
                    pdfDoc.finishPage(page)
                    physicalPageIndex++
                    val contInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH_PT, PAGE_HEIGHT_PT, physicalPageIndex).create()
                    page = pdfDoc.startPage(contInfo)
                    canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    drawPageHeader(canvas, document.headerText)
                    cursorY = MARGIN_TOP
                    canvas
                }

                for (indexedElem in docPage.elements) {
                    when (val elem = indexedElem.element) {
                        is WordBodyElement.PageBreakElement -> Unit
                        is WordBodyElement.ParagraphElement -> {
                            cursorY = drawParagraph(
                                paragraph = elem.paragraph,
                                initialCanvas = canvas,
                                startY = cursorY,
                                fontScale = fontScale,
                                onPageOverflow = { nextPage() to MARGIN_TOP }
                            )
                        }
                        is WordBodyElement.TableElement -> {
                            cursorY = drawTable(
                                table = elem.table,
                                initialCanvas = canvas,
                                startY = cursorY,
                                fontScale = fontScale,
                                onPageOverflow = { nextPage() to MARGIN_TOP }
                            )
                        }
                        is WordBodyElement.ImageElement -> {
                            cursorY = drawImage(
                                elem = elem,
                                initialCanvas = canvas,
                                startY = cursorY,
                                onPageOverflow = { nextPage() to MARGIN_TOP }
                            )
                        }
                    }
                }

                drawPageFooter(canvas, docPage.pageNumber, document.footerText)
                pdfDoc.finishPage(page)
                physicalPageIndex++
            }

            pdfDoc.writeTo(outputStream)
        } finally {
            pdfDoc.close()
        }
    }

    private fun renderWithPdfBoxFallback(
        document: WordDocument,
        outputStream: OutputStream,
        fontScale: Float
    ) {
        try { PDFBoxResourceLoader.init(context) } catch (_: Throwable) {}
        val pdDoc = PDDocument()
        try {
            val logicalPages = paginateDocumentElements(document.bodyElements)
            for (docPage in logicalPages) {
                var page = PDPage(PDRectangle.A4)
                pdDoc.addPage(page)
                var cs = PDPageContentStream(pdDoc, page)
                var cursorY = PDRectangle.A4.height - MARGIN_TOP

                fun startNewFallbackPage() {
                    drawPdfBoxFooter(cs, docPage.pageNumber)
                    cs.close()
                    page = PDPage(PDRectangle.A4)
                    pdDoc.addPage(page)
                    cs = PDPageContentStream(pdDoc, page)
                    cursorY = PDRectangle.A4.height - MARGIN_TOP
                }

                for (indexedElem in docPage.elements) {
                    when (val elem = indexedElem.element) {
                        is WordBodyElement.PageBreakElement -> Unit
                        is WordBodyElement.ParagraphElement -> {
                            val p = elem.paragraph
                            val rawText = sanitizeForWinAnsi(p.getPlainText())
                            val baseSize = (p.runs.firstOrNull()?.style?.fontSizeSp ?: 12f) * UI_SP_TO_PDF_PT * fontScale
                            val fontPt = baseSize.coerceIn(7f, 48f)
                            val font = if (p.isHeader || p.runs.any { it.style.isBold }) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA
                            if (rawText.isBlank()) {
                                cursorY -= 10f
                                continue
                            }
                            for (wrapped in wrapWinAnsiLines(rawText, font, fontPt, CONTENT_WIDTH)) {
                                if (cursorY - fontPt < 56f) {
                                    startNewFallbackPage()
                                }
                                cs.beginText()
                                cs.setFont(font, fontPt)
                                cs.setNonStrokingColor(28f / 255f, 27f / 255f, 31f / 255f)
                                cs.newLineAtOffset(MARGIN_H, cursorY)
                                cs.showText(wrapped)
                                cs.endText()
                                cursorY -= fontPt * 1.35f
                            }
                            cursorY -= 3f
                        }
                        is WordBodyElement.TableElement -> {
                            val font = if (elem.table.isCodeBlock) PDType1Font.COURIER else PDType1Font.HELVETICA
                            val fontPt = (9.5f * fontScale).coerceIn(7f, 18f)
                            for (row in elem.table.rows) {
                                val rowLine = sanitizeForWinAnsi(row.cells.joinToString(" | ") { it.text })
                                for (wrapped in wrapWinAnsiLines(rowLine, font, fontPt, CONTENT_WIDTH)) {
                                    if (cursorY - fontPt < 56f) {
                                        startNewFallbackPage()
                                    }
                                    cs.beginText()
                                    cs.setFont(font, fontPt)
                                    cs.setNonStrokingColor(30f / 255f, 41f / 255f, 59f / 255f)
                                    cs.newLineAtOffset(MARGIN_H, cursorY)
                                    cs.showText(wrapped)
                                    cs.endText()
                                    cursorY -= fontPt * 1.35f
                                }
                            }
                            cursorY -= 6f
                        }
                        is WordBodyElement.ImageElement -> {
                            cursorY -= 16f
                        }
                    }
                }
                drawPdfBoxFooter(cs, docPage.pageNumber)
                cs.close()
            }
            pdDoc.save(outputStream)
        } finally {
            pdDoc.close()
        }
    }

    private fun drawPdfBoxFooter(cs: PDPageContentStream, pageNumber: Int) {
        cs.beginText()
        cs.setFont(PDType1Font.HELVETICA, 9f)
        cs.setNonStrokingColor(100f / 255f, 116f / 255f, 139f / 255f)
        cs.newLineAtOffset(PAGE_WIDTH_PT / 2f - 6f, 26f)
        cs.showText(pageNumber.toString())
        cs.endText()
    }

    private fun sanitizeForWinAnsi(input: String): String {
        val normalized = input
            .replace("\u2022", "*")
            .replace("\u2018", "'")
            .replace("\u2019", "'")
            .replace("\u201C", "\"")
            .replace("\u201D", "\"")
            .replace("\u2013", "-")
            .replace("\u2014", "-")
            .replace("\t", "    ")
        return buildString(normalized.length) {
            for (ch in normalized) {
                if (ch.code in 32..126 || ch == '\n') append(ch)
                else if (ch.code in 160..255) append(ch)
            }
        }
    }

    private fun wrapWinAnsiLines(text: String, font: PDType1Font, fontSize: Float, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        for (para in text.split('\n')) {
            if (para.isEmpty()) {
                result.add("")
                continue
            }
            val words = para.split(' ')
            val line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                val w = try { font.getStringWidth(candidate) / 1000f * fontSize } catch (_: Exception) { candidate.length * fontSize * 0.5f }
                if (w > maxWidth && line.isNotEmpty()) {
                    result.add(line.toString())
                    line.clear()
                    line.append(word)
                } else {
                    line.clear()
                    line.append(candidate)
                }
            }
            if (line.isNotEmpty()) result.add(line.toString())
        }
        return result
    }

    private fun drawPageHeader(canvas: Canvas, headerText: String?) {
        if (headerText.isNullOrBlank()) return
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 100, 116, 139)
            textSize = 8.5f
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(headerText.take(110), MARGIN_H, (MARGIN_TOP - 14f).coerceAtLeast(18f), textPaint)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 180, 188, 196)
            strokeWidth = 0.5f
        }
        canvas.drawLine(MARGIN_H, MARGIN_TOP - 8f, PAGE_WIDTH_PT - MARGIN_H, MARGIN_TOP - 8f, linePaint)
    }

    private fun drawPageFooter(canvas: Canvas, pageNumber: Int, footerText: String? = null) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(64, 180, 188, 196)
            strokeWidth = 0.6f
        }
        canvas.drawLine(MARGIN_H, FOOTER_Y - 14f, PAGE_WIDTH_PT - MARGIN_H, FOOTER_Y - 14f, linePaint)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 100, 116, 139)
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        val label = if (!footerText.isNullOrBlank()) "$footerText  •  $pageNumber" else "$pageNumber"
        canvas.drawText(label, PAGE_WIDTH_PT / 2f, FOOTER_Y, textPaint)
    }

    private fun drawParagraph(
        paragraph: Paragraph,
        initialCanvas: Canvas,
        startY: Float,
        fontScale: Float,
        onPageOverflow: () -> Pair<Canvas, Float>
    ): Float {
        var canvas = initialCanvas
        var y = startY
        val maxRunSize = paragraph.runs.maxOfOrNull { it.style.fontSizeSp } ?: 12f
        val isTitleOrHeading = paragraph.isHeader || paragraph.headerLevel > 0 ||
            (maxRunSize >= 20f && paragraph.alignment == TextAlignment.CENTER)
        val plain = paragraph.getPlainText()
        val isBlank = plain.isBlank()

        val spaceBefore = paragraph.spacingBeforeDp ?: when {
            paragraph.isHeader -> 5f
            isBlank -> 2f
            else -> 1.5f
        }
        val spaceAfter = paragraph.spacingAfterDp ?: when {
            paragraph.isHeader -> 5f
            isBlank -> 2f
            else -> 1.5f
        }

        if (isBlank) {
            return (y + 6f + spaceBefore + spaceAfter).coerceAtMost(MAX_CONTENT_Y)
        }

        val spannable = SpannableStringBuilder()
        if (!paragraph.bulletPrefix.isNullOrEmpty()) {
            val start = spannable.length
            spannable.append(paragraph.bulletPrefix)
            spannable.setSpan(StyleSpan(Typeface.BOLD), start, spannable.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            spannable.setSpan(ForegroundColorSpan(Color.parseColor("#1F497D")), start, spannable.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        for (run in paragraph.runs) {
            if (run.text.isEmpty()) continue
            val start = spannable.length
            spannable.append(run.text)
            val end = spannable.length

            val rawColor = parseColorSafe(run.style.fontColorHex, Color.parseColor("#1C1B1F"))
            val runColor = if (isTitleOrHeading && (rawColor == Color.parseColor("#1C1B1F") || rawColor == Color.BLACK || rawColor == Color.parseColor("#1E293B"))) {
                Color.parseColor("#1F497D")
            } else {
                rawColor
            }
            spannable.setSpan(ForegroundColorSpan(runColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

            val isBold = run.style.isBold || paragraph.isHeader || isTitleOrHeading
            val styleFlag = when {
                isBold && run.style.isItalic -> Typeface.BOLD_ITALIC
                isBold -> Typeface.BOLD
                run.style.isItalic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            spannable.setSpan(StyleSpan(styleFlag), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

            if (run.style.isUnderline) {
                spannable.setSpan(UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            val baseSp = run.style.fontSizeSp.takeIf { it > 0f }
                ?: if (paragraph.isHeader) {
                    when (paragraph.headerLevel) {
                        1 -> 24f
                        2 -> 20f
                        else -> 18f
                    }
                } else 14f
            val ptSize = (baseSp * UI_SP_TO_PDF_PT * fontScale).coerceIn(6f, 60f).roundToInt()
            spannable.setSpan(AbsoluteSizeSpan(ptSize, false), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        val basePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1B1F")
            textSize = (12f * UI_SP_TO_PDF_PT * fontScale).coerceIn(6f, 48f)
        }
        val layoutAlign = when (paragraph.alignment) {
            TextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_NORMAL
        }

        val indentPt = (paragraph.indentLevel * 12f).coerceIn(0f, 120f)
        val layoutWidth = (CONTENT_WIDTH - indentPt).coerceAtLeast(100f).toInt()
        val layout = StaticLayout.Builder.obtain(
            spannable,
            0,
            spannable.length,
            basePaint,
            layoutWidth
        )
            .setAlignment(layoutAlign)
            .setLineSpacing(2.5f, 1.12f)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && paragraph.alignment == TextAlignment.JUSTIFY) {
                    setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
                }
            }
            .build()

        y += spaceBefore
        if (y + layout.height > MAX_CONTENT_Y && y > MARGIN_TOP + 20f) {
            val next = onPageOverflow()
            canvas = next.first
            y = next.second
        }

        canvas.save()
        canvas.translate(MARGIN_H + indentPt, y)
        layout.draw(canvas)
        canvas.restore()

        return y + layout.height + spaceAfter
    }

    private fun drawTable(
        table: WordTable,
        initialCanvas: Canvas,
        startY: Float,
        fontScale: Float,
        onPageOverflow: () -> Pair<Canvas, Float>
    ): Float {
        if (table.rows.isEmpty()) return startY
        var activeCanvas = initialCanvas
        var y = startY + 4f

        val numCols = table.rows.maxOfOrNull { r -> r.cells.sumOf { it.colSpan.coerceAtLeast(1) } } ?: 0
        val firstCellText = table.rows.firstOrNull()?.cells?.firstOrNull()?.text ?: ""
        val isCodeBlock = table.isCodeBlock ||
            (table.rows.size == 1 && numCols == 1 && (firstCellText.contains("#include") || firstCellText.lines().size > 3))

        if (isCodeBlock) {
            return drawCodeBlock(firstCellText, activeCanvas, y, fontScale, onPageOverflow)
        }

        val weights = if (numCols == 5) {
            computeColumnWeights(table)
        } else if (table.columnWidthsDxa.isNotEmpty() && table.columnWidthsDxa.size == numCols) {
            val total = table.columnWidthsDxa.sum().toFloat().coerceAtLeast(1f)
            table.columnWidthsDxa.map { (it.toFloat() / total) * numCols.toFloat() }
        } else {
            computeColumnWeights(table)
        }
        val weightSum = weights.sum().coerceAtLeast(1f)
        val colWidths = weights.map { (it / weightSum) * CONTENT_WIDTH }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.6f
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        val cellFontPt = (if (numCols >= 5) 8.5f else if (numCols >= 4) 9.5f else 10.5f) * fontScale
        val hPad = if (!table.hasBorders) 6f else if (numCols >= 5) 3.5f else 5f
        val vPad = if (!table.hasBorders) 5f else 4f

        for ((rIdx, row) in table.rows.withIndex()) {
            var gridColIdx = 0
            val cellLayouts = row.cells.mapIndexed { cIdx, cell ->
                val span = cell.colSpan.coerceAtLeast(1)
                val colW = (0 until span).sumOf { offset ->
                    colWidths.getOrElse(gridColIdx + offset) { CONTENT_WIDTH / numCols.coerceAtLeast(1) }.toDouble()
                }.toFloat().coerceAtLeast(16f)
                val startGridCol = gridColIdx
                gridColIdx += span
                val textWidth = (colW - hPad * 2f).coerceAtLeast(12f).toInt()
                val isHeaderCell = cell.isHeader || (rIdx == 0 && cell.backgroundColorHex != null && !cell.backgroundColorHex.equals("#FFFFFF", ignoreCase = true))

                val bgColor = cell.backgroundColorHex?.let { parseColorNullable(it) }
                val declaredFg = cell.textColorHex?.let { parseColorNullable(it) }
                val fgColor = resolveContrastColor(bgColor, declaredFg, isHeaderCell)

                val cellAlign = when {
                    cell.alignment != TextAlignment.LEFT -> cell.alignment
                    !table.hasBorders && numCols == 2 && startGridCol == 0 && span == 1 -> TextAlignment.LEFT
                    !table.hasBorders && numCols == 2 && startGridCol == 1 -> TextAlignment.RIGHT
                    isHeaderCell -> TextAlignment.CENTER
                    startGridCol == 0 && span == 1 && table.hasBorders -> TextAlignment.CENTER
                    startGridCol >= 2 && numCols >= 4 && table.hasBorders -> TextAlignment.CENTER
                    else -> TextAlignment.LEFT
                }
                val layoutAlign = when (cellAlign) {
                    TextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
                    TextAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                    else -> Layout.Alignment.ALIGN_NORMAL
                }

                val spannable = if (cell.text.contains("\n") && !table.hasBorders) {
                    buildBorderlessMultiLineCellText(cell.text, cellFontPt)
                } else {
                    SpannableStringBuilder(cell.text).apply {
                        val isBold = isHeaderCell || cell.isBold || (startGridCol == 0 && table.hasBorders)
                        if (isBold && length > 0) {
                            setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        if (length > 0) {
                            setSpan(ForegroundColorSpan(fgColor), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                    }
                }

                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = if (numCols == 5 && startGridCol == 2 && !isHeaderCell) (cellFontPt * 0.88f) else cellFontPt
                    color = fgColor
                }

                val layout = StaticLayout.Builder.obtain(spannable, 0, spannable.length, paint, textWidth)
                    .setAlignment(layoutAlign)
                    .setLineSpacing(1.5f, 1.08f)
                    .build()

                Pair(Pair(layout, bgColor), Pair(colW, cell.vMerge == com.HrshD1eux.DocLite.models.VerticalMergeState.CONTINUE))
            }

            val rowHeight = (cellLayouts.maxOfOrNull { it.first.first.height } ?: 14) + (vPad * 2f)
            if (y + rowHeight > MAX_CONTENT_Y && y > MARGIN_TOP + 24f) {
                val next = onPageOverflow()
                activeCanvas = next.first
                y = next.second
            }

            var cellX = MARGIN_H
            for ((layoutAndBg, wAndVMerge) in cellLayouts) {
                val (layout, bgColor) = layoutAndBg
                val (colW, isVMergeContinue) = wAndVMerge
                val rect = RectF(cellX, y, cellX + colW, y + rowHeight)
                if (bgColor != null) {
                    bgPaint.color = bgColor
                    activeCanvas.drawRect(rect, bgPaint)
                }
                if (table.hasBorders) {
                    if (!isVMergeContinue) {
                        activeCanvas.drawRect(rect, borderPaint)
                    } else {
                        activeCanvas.drawLine(rect.left, rect.top, rect.left, rect.bottom, borderPaint)
                        activeCanvas.drawLine(rect.right, rect.top, rect.right, rect.bottom, borderPaint)
                        activeCanvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, borderPaint)
                    }
                }
                val textYOffset = y + (rowHeight - layout.height) / 2f
                activeCanvas.save()
                activeCanvas.translate(cellX + hPad, textYOffset)
                layout.draw(activeCanvas)
                activeCanvas.restore()
                cellX += colW
            }
            y += rowHeight
        }

        return y + 4f
    }

    private fun buildBorderlessMultiLineCellText(rawText: String, basePt: Float): SpannableStringBuilder {
        val sb = SpannableStringBuilder()
        val lines = rawText.split("\n")
        lines.forEachIndexed { idx, line ->
            if (idx > 0) sb.append("\n")
            val start = sb.length
            sb.append(line)
            val end = sb.length
            val isSubmittedLabel = line.trim().startsWith("SUBMITTED", ignoreCase = true)
            val isPersonName = idx == 1 && lines[0].trim().startsWith("SUBMITTED", ignoreCase = true)
            if (isSubmittedLabel || isPersonName) {
                sb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val color = if (isSubmittedLabel) Color.parseColor("#1F497D") else Color.parseColor("#1E293B")
            sb.setSpan(ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            val sizePt = (if (isSubmittedLabel) basePt else basePt * 0.95f).roundToInt()
            sb.setSpan(AbsoluteSizeSpan(sizePt, false), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sb
    }

    private fun drawCodeBlock(
        codeText: String,
        initialCanvas: Canvas,
        startY: Float,
        fontScale: Float,
        onPageOverflow: () -> Pair<Canvas, Float>
    ): Float {
        val codePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textSize = (8.4f * fontScale).coerceIn(6f, 15f)
            color = Color.parseColor("#1F2328")
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#F6F8FA")
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#D0D7DE")
            strokeWidth = 0.6f
        }

        val padH = 8f
        val padV = 7f
        val rawLines = codeText.lines()
        var canvas = initialCanvas
        var y = startY

        var chunkStart = 0
        while (chunkStart < rawLines.size) {
            val availableHeight = (MAX_CONTENT_Y - y - padV * 2f).coerceAtLeast(18f)
            val chunkBuilder = StringBuilder()
            var chunkEnd = chunkStart

            // Greedily pack lines into remaining vertical space on this page
            while (chunkEnd < rawLines.size) {
                val candidate = if (chunkBuilder.isEmpty()) rawLines[chunkEnd] else "${chunkBuilder}\n${rawLines[chunkEnd]}"
                val testLayout = StaticLayout.Builder.obtain(
                    candidate, 0, candidate.length, codePaint, (CONTENT_WIDTH - padH * 2f).toInt()
                )
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(1.3f, 1.04f)
                    .build()
                if (testLayout.height > availableHeight && chunkEnd > chunkStart) {
                    break
                }
                chunkBuilder.clear()
                chunkBuilder.append(candidate)
                chunkEnd++
                if (testLayout.height >= availableHeight) break
            }

            val chunkStr = chunkBuilder.toString()
            val layout = StaticLayout.Builder.obtain(
                chunkStr, 0, chunkStr.length, codePaint, (CONTENT_WIDTH - padH * 2f).toInt()
            )
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(1.3f, 1.04f)
                .build()

            val boxHeight = layout.height + padV * 2f
            if (y + boxHeight > MAX_CONTENT_Y && y > MARGIN_TOP + 24f && chunkStart == chunkEnd) {
                val next = onPageOverflow()
                canvas = next.first
                y = next.second
                continue
            }

            val rect = RectF(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + boxHeight)
            canvas.drawRoundRect(rect, 4f, 4f, bgPaint)
            canvas.drawRoundRect(rect, 4f, 4f, borderPaint)

            canvas.save()
            canvas.translate(MARGIN_H + padH, y + padV)
            layout.draw(canvas)
            canvas.restore()

            y += boxHeight + 6f
            chunkStart = chunkEnd
            if (chunkStart < rawLines.size) {
                val next = onPageOverflow()
                canvas = next.first
                y = next.second
            }
        }

        return y
    }

    private fun drawImage(
        elem: WordBodyElement.ImageElement,
        initialCanvas: Canvas,
        startY: Float,
        onPageOverflow: () -> Pair<Canvas, Float>
    ): Float {
        val bitmap = try {
            UriResolver.openInputStream(context, Uri.parse(elem.imageUri))?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (_: Throwable) {
            null
        } ?: return startY

        var canvas = initialCanvas
        var y = startY + 6f
        val targetMaxW = (elem.widthDp.takeIf { it in 60..420 } ?: 260) * 0.95f
        val targetMaxH = (elem.heightDp.takeIf { it in 40..440 } ?: 240) * 0.95f
        val scale = minOf(
            targetMaxW / bitmap.width.toFloat().coerceAtLeast(1f),
            targetMaxH / bitmap.height.toFloat().coerceAtLeast(1f),
            CONTENT_WIDTH / bitmap.width.toFloat().coerceAtLeast(1f)
        )
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale

        if (y + drawH > MAX_CONTENT_Y && y > MARGIN_TOP + 24f) {
            val next = onPageOverflow()
            canvas = next.first
            y = next.second
        }

        val left = when (elem.alignment) {
            TextAlignment.LEFT -> MARGIN_H
            TextAlignment.RIGHT -> (PAGE_WIDTH_PT - MARGIN_H - drawW)
            else -> MARGIN_H + (CONTENT_WIDTH - drawW) / 2f
        }
        val destRect = RectF(left, y, left + drawW, y + drawH)
        val srcRect = Rect(0, 0, bitmap.width, bitmap.height)
        canvas.drawBitmap(bitmap, srcRect, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
        bitmap.recycle()

        return y + drawH + 8f
    }

    private fun resolveContrastColor(bgColor: Int?, declaredFg: Int?, isHeaderCell: Boolean): Int {
        if (bgColor != null) {
            val bgLum = ColorUtils.calculateLuminance(bgColor)
            return if (declaredFg != null) {
                val fgLum = ColorUtils.calculateLuminance(declaredFg)
                if (bgLum < 0.45 && fgLum < 0.45) Color.WHITE
                else if (bgLum >= 0.45 && fgLum >= 0.45) Color.parseColor("#1E293B")
                else declaredFg
            } else {
                if (bgLum < 0.45) Color.WHITE else Color.parseColor("#1E293B")
            }
        }
        if (declaredFg != null) return declaredFg
        return if (isHeaderCell) Color.WHITE else Color.parseColor("#1E293B")
    }

    private fun parseColorSafe(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            fallback
        }
    }

    private fun parseColorNullable(hex: String?): Int? {
        if (hex.isNullOrBlank()) return null
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            null
        }
    }
}
