package com.HrshD1eux.DocLite.office.excel

import android.content.Context
import android.net.Uri
import com.HrshD1eux.DocLite.core.utils.UriResolver
import com.HrshD1eux.DocLite.models.Cell
import com.HrshD1eux.DocLite.models.CellFormat
import com.HrshD1eux.DocLite.models.NumberFormat
import com.HrshD1eux.DocLite.models.Sheet
import com.HrshD1eux.DocLite.models.SpreadsheetDocument
import com.HrshD1eux.DocLite.office.pdf.PasswordRequiredException
import com.opencsv.CSVReaderBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.hssf.record.crypto.Biff8EncryptionKey
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import org.apache.poi.poifs.filesystem.POIFSFileSystem
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DateUtil
import org.apache.poi.ss.usermodel.FormulaEvaluator
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class ExcelEngine(private val context: Context) {

    companion object {
        private val BUILTIN_DATE_FMT_IDS = setOf(14, 15, 16, 17, 18, 19, 20, 21, 22, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 45, 46, 47, 50, 51, 52, 53, 54, 55, 56, 57, 58)
        private const val EXCEL_UTC_EPOCH_OFFSET_MS = -2209161600000L // 1899-12-30T00:00:00Z

        private const val DEFAULT_STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>
  <fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="14" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""

        private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        fun writeInitialXlsx(destFile: File) {
            val cells = linkedMapOf(
                Sheet.getCellKey(0, 0) to Cell(0, 0, "Item"),
                Sheet.getCellKey(0, 1) to Cell(0, 1, "Quantity"),
                Sheet.getCellKey(0, 2) to Cell(0, 2, "Price"),
                Sheet.getCellKey(0, 3) to Cell(0, 3, "Total"),
                Sheet.getCellKey(1, 0) to Cell(1, 0, "Product A"),
                Sheet.getCellKey(1, 1) to Cell(1, 1, "10"),
                Sheet.getCellKey(1, 2) to Cell(1, 2, "15"),
                Sheet.getCellKey(1, 3) to Cell(1, 3, "=B2*C2", formula = "=B2*C2", evaluatedValue = "150"),
                Sheet.getCellKey(2, 0) to Cell(2, 0, "Product B"),
                Sheet.getCellKey(2, 1) to Cell(2, 1, "5"),
                Sheet.getCellKey(2, 2) to Cell(2, 2, "25"),
                Sheet.getCellKey(2, 3) to Cell(2, 3, "=B3*C3", formula = "=B3*C3", evaluatedValue = "125")
            )
            val doc = SpreadsheetDocument(
                title = destFile.name,
                fileUri = Uri.fromFile(destFile).toString(),
                sheets = listOf(Sheet(name = "Sheet1", rowCount = 40, colCount = 12, cells = cells))
            )
            destFile.outputStream().use { out ->
                writeCleanXlsxPackage(doc, out)
            }
        }

        private fun writeCleanXlsxPackage(document: SpreadsheetDocument, out: java.io.OutputStream) {
            val sharedStrings = mutableListOf<String>()
            val sharedIndex = HashMap<String, Int>()
            val sheetDataXmls = document.sheets.map { sheet ->
                buildSheetDataXml(sheet, dateXfIndex = 1, sharedStrings = sharedStrings, sharedIndex = sharedIndex)
            }

            ZipOutputStream(out.buffered()).use { zos ->
                fun putXml(name: String, xml: String) {
                    zos.putNextEntry(ZipEntry(name))
                    zos.write(xml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
                putXml("[Content_Types].xml", buildContentTypesXml(document.sheets.size, includeSharedStrings = true))
                putXml("_rels/.rels", ROOT_RELS_XML)
                putXml("xl/workbook.xml", buildWorkbookXml(document.sheets))
                putXml("xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(document.sheets.indices.map { "worksheets/sheet${it + 1}.xml" }))
                putXml("xl/styles.xml", DEFAULT_STYLES_XML)
                putXml("xl/sharedStrings.xml", buildSharedStringsXml(sharedStrings))
                sheetDataXmls.forEachIndexed { idx, sheetDataXml ->
                    val wsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">$sheetDataXml</worksheet>"""
                    putXml("xl/worksheets/sheet${idx + 1}.xml", wsXml)
                }
            }
        }

        private fun buildSheetDataXml(
            sheet: Sheet,
            dateXfIndex: Int,
            sharedStrings: MutableList<String>,
            sharedIndex: MutableMap<String, Int>
        ): String {
            if (sheet.cells.isEmpty()) return "<sheetData/>"

            val byRow = sortedMapOf<Int, MutableList<Cell>>()
            for (cell in sheet.cells.values) {
                if (cell.formula.isBlank() && cell.value.isBlank()) continue
                byRow.getOrPut(cell.row) { mutableListOf() }.add(cell)
            }
            if (byRow.isEmpty()) return "<sheetData/>"

            val sb = StringBuilder("<sheetData>")
            for ((rowIdx, rowCells) in byRow) {
                rowCells.sortBy { it.col }
                val rNum = rowIdx + 1
                sb.append("""<row r="$rNum">""")
                for (cell in rowCells) {
                    val colRef = Sheet.colIndexToName(cell.col) + rNum
                    if (cell.formula.startsWith("=")) {
                        val fExpr = escapeXml(cell.formula.substring(1))
                        val styleAttr = cell.styleId?.let { """ s="$it"""" } ?: ""
                        sb.append("""<c r="$colRef"$styleAttr><f>$fExpr</f>""")
                        if (cell.evaluatedValue.isNotBlank() && cell.evaluatedValue.toDoubleOrNull() != null) {
                            sb.append("""<v>${escapeXml(cell.evaluatedValue)}</v>""")
                        }
                        sb.append("</c>")
                    } else if (cell.format.numberFormat == NumberFormat.DATE || isIsoDateString(cell.value)) {
                        val serial = dateStringToExcelSerial(cell.value)
                        if (serial != null) {
                            sb.append("""<c r="$colRef" s="$dateXfIndex"><v>$serial</v></c>""")
                        } else {
                            appendSharedStringCell(sb, colRef, cell.value, cell.styleId, sharedStrings, sharedIndex)
                        }
                    } else if (cell.format.numberFormat == NumberFormat.BOOLEAN ||
                        cell.value.equals("true", ignoreCase = true) ||
                        cell.value.equals("false", ignoreCase = true)
                    ) {
                        val bVal = if (cell.value.equals("true", ignoreCase = true)) "1" else "0"
                        val styleAttr = cell.styleId?.let { """ s="$it"""" } ?: ""
                        sb.append("""<c r="$colRef" t="b"$styleAttr><v>$bVal</v></c>""")
                    } else {
                        val num = cell.value.toDoubleOrNull()
                        val isNumericLiteral = num != null &&
                            (!cell.value.startsWith("0") || cell.value == "0" || cell.value.startsWith("0."))
                        if (isNumericLiteral) {
                            val styleAttr = cell.styleId?.let { """ s="$it"""" } ?: ""
                            val formatted = if (num!! == num.toLong().toDouble() && kotlin.math.abs(num) < 9e15) {
                                num.toLong().toString()
                            } else {
                                cell.value
                            }
                            sb.append("""<c r="$colRef"$styleAttr><v>$formatted</v></c>""")
                        } else {
                            appendSharedStringCell(sb, colRef, cell.value, cell.styleId, sharedStrings, sharedIndex)
                        }
                    }
                }
                sb.append("</row>")
            }
            sb.append("</sheetData>")
            return sb.toString()
        }

        private fun appendSharedStringCell(
            sb: StringBuilder,
            colRef: String,
            text: String,
            styleId: Int?,
            sharedStrings: MutableList<String>,
            sharedIndex: MutableMap<String, Int>
        ) {
            val sIdx = sharedIndex.getOrPut(text) {
                val idx = sharedStrings.size
                sharedStrings.add(text)
                idx
            }
            val styleAttr = styleId?.let { """ s="$it"""" } ?: ""
            sb.append("""<c r="$colRef" t="s"$styleAttr><v>$sIdx</v></c>""")
        }

        private fun buildSharedStringsXml(strings: List<String>): String {
            val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${strings.size}" uniqueCount="${strings.size}">""")
            for (s in strings) {
                val preserve = if (s.startsWith(" ") || s.endsWith(" ")) """ xml:space="preserve"""" else ""
                sb.append("<si><t$preserve>${escapeXml(s)}</t></si>")
            }
            sb.append("</sst>")
            return sb.toString()
        }

        private fun buildWorkbookXml(sheets: List<Sheet>): String {
            val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
            sb.append("<sheets>")
            sheets.forEachIndexed { idx, sheet ->
                val cleanName = escapeXml(sheet.name.ifBlank { "Sheet${idx + 1}" }.take(31))
                sb.append("""<sheet name="$cleanName" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
            }
            sb.append("</sheets>")
            sb.append("""<calcPr calcId="191029" fullCalcOnLoad="1"/>""")
            sb.append("</workbook>")
            return sb.toString()
        }

        private fun buildWorkbookRelsXml(relativeSheetTargets: List<String>): String {
            val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            relativeSheetTargets.forEachIndexed { idx, relTarget ->
                sb.append("""<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="$relTarget"/>""")
            }
            val nextId = relativeSheetTargets.size + 1
            sb.append("""<Relationship Id="rId$nextId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
            sb.append("""<Relationship Id="rId${nextId + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>""")
            sb.append("</Relationships>")
            return sb.toString()
        }

        private fun buildContentTypesXml(sheetCount: Int, includeSharedStrings: Boolean): String {
            val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            sb.append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            sb.append("""<Default Extension="xml" ContentType="application/xml"/>""")
            sb.append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
            sb.append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
            if (includeSharedStrings) {
                sb.append("""<Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>""")
            }
            for (i in 1..sheetCount) {
                sb.append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            }
            sb.append("</Types>")
            return sb.toString()
        }

        private fun escapeXml(text: String): String {
            return text
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")
        }

        private fun isIsoDateString(str: String): Boolean {
            return str.trim().matches(Regex("""\d{4}-\d{2}-\d{2}"""))
        }

        private fun dateStringToExcelSerial(str: String): Long? {
            return try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    isLenient = false
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val date = sdf.parse(str.trim()) ?: return null
                (date.time - EXCEL_UTC_EPOCH_OFFSET_MS) / 86_400_000L
            } catch (_: Exception) {
                null
            }
        }

        private fun excelSerialToDateString(serial: Double): String {
            val adjusted = if (serial < 60.0) serial + 1.0 else serial
            val ms = EXCEL_UTC_EPOCH_OFFSET_MS + kotlin.math.round(adjusted * 86_400_000.0).toLong()
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            return sdf.format(java.util.Date(ms))
        }
    }

    suspend fun loadSpreadsheet(uri: Uri, password: String? = null): SpreadsheetDocument = withContext(Dispatchers.IO) {
        val fileName = getFileName(uri)
        val ext = fileName.substringAfterLast('.', "").lowercase()

        if (ext == "csv" || ext == "txt") {
            return@withContext loadCsv(uri, fileName)
        }

        val tempFile = File.createTempFile("xlsx_cache_", ".tmp", context.cacheDir)
        try {
            (UriResolver.openInputStream(context, uri)
                ?: throw java.io.FileNotFoundException("Could not open file: $fileName")).use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
            }

            if (!tempFile.exists() || tempFile.length() == 0L) {
                throw IllegalArgumentException("Spreadsheet file is empty or unreadable.")
            }

            if (isOle2File(tempFile)) {
                return@withContext loadLegacyXlsOrEncrypted(tempFile, fileName, uri.toString(), password)
            }

            return@withContext loadXlsxStreamingXml(tempFile, fileName, uri.toString())
        } finally {
            tempFile.delete()
        }
    }

    private fun isOle2File(file: File): Boolean {
        return try {
            file.inputStream().use { input ->
                val header = ByteArray(8)
                input.read(header) == 8 &&
                    header[0] == 0xD0.toByte() &&
                    header[1] == 0xCF.toByte() &&
                    header[2] == 0x11.toByte() &&
                    header[3] == 0xE0.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun loadLegacyXlsOrEncrypted(
        tempFile: File,
        fileName: String,
        uriString: String,
        password: String?
    ): SpreadsheetDocument {
        try {
            if (!password.isNullOrEmpty()) {
                Biff8EncryptionKey.setCurrentUserPassword(password)
            }
            POIFSFileSystem(tempFile, true).use { fs ->
                if (fs.root.hasEntry("EncryptedPackage")) {
                    throw PasswordRequiredException("This spreadsheet is password-protected. Please enter password.")
                }
                val wb = try {
                    HSSFWorkbook(fs)
                } catch (e: org.apache.poi.EncryptedDocumentException) {
                    if (password.isNullOrEmpty()) {
                        throw PasswordRequiredException("This spreadsheet is password-protected. Please enter password.")
                    } else {
                        throw PasswordRequiredException("Invalid password. Please try again.")
                    }
                }
                wb.use { hssf ->
                    val evaluator = hssf.creationHelper.createFormulaEvaluator()
                    val parsedSheets = mutableListOf<Sheet>()
                    for (i in 0 until hssf.numberOfSheets) {
                        val poiSheet = hssf.getSheetAt(i)
                        val cellsMap = mutableMapOf<String, Cell>()
                        var maxRow = 0
                        var maxCol = 0
                        for (row in poiSheet) {
                            maxRow = maxOf(maxRow, row.rowNum)
                            for (poiCell in row) {
                                maxCol = maxOf(maxCol, poiCell.columnIndex)
                                cellsMap[Sheet.getCellKey(row.rowNum, poiCell.columnIndex)] =
                                    extractHssfCellData(poiCell, evaluator, row.rowNum, poiCell.columnIndex)
                            }
                        }
                        parsedSheets.add(
                            Sheet(
                                name = poiSheet.sheetName ?: "Sheet${i + 1}",
                                rowCount = maxOf(maxRow + 10, 40),
                                colCount = maxOf(maxCol + 5, 12),
                                cells = cellsMap
                            )
                        )
                    }
                    return SpreadsheetDocument(
                        title = fileName,
                        fileUri = uriString,
                        sheets = parsedSheets.ifEmpty { listOf(Sheet(name = "Sheet1")) },
                        hasUnrecognizedElements = false
                    )
                }
            }
        } finally {
            Biff8EncryptionKey.setCurrentUserPassword(null)
        }
    }

    private fun extractHssfCellData(
        poiCell: org.apache.poi.ss.usermodel.Cell,
        evaluator: FormulaEvaluator,
        row: Int,
        col: Int
    ): Cell {
        var value = ""
        var formula = ""
        var evaluatedValue = ""
        var cellFormat = CellFormat()

        when (poiCell.cellType) {
            CellType.STRING -> value = poiCell.stringCellValue
            CellType.NUMERIC -> {
                if (DateUtil.isCellDateFormatted(poiCell)) {
                    val date = poiCell.dateCellValue
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    value = if (date != null) sdf.format(date) else ""
                    evaluatedValue = value
                    cellFormat = cellFormat.copy(numberFormat = NumberFormat.DATE)
                } else {
                    val num = poiCell.numericCellValue
                    value = if (num == num.toLong().toDouble()) num.toLong().toString() else num.toString()
                    evaluatedValue = value
                    cellFormat = cellFormat.copy(numberFormat = NumberFormat.NUMBER)
                }
            }
            CellType.BOOLEAN -> {
                value = if (poiCell.booleanCellValue) "TRUE" else "FALSE"
                evaluatedValue = value
                cellFormat = cellFormat.copy(numberFormat = NumberFormat.BOOLEAN)
            }
            CellType.FORMULA -> {
                formula = "=" + poiCell.cellFormula
                value = formula
                try {
                    val eval = evaluator.evaluate(poiCell)
                    evaluatedValue = when (eval.cellType) {
                        CellType.STRING -> eval.stringValue
                        CellType.NUMERIC -> {
                            val num = eval.numberValue
                            if (num == num.toLong().toDouble()) num.toLong().toString() else num.toString()
                        }
                        CellType.BOOLEAN -> if (eval.booleanValue) "TRUE" else "FALSE"
                        else -> ""
                    }
                } catch (_: Exception) {
                    evaluatedValue = "#ERROR!"
                }
            }
            else -> {}
        }

        return Cell(row = row, col = col, value = value, formula = formula, evaluatedValue = evaluatedValue, format = cellFormat)
    }

    private fun loadXlsxStreamingXml(tempFile: File, fileName: String, uriString: String): SpreadsheetDocument {
        val zipFile = try {
            ZipFile(tempFile)
        } catch (e: Exception) {
            throw IllegalArgumentException("Unsupported or corrupted spreadsheet format. The file is not a valid Excel document.", e)
        }

        zipFile.use { zip ->
            val workbookEntry = findZipEntryIgnoreCase(zip, "xl/workbook.xml")
                ?: throw IllegalArgumentException("Unsupported or corrupted spreadsheet format: missing xl/workbook.xml")

            val sharedStrings = findZipEntryIgnoreCase(zip, "xl/sharedStrings.xml")?.let { entry ->
                zip.getInputStream(entry).use { parseSharedStringsStreaming(it) }
            } ?: emptyList()

            val (xfNumFmtIds, customFmts) = findZipEntryIgnoreCase(zip, "xl/styles.xml")?.let { entry ->
                zip.getInputStream(entry).use { parseStylesStreaming(it) }
            } ?: (emptyList<Int>() to emptyMap())

            val relsMap = findZipEntryIgnoreCase(zip, "xl/_rels/workbook.xml.rels")?.let { entry ->
                zip.getInputStream(entry).use { parseWorkbookRels(it) }
            } ?: emptyMap()

            val workbookSheets = zip.getInputStream(workbookEntry).use { parseWorkbookSheetList(it, relsMap) }
            val sheetDefs = workbookSheets.ifEmpty {
                zip.entries().asSequence()
                    .filter { it.name.replace('\\', '/').contains("worksheets/sheet", ignoreCase = true) && it.name.endsWith(".xml", ignoreCase = true) }
                    .sortedBy { it.name }
                    .mapIndexed { idx, ze -> "Sheet${idx + 1}" to ze.name.replace('\\', '/') }
                    .toList()
            }

            val formulaEngine = FormulaEngine()
            val parsedSheets = sheetDefs.mapIndexed { idx, (sheetName, sheetPath) ->
                val entry = findZipEntryIgnoreCase(zip, sheetPath)
                if (entry == null) {
                    Sheet(name = sheetName, rowCount = 40, colCount = 12, sheetZipPath = sheetPath)
                } else {
                    zip.getInputStream(entry).use { stream ->
                        parseWorksheetStreaming(
                            stream = stream,
                            sheetName = sheetName,
                            sheetZipPath = entry.name.replace('\\', '/'),
                            sharedStrings = sharedStrings,
                            xfNumFmtIds = xfNumFmtIds,
                            customFmts = customFmts,
                            formulaEngine = formulaEngine
                        )
                    }
                }
            }

            return SpreadsheetDocument(
                title = fileName,
                fileUri = uriString,
                sheets = parsedSheets.ifEmpty { listOf(Sheet(name = "Sheet1")) },
                hasUnrecognizedElements = false
            )
        }
    }

    private fun parseSharedStringsStreaming(stream: InputStream): List<String> {
        val result = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(stream, "UTF-8")
        var ev = parser.eventType
        var insideSi = false
        var insideT = false
        var skipPhonetic = false
        val sb = StringBuilder()

        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    when (parser.name?.substringAfterLast(':')) {
                        "si" -> { insideSi = true; sb.clear() }
                        "rPh" -> if (insideSi) skipPhonetic = true
                        "t" -> if (insideSi && !skipPhonetic) insideT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideSi && insideT && !skipPhonetic) {
                        sb.append(parser.text ?: "")
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name?.substringAfterLast(':')) {
                        "t" -> insideT = false
                        "rPh" -> skipPhonetic = false
                        "si" -> {
                            result.add(sb.toString())
                            insideSi = false
                        }
                    }
                }
            }
            ev = parser.next()
        }
        return result
    }

    private fun parseStylesStreaming(stream: InputStream): Pair<List<Int>, Map<Int, String>> {
        val customFmts = mutableMapOf<Int, String>()
        val xfNumFmtIds = mutableListOf<Int>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(stream, "UTF-8")
        var ev = parser.eventType
        var inCellXfs = false

        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    when (parser.name?.substringAfterLast(':')) {
                        "numFmt" -> {
                            val id = getAttrIgnoreNs(parser, "numFmtId")?.toIntOrNull()
                            val code = getAttrIgnoreNs(parser, "formatCode")
                            if (id != null && code != null) customFmts[id] = code
                        }
                        "cellXfs" -> inCellXfs = true
                        "xf" -> {
                            if (inCellXfs) {
                                xfNumFmtIds.add(getAttrIgnoreNs(parser, "numFmtId")?.toIntOrNull() ?: 0)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name?.substringAfterLast(':') == "cellXfs") inCellXfs = false
                }
            }
            ev = parser.next()
        }
        return xfNumFmtIds to customFmts
    }

    private fun parseWorkbookRels(stream: InputStream): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(stream, "UTF-8")
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && parser.name?.substringAfterLast(':') == "Relationship") {
                val id = getAttrIgnoreNs(parser, "Id")
                val target = getAttrIgnoreNs(parser, "Target")
                if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                    val norm = when {
                        target.startsWith("/xl/") -> target.removePrefix("/")
                        target.startsWith("xl/") -> target
                        else -> "xl/${target.trimStart('/')}"
                    }
                    map[id] = norm
                }
            }
            ev = parser.next()
        }
        return map
    }

    private fun parseWorkbookSheetList(stream: InputStream, relsMap: Map<String, String>): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(stream, "UTF-8")
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && parser.name?.substringAfterLast(':') == "sheet") {
                val name = getAttrIgnoreNs(parser, "name") ?: "Sheet${list.size + 1}"
                val rId = getAttrIgnoreNs(parser, "id")
                val target = rId?.let { relsMap[it] } ?: "xl/worksheets/sheet${list.size + 1}.xml"
                list.add(name to target)
            }
            ev = parser.next()
        }
        return list
    }

    private fun isDateNumFmt(numFmtId: Int, customFmts: Map<Int, String>): Boolean {
        if (numFmtId in BUILTIN_DATE_FMT_IDS) return true
        val code = customFmts[numFmtId] ?: return false
        val stripped = code
            .replace(Regex("""\[[^\]]*]"""), "")
            .replace(Regex(""""[^"]*""""), "")
            .lowercase()
        return stripped.contains("yy") || (stripped.contains("d") && stripped.contains("m"))
    }

    private fun parseWorksheetStreaming(
        stream: InputStream,
        sheetName: String,
        sheetZipPath: String,
        sharedStrings: List<String>,
        xfNumFmtIds: List<Int>,
        customFmts: Map<Int, String>,
        formulaEngine: FormulaEngine
    ): Sheet {
        val cellsMap = mutableMapOf<String, Cell>()
        var maxRow = 0
        var maxCol = 0

        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(stream, "UTF-8")

        var ev = parser.eventType
        var currentRow = -1
        var currentCol = -1
        var cellRow = 0
        var cellCol = 0
        var cellTypeAttr: String? = null
        var cellStyleIdx: Int? = null
        var insideCell = false
        var insideF = false
        var insideV = false
        var insideIs = false
        var insideT = false
        val fBuf = StringBuilder()
        val vBuf = StringBuilder()
        val isBuf = StringBuilder()

        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    when (parser.name?.substringAfterLast(':')) {
                        "row" -> {
                            val rAttr = getAttrIgnoreNs(parser, "r")?.toIntOrNull()
                            currentRow = if (rAttr != null && rAttr > 0) rAttr - 1 else currentRow + 1
                            currentCol = -1
                        }
                        "c" -> {
                            insideCell = true
                            val rRef = getAttrIgnoreNs(parser, "r")
                            val coords = rRef?.let { Sheet.cellNameToCoords(it) }
                            if (coords != null) {
                                cellRow = coords.first
                                cellCol = coords.second
                                currentRow = cellRow
                                currentCol = cellCol
                            } else {
                                cellRow = currentRow.coerceAtLeast(0)
                                cellCol = currentCol + 1
                                currentCol = cellCol
                            }
                            cellTypeAttr = getAttrIgnoreNs(parser, "t")
                            cellStyleIdx = getAttrIgnoreNs(parser, "s")?.toIntOrNull()
                            fBuf.clear()
                            vBuf.clear()
                            isBuf.clear()
                            insideF = false
                            insideV = false
                            insideIs = false
                            insideT = false
                        }
                        "f" -> if (insideCell) insideF = true
                        "v" -> if (insideCell) insideV = true
                        "is" -> if (insideCell) insideIs = true
                        "t" -> if (insideIs) insideT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    val txt = parser.text ?: ""
                    if (insideF) fBuf.append(txt)
                    else if (insideV) vBuf.append(txt)
                    else if (insideT && insideIs) isBuf.append(txt)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name?.substringAfterLast(':')) {
                        "f" -> insideF = false
                        "v" -> insideV = false
                        "t" -> insideT = false
                        "is" -> insideIs = false
                        "c" -> {
                            if (insideCell) {
                                insideCell = false
                                val hasFormula = fBuf.isNotEmpty()
                                val rawV = vBuf.toString()
                                var value = ""
                                var formula = ""
                                var evaluatedValue = ""
                                var fmt = CellFormat()

                                if (hasFormula) {
                                    formula = "=" + fBuf.toString()
                                    value = formula
                                    evaluatedValue = when (cellTypeAttr) {
                                        "b" -> if (rawV == "1" || rawV.equals("true", true)) "TRUE" else "FALSE"
                                        "str", "s" -> rawV
                                        else -> {
                                            val d = rawV.toDoubleOrNull()
                                            if (d != null && d == d.toLong().toDouble() && kotlin.math.abs(d) < 9e15) {
                                                d.toLong().toString()
                                            } else rawV
                                        }
                                    }
                                } else {
                                    when (cellTypeAttr) {
                                        "s" -> {
                                            val sIdx = rawV.toIntOrNull()
                                            value = if (sIdx != null) sharedStrings.getOrElse(sIdx) { "" } else ""
                                        }
                                        "inlineStr" -> value = isBuf.toString()
                                        "str", "e" -> value = rawV
                                        "b" -> {
                                            value = if (rawV == "1" || rawV.equals("true", true)) "TRUE" else "FALSE"
                                            evaluatedValue = value
                                            fmt = fmt.copy(numberFormat = NumberFormat.BOOLEAN)
                                        }
                                        else -> {
                                            if (rawV.isNotEmpty()) {
                                                val num = rawV.toDoubleOrNull()
                                                val numFmtId = cellStyleIdx?.let { xfNumFmtIds.getOrNull(it) } ?: 0
                                                if (num != null && isDateNumFmt(numFmtId, customFmts)) {
                                                    value = excelSerialToDateString(num)
                                                    evaluatedValue = value
                                                    fmt = fmt.copy(numberFormat = NumberFormat.DATE)
                                                } else if (num != null) {
                                                    value = if (num == num.toLong().toDouble() && kotlin.math.abs(num) < 9e15) {
                                                        num.toLong().toString()
                                                    } else {
                                                        num.toString()
                                                    }
                                                    evaluatedValue = value
                                                    fmt = fmt.copy(numberFormat = NumberFormat.NUMBER)
                                                } else {
                                                    value = rawV
                                                }
                                            }
                                        }
                                    }
                                }

                                if (value.isNotEmpty() || formula.isNotEmpty()) {
                                    maxRow = maxOf(maxRow, cellRow)
                                    maxCol = maxOf(maxCol, cellCol)
                                    cellsMap[Sheet.getCellKey(cellRow, cellCol)] = Cell(
                                        row = cellRow,
                                        col = cellCol,
                                        value = value,
                                        formula = formula,
                                        evaluatedValue = evaluatedValue,
                                        format = fmt,
                                        styleId = cellStyleIdx
                                    )
                                }
                            }
                        }
                    }
                }
            }
            ev = parser.next()
        }

        val initialSheet = Sheet(
            name = sheetName,
            rowCount = maxOf(maxRow + 10, 40),
            colCount = maxOf(maxCol + 5, 12),
            cells = cellsMap,
            sheetZipPath = sheetZipPath
        )

        // Populate missing cached values for formulas using DocLite FormulaEngine
        val formulaKeysToEval = cellsMap.entries.filter { it.value.formula.startsWith("=") && it.value.evaluatedValue.isBlank() }
        if (formulaKeysToEval.isNotEmpty()) {
            val updated = cellsMap.toMutableMap()
            for ((k, c) in formulaKeysToEval) {
                val res = formulaEngine.evaluateFormula(c.formula, initialSheet)
                updated[k] = c.copy(evaluatedValue = res)
            }
            return initialSheet.copy(cells = updated)
        }
        return initialSheet
    }

    private fun loadCsv(uri: Uri, fileName: String): SpreadsheetDocument {
        val cellsMap = mutableMapOf<String, Cell>()
        var maxRow = 0
        var maxCol = 0

        (UriResolver.openInputStream(context, uri)
            ?: throw java.io.FileNotFoundException("Could not open CSV file: $fileName")).use { inputStream ->
            val csvReader = CSVReaderBuilder(InputStreamReader(inputStream)).build()
            var rowIdx = 0
            var line: Array<String>? = csvReader.readNext()
            while (line != null) {
                maxRow = maxOf(maxRow, rowIdx)
                line.forEachIndexed { colIdx, text ->
                    maxCol = maxOf(maxCol, colIdx)
                    val key = Sheet.getCellKey(rowIdx, colIdx)
                    cellsMap[key] = Cell(
                        row = rowIdx,
                        col = colIdx,
                        value = text,
                        formula = if (text.startsWith("=")) text else "",
                        evaluatedValue = if (!text.startsWith("=")) text else ""
                    )
                }
                rowIdx++
                line = csvReader.readNext()
            }
        }

        val sheet = Sheet(
            name = "CSV Data",
            rowCount = maxOf(maxRow + 10, 40),
            colCount = maxOf(maxCol + 5, 12),
            cells = cellsMap
        )
        return SpreadsheetDocument(
            title = fileName,
            fileUri = uri.toString(),
            sheets = listOf(sheet),
            hasUnrecognizedElements = false
        )
    }

    suspend fun saveSpreadsheet(uri: Uri, document: SpreadsheetDocument): Boolean = withContext(Dispatchers.IO) {
        val fileName = getFileName(uri)
        val ext = fileName.substringAfterLast('.', "").lowercase()

        if (ext == "csv" || ext == "txt") {
            return@withContext saveCsv(uri, document)
        }

        val existingZipTemp = copyExistingXlsxZipToTemp(uri)
        return@withContext try {
            if (existingZipTemp != null) {
                saveSpreadsheetViaDeltaZip(existingZipTemp, uri, document)
            } else {
                val baos = ByteArrayOutputStream()
                writeCleanXlsxPackage(document, baos)
                val bytes = baos.toByteArray()
                (UriResolver.openOutputStream(context, uri) ?: return@withContext false).use { out ->
                    out.write(bytes)
                }
                true
            }
        } catch (e: OutOfMemoryError) {
            e.printStackTrace()
            false
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            existingZipTemp?.delete()
        }
    }

    private fun saveCsv(uri: Uri, document: SpreadsheetDocument): Boolean {
        return try {
            val outputStream = if (uri.scheme == "file") {
                FileOutputStream(File(uri.path ?: ""))
            } else {
                context.contentResolver.openOutputStream(uri, "wt")
            }
            outputStream?.use { stream ->
                val writer = stream.bufferedWriter()
                val sheet = document.sheets.firstOrNull() ?: Sheet("Sheet1")
                for (r in 0 until sheet.rowCount) {
                    val rowValues = (0 until sheet.colCount).map { c ->
                        val cell = sheet.getCell(r, c)
                        val str = if (cell.formula.isNotEmpty()) cell.formula else cell.value
                        if (str.contains(",") || str.contains("\"") || str.contains("\n")) {
                            "\"${str.replace("\"", "\"\"")}\""
                        } else str
                    }
                    if (rowValues.any { it.isNotEmpty() }) {
                        writer.write(rowValues.joinToString(","))
                        writer.newLine()
                    }
                }
                writer.flush()
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun copyExistingXlsxZipToTemp(targetUri: Uri): File? {
        return try {
            val tmp = File.createTempFile("xlsx_src_", ".zip", context.cacheDir)
            val copied = UriResolver.openInputStream(context, targetUri)?.use { input ->
                tmp.outputStream().use { out -> input.copyTo(out) }
                true
            } ?: false
            if (!copied || tmp.length() < 32L) {
                tmp.delete()
                return null
            }
            ZipFile(tmp).use { zf ->
                if (findZipEntryIgnoreCase(zf, "xl/workbook.xml") == null) {
                    tmp.delete()
                    return null
                }
            }
            tmp
        } catch (_: Throwable) {
            null
        }
    }

    private fun saveSpreadsheetViaDeltaZip(sourceZipFile: File, targetUri: Uri, document: SpreadsheetDocument): Boolean {
        val baos = ByteArrayOutputStream()
        ZipFile(sourceZipFile).use { srcZip ->
            val existingStylesEntry = findZipEntryIgnoreCase(srcZip, "xl/styles.xml")
            val existingStylesXml = existingStylesEntry?.let {
                srcZip.getInputStream(it).bufferedReader(Charsets.UTF_8).use { r -> r.readText() }
            }
            val (updatedStylesXml, dateXfIdx) = ensureDateStyleInXml(existingStylesXml)

            val sharedStrings = mutableListOf<String>()
            val sharedIndex = HashMap<String, Int>()
            val resolvedSheetPaths = document.sheets.mapIndexed { idx, sheet ->
                val rawPath = sheet.sheetZipPath?.replace('\\', '/')?.trimStart('/')
                if (!rawPath.isNullOrBlank() && rawPath.startsWith("xl/", ignoreCase = true)) rawPath
                else "xl/worksheets/sheet${idx + 1}.xml"
            }

            val patchedSheetBytes = document.sheets.mapIndexed { idx, sheet ->
                val path = resolvedSheetPaths[idx]
                val sheetDataXml = buildSheetDataXml(sheet, dateXfIdx, sharedStrings, sharedIndex)
                val existingEntry = findZipEntryIgnoreCase(srcZip, path)
                val fullXml = if (existingEntry != null) {
                    val originalXml = srcZip.getInputStream(existingEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    spliceSheetDataIntoWorksheetXml(originalXml, sheetDataXml)
                } else {
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">$sheetDataXml</worksheet>"""
                }
                path to fullXml.toByteArray(Charsets.UTF_8)
            }.toMap()

            val relTargets = resolvedSheetPaths.map { p ->
                if (p.startsWith("xl/", ignoreCase = true)) p.substring(3) else p
            }
            val managedPathsLower = buildSet {
                add("xl/workbook.xml")
                add("xl/_rels/workbook.xml.rels")
                add("xl/sharedstrings.xml")
                add("xl/styles.xml")
                add("[content_types].xml")
                add("xl/calcchain.xml")
                resolvedSheetPaths.forEach { add(it.lowercase()) }
            }

            ZipOutputStream(baos).use { zos ->
                val entries = srcZip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val norm = entry.name.replace('\\', '/').trimStart('/')
                    if (norm.lowercase() in managedPathsLower) continue
                    zos.putNextEntry(ZipEntry(entry.name))
                    if (!entry.isDirectory) {
                        srcZip.getInputStream(entry).use { it.copyTo(zos) }
                    }
                    zos.closeEntry()
                }

                // Write updated Content Types preserving non-worksheet overrides while ensuring all current sheets exist
                val origCtXml = findZipEntryIgnoreCase(srcZip, "[Content_Types].xml")?.let {
                    srcZip.getInputStream(it).bufferedReader(Charsets.UTF_8).use { r -> r.readText() }
                }
                val finalCtXml = mergeContentTypesXml(origCtXml, resolvedSheetPaths)
                zos.putNextEntry(ZipEntry("[Content_Types].xml"))
                zos.write(finalCtXml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("xl/workbook.xml"))
                zos.write(buildWorkbookXml(document.sheets).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
                zos.write(buildWorkbookRelsXml(relTargets).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("xl/styles.xml"))
                zos.write(updatedStylesXml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
                zos.write(buildSharedStringsXml(sharedStrings).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                patchedSheetBytes.forEach { (path, bytes) ->
                    zos.putNextEntry(ZipEntry(path))
                    zos.write(bytes)
                    zos.closeEntry()
                }
            }
        }

        val outBytes = baos.toByteArray()
        (UriResolver.openOutputStream(context, targetUri) ?: return false).use { out ->
            out.write(outBytes)
        }
        return true
    }

    private fun ensureDateStyleInXml(existingStylesXml: String?): Pair<String, Int> {
        if (existingStylesXml.isNullOrBlank()) return DEFAULT_STYLES_XML to 1
        try {
            val (xfIds, customFmts) = parseStylesStreaming(existingStylesXml.byteInputStream(Charsets.UTF_8))
            val existingDateIdx = xfIds.indexOfFirst { isDateNumFmt(it, customFmts) }
            if (existingDateIdx >= 0) return existingStylesXml to existingDateIdx

            val closeTag = "</cellXfs>"
            val closeIdx = existingStylesXml.indexOf(closeTag)
            if (closeIdx != -1) {
                val dateXfTag = """<xf numFmtId="14" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>"""
                val newCount = xfIds.size + 1
                val beforeClose = existingStylesXml.substring(0, closeIdx)
                val updatedBefore = beforeClose.replace(
                    Regex("""(<cellXfs\b[^>]*\bcount=")(\d+)(")"""),
                    "$1$newCount$3"
                )
                return updatedBefore + dateXfTag + existingStylesXml.substring(closeIdx) to xfIds.size
            }
        } catch (_: Exception) {}
        return existingStylesXml to 0
    }

    private fun spliceSheetDataIntoWorksheetXml(originalXml: String, newSheetDataXml: String): String {
        val openIdx = originalXml.indexOf("<sheetData")
        if (openIdx != -1) {
            val tagCloseIdx = originalXml.indexOf('>', openIdx)
            if (tagCloseIdx != -1) {
                if (originalXml[tagCloseIdx - 1] == '/') {
                    return originalXml.substring(0, openIdx) + newSheetDataXml + originalXml.substring(tagCloseIdx + 1)
                }
                val endTag = "</sheetData>"
                val endIdx = originalXml.indexOf(endTag, tagCloseIdx)
                if (endIdx != -1) {
                    return originalXml.substring(0, openIdx) + newSheetDataXml + originalXml.substring(endIdx + endTag.length)
                }
            }
        }
        val wsEnd = originalXml.lastIndexOf("</worksheet>")
        return if (wsEnd != -1) {
            originalXml.substring(0, wsEnd) + newSheetDataXml + originalXml.substring(wsEnd)
        } else {
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">$newSheetDataXml</worksheet>"""
        }
    }

    private fun mergeContentTypesXml(origCtXml: String?, sheetPaths: List<String>): String {
        if (origCtXml.isNullOrBlank() || !origCtXml.contains("</Types>")) {
            return buildContentTypesXml(sheetPaths.size, includeSharedStrings = true)
        }
        var updated = origCtXml
        val endIdx = updated.lastIndexOf("</Types>")
        val extraOverrides = StringBuilder()
        if (!updated.contains("/xl/sharedStrings.xml", ignoreCase = true)) {
            extraOverrides.append("""<Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>""")
        }
        sheetPaths.forEach { sp ->
            val partName = if (sp.startsWith("/")) sp else "/$sp"
            if (!updated.contains(partName, ignoreCase = true)) {
                extraOverrides.append("""<Override PartName="$partName" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            }
        }
        return if (extraOverrides.isNotEmpty()) {
            updated.substring(0, endIdx) + extraOverrides.toString() + updated.substring(endIdx)
        } else {
            updated
        }
    }

    private fun findZipEntryIgnoreCase(zip: ZipFile, path: String): ZipEntry? {
        return zip.getEntry(path) ?: zip.entries().asSequence().firstOrNull {
            it.name.replace('\\', '/').trimStart('/').equals(path, ignoreCase = true)
        }
    }

    private fun getAttrIgnoreNs(parser: XmlPullParser, localName: String): String? {
        for (i in 0 until parser.attributeCount) {
            if (parser.getAttributeName(i).substringAfterLast(':').equals(localName, ignoreCase = true)) {
                return parser.getAttributeValue(i)
            }
        }
        return null
    }

    private fun getFileName(uri: Uri): String {
        return UriResolver.getDisplayName(context, uri, "spreadsheet.xlsx")
    }
}
