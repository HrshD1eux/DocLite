package com.HrshD1eux.DocLite.office.powerpoint

import android.content.Context
import android.net.Uri
import com.HrshD1eux.DocLite.core.utils.UriResolver
import com.HrshD1eux.DocLite.models.ElementType
import com.HrshD1eux.DocLite.models.PresentationDocument
import com.HrshD1eux.DocLite.models.Slide
import com.HrshD1eux.DocLite.models.SlideElement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.StringReader
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class PowerPointEngine(private val context: Context) {

    companion object {
        private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

        private const val THEME1_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="DocLite Theme">
  <a:themeElements>
    <a:clrScheme name="Office">
      <a:dk1><a:sysClr val="windowText" lastClr="000000"/></a:dk1>
      <a:lt1><a:sysClr val="window" lastClr="FFFFFF"/></a:lt1>
      <a:dk2><a:srgbClr val="1F497D"/></a:dk2>
      <a:lt2><a:srgbClr val="EEECE1"/></a:lt2>
      <a:accent1><a:srgbClr val="4F81BD"/></a:accent1>
      <a:accent2><a:srgbClr val="C0504D"/></a:accent2>
      <a:accent3><a:srgbClr val="9BBB59"/></a:accent3>
      <a:accent4><a:srgbClr val="8064A2"/></a:accent4>
      <a:accent5><a:srgbClr val="4BACC6"/></a:accent5>
      <a:accent6><a:srgbClr val="F79646"/></a:accent6>
      <a:hlink><a:srgbClr val="0000FF"/></a:hlink>
      <a:folHlink><a:srgbClr val="800080"/></a:folHlink>
    </a:clrScheme>
    <a:fontScheme name="Office"><a:majorFont><a:latin typeface="Calibri"/></a:majorFont><a:minorFont><a:latin typeface="Calibri"/></a:minorFont></a:fontScheme>
    <a:fmtScheme name="Office"><a:fillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:fillStyleLst><a:lnStyleLst><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln></a:lnStyleLst><a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst><a:bgFillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme>
  </a:themeElements>
</a:theme>"""

        private const val SLIDE_MASTER_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
  <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
  <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
</p:sldMaster>"""

        private const val SLIDE_MASTER_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
</Relationships>"""

        private const val SLIDE_LAYOUT_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
</p:sldLayout>"""

        private const val SLIDE_LAYOUT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
</Relationships>"""

        fun writeInitialPptx(destFile: File, title: String) {
            val doc = PresentationDocument(
                title = destFile.name,
                fileUri = Uri.fromFile(destFile).toString(),
                slides = listOf(
                    Slide(
                        slideNumber = 1,
                        title = title,
                        elements = listOf(
                            SlideElement(type = ElementType.TITLE, textContent = title, fontSizeSp = 28f),
                            SlideElement(type = ElementType.BODY_TEXT, textContent = "Welcome to your new DocLite presentation deck.", fontSizeSp = 18f)
                        )
                    )
                )
            )
            destFile.outputStream().use { out ->
                writeCleanPptxPackage(doc, out)
            }
        }

        private fun writeCleanPptxPackage(document: PresentationDocument, out: OutputStream) {
            ZipOutputStream(out.buffered()).use { zos ->
                fun putXml(path: String, xml: String) {
                    zos.putNextEntry(ZipEntry(path))
                    zos.write(xml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
                putXml("[Content_Types].xml", buildContentTypesXml(document.slides.size))
                putXml("_rels/.rels", ROOT_RELS_XML)
                putXml("ppt/theme/theme1.xml", THEME1_XML)
                putXml("ppt/slideMasters/slideMaster1.xml", SLIDE_MASTER_XML)
                putXml("ppt/slideMasters/_rels/slideMaster1.xml.rels", SLIDE_MASTER_RELS_XML)
                putXml("ppt/slideLayouts/slideLayout1.xml", SLIDE_LAYOUT_XML)
                putXml("ppt/slideLayouts/_rels/slideLayout1.xml.rels", SLIDE_LAYOUT_RELS_XML)
                putXml("ppt/presentation.xml", buildPresentationXml(document.slides.size))
                putXml("ppt/_rels/presentation.xml.rels", buildPresentationRelsXml(document.slides.indices.map { "slides/slide${it + 1}.xml" }))
                document.slides.forEachIndexed { idx, slide ->
                    val sNum = idx + 1
                    putXml("ppt/slides/slide$sNum.xml", buildSlideXml(slide))
                    putXml("ppt/slides/_rels/slide$sNum.xml.rels", buildSlideRelsXml("../slideLayouts/slideLayout1.xml"))
                }
            }
        }

        private fun buildSlideXml(slide: Slide): String {
            val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">""")
            sb.append("""<p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/>""")
            var nextId = 2
            var yEmu = 457200L
            for (elem in slide.elements) {
                if (elem.textContent.isBlank()) continue
                sb.append(buildShapeXml(elem, shapeIdNum = nextId++, yEmu = yEmu))
                yEmu += if (elem.type == ElementType.TITLE) 1200000L else 1800000L
            }
            sb.append("""</p:spTree></p:cSld></p:sld>""")
            return sb.toString()
        }

        private fun buildShapeXml(elem: SlideElement, shapeIdNum: Int, yEmu: Long): String {
            val hEmu = if (elem.type == ElementType.TITLE) 1000000L else 2200000L
            val szHundredths = (elem.fontSizeSp.coerceIn(10f, 64f) * 100).toInt()
            val phTag = when (elem.type) {
                ElementType.TITLE -> """<p:ph type="title"/>"""
                ElementType.SUBTITLE -> """<p:ph type="subTitle"/>"""
                else -> ""
            }
            val lines = elem.textContent.split('\n')
            val paragraphsXml = lines.joinToString("") { line ->
                """<a:p><a:r><a:rPr lang="en-US" sz="$szHundredths" dirty="0"/><a:t>${escapeXml(line)}</a:t></a:r></a:p>"""
            }
            return """<p:sp><p:nvSpPr><p:cNvPr id="$shapeIdNum" name="TextBox $shapeIdNum"/><p:cNvSpPr txBox="1"/><p:nvPr>$phTag</p:nvPr></p:nvSpPr><p:spPr><a:xfrm><a:off x="457200" y="$yEmu"/><a:ext cx="8229600" cy="$hEmu"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr><p:txBody><a:bodyPr wrap="square"/><a:lstStyle/>$paragraphsXml</p:txBody></p:sp>"""
        }

        private fun buildPresentationXml(slideCount: Int): String {
            val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">""")
            sb.append("""<p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rIdMaster1"/></p:sldMasterIdLst>""")
            sb.append("<p:sldIdLst>")
            for (i in 1..slideCount) {
                sb.append("""<p:sldId id="${255 + i}" r:id="rIdSlide$i"/>""")
            }
            sb.append("</p:sldIdLst>")
            sb.append("""<p:sldSz cx="9144000" cy="6858000" type="screen4x3"/><p:notesSz cx="6858000" cy="9144000"/>""")
            sb.append("</p:presentation>")
            return sb.toString()
        }

        private fun buildPresentationRelsXml(relativeSlideTargets: List<String>): String {
            val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            sb.append("""<Relationship Id="rIdMaster1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>""")
            sb.append("""<Relationship Id="rIdTheme1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="theme/theme1.xml"/>""")
            relativeSlideTargets.forEachIndexed { idx, target ->
                sb.append("""<Relationship Id="rIdSlide${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="$target"/>""")
            }
            sb.append("</Relationships>")
            return sb.toString()
        }

        private fun buildSlideRelsXml(layoutRelativeTarget: String): String {
            return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="$layoutRelativeTarget"/>
</Relationships>"""
        }

        private fun buildContentTypesXml(slideCount: Int): String {
            val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            sb.append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            sb.append("""<Default Extension="xml" ContentType="application/xml"/>""")
            sb.append("""<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
            sb.append("""<Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>""")
            sb.append("""<Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>""")
            sb.append("""<Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>""")
            for (i in 1..slideCount) {
                sb.append("""<Override PartName="/ppt/slides/slide$i.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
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
    }

    suspend fun loadPresentation(uri: Uri): PresentationDocument = withContext(Dispatchers.IO) {
        val fileName = getFileName(uri)
        val ext = fileName.substringAfterLast('.', "").lowercase()

        if (ext == "ppt") {
            throw UnsupportedOperationException("Legacy PowerPoint 97-2003 (.ppt) format is not supported. Please convert to .pptx.")
        }

        val tempFile = File.createTempFile("pptx_cache_", ".tmp", context.cacheDir)
        try {
            (UriResolver.openInputStream(context, uri)
                ?: throw java.io.FileNotFoundException("Could not open file: $fileName")).use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
            }

            if (!tempFile.exists() || tempFile.length() == 0L) {
                throw IllegalArgumentException("The PowerPoint file is empty or unreadable.")
            }

            val zipFile = try {
                ZipFile(tempFile)
            } catch (e: Exception) {
                throw IllegalArgumentException("Unsupported or corrupted PowerPoint format. The file is not a valid .pptx document.", e)
            }

            zipFile.use { zip ->
                val presEntry = findZipEntryIgnoreCase(zip, "ppt/presentation.xml")
                    ?: throw IllegalArgumentException("Unsupported or corrupted PowerPoint format. Missing ppt/presentation.xml.")

                val relsMap = findZipEntryIgnoreCase(zip, "ppt/_rels/presentation.xml.rels")?.let { entry ->
                    zip.getInputStream(entry).use { parsePresentationRels(it) }
                } ?: emptyMap()

                val orderedSlidePaths = zip.getInputStream(presEntry).use { parseOrderedSlidePaths(it, relsMap) }
                    .ifEmpty {
                        zip.entries().asSequence()
                            .filter { it.name.replace('\\', '/').matches(Regex("""^ppt/slides/slide\d+\.xml$""", RegexOption.IGNORE_CASE)) }
                            .sortedBy { it.name.filter(Char::isDigit).toIntOrNull() ?: 0 }
                            .map { it.name.replace('\\', '/') }
                            .toList()
                    }

                val parsedSlides = orderedSlidePaths.mapIndexedNotNull { idx, slidePath ->
                    val slideEntry = findZipEntryIgnoreCase(zip, slidePath) ?: return@mapIndexedNotNull null
                    val slideXml = zip.getInputStream(slideEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    parseSlideXml(slideXml, slideIndex = idx, slideZipPath = slideEntry.name.replace('\\', '/'))
                }

                PresentationDocument(
                    title = fileName,
                    fileUri = uri.toString(),
                    slides = parsedSlides.ifEmpty { listOf(Slide(slideNumber = 1)) },
                    hasUnrecognizedElements = false
                )
            }
        } finally {
            tempFile.delete()
        }
    }

    private fun parsePresentationRels(stream: InputStream): Map<String, String> {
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
                        target.startsWith("/ppt/") -> target.removePrefix("/")
                        target.startsWith("ppt/") -> target
                        else -> "ppt/${target.trimStart('/')}"
                    }
                    map[id] = norm
                }
            }
            ev = parser.next()
        }
        return map
    }

    private fun parseOrderedSlidePaths(stream: InputStream, relsMap: Map<String, String>): List<String> {
        val paths = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(stream, "UTF-8")
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && parser.name?.substringAfterLast(':') == "sldId") {
                val rId = getAttrIgnoreNs(parser, "id")
                val resolved = rId?.let { relsMap[it] }
                if (!resolved.isNullOrBlank()) {
                    paths.add(resolved)
                }
            }
            ev = parser.next()
        }
        return paths
    }

    private fun parseSlideXml(slideXml: String, slideIndex: Int, slideZipPath: String): Slide {
        val elements = mutableListOf<SlideElement>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(slideXml))

        var ev = parser.eventType
        var shapeDepth = 0
        var currentShapeId: String? = null
        var currentPhType: String? = null
        var insideTxBody = false
        var insideP = false
        var insideT = false
        var firstFontSizeSp: Float? = null
        var firstColorHex: String? = null
        val paraText = StringBuilder()
        val shapeLines = mutableListOf<String>()

        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name?.substringAfterLast(':') ?: ""
                    when (tag) {
                        "sp" -> {
                            shapeDepth++
                            if (shapeDepth == 1) {
                                currentShapeId = null
                                currentPhType = null
                                insideTxBody = false
                                firstFontSizeSp = null
                                firstColorHex = null
                                shapeLines.clear()
                            }
                        }
                        "cNvPr" -> {
                            if (shapeDepth == 1 && currentShapeId == null) {
                                currentShapeId = getAttrIgnoreNs(parser, "id")
                            }
                        }
                        "ph" -> {
                            if (shapeDepth == 1) {
                                currentPhType = getAttrIgnoreNs(parser, "type") ?: "body"
                            }
                        }
                        "txBody" -> {
                            if (shapeDepth == 1) insideTxBody = true
                        }
                        "p" -> {
                            if (insideTxBody) {
                                insideP = true
                                paraText.clear()
                            }
                        }
                        "rPr" -> {
                            if (insideTxBody && firstFontSizeSp == null) {
                                val sz = getAttrIgnoreNs(parser, "sz")?.toFloatOrNull()
                                if (sz != null && sz > 0) firstFontSizeSp = sz / 100f
                            }
                        }
                        "srgbClr" -> {
                            if (insideTxBody && firstColorHex == null) {
                                val cVal = getAttrIgnoreNs(parser, "val")
                                if (!cVal.isNullOrBlank() && cVal.length == 6) firstColorHex = "#$cVal"
                            }
                        }
                        "t" -> if (insideP) insideT = true
                        "br" -> if (insideP) paraText.append('\n')
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideT) paraText.append(parser.text ?: "")
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name?.substringAfterLast(':') ?: ""
                    when (tag) {
                        "t" -> insideT = false
                        "p" -> {
                            if (insideP) {
                                shapeLines.add(paraText.toString())
                                insideP = false
                            }
                        }
                        "txBody" -> insideTxBody = false
                        "sp" -> {
                            if (shapeDepth == 1) {
                                val combinedText = shapeLines.joinToString("\n").trimEnd()
                                if (combinedText.isNotBlank()) {
                                    val elemType = when {
                                        currentPhType?.contains("title", ignoreCase = true) == true &&
                                            !currentPhType.equals("subTitle", ignoreCase = true) -> ElementType.TITLE
                                        currentPhType.equals("subTitle", ignoreCase = true) -> ElementType.SUBTITLE
                                        else -> ElementType.BODY_TEXT
                                    }
                                    elements.add(
                                        SlideElement(
                                            type = elemType,
                                            textContent = combinedText,
                                            fontSizeSp = firstFontSizeSp ?: if (elemType == ElementType.TITLE) 28f else 18f,
                                            textColorHex = firstColorHex ?: "#1C1B1F",
                                            shapeId = currentShapeId
                                        )
                                    )
                                }
                            }
                            shapeDepth = (shapeDepth - 1).coerceAtLeast(0)
                        }
                    }
                }
            }
            ev = parser.next()
        }

        val slideTitle = elements.firstOrNull { it.type == ElementType.TITLE }?.textContent
            ?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: "Slide ${slideIndex + 1}"

        return Slide(
            slideNumber = slideIndex + 1,
            title = slideTitle,
            elements = elements.ifEmpty { listOf(SlideElement(type = ElementType.BODY_TEXT, textContent = "Empty Slide")) },
            slideZipPath = slideZipPath
        )
    }

    suspend fun savePresentation(uri: Uri, document: PresentationDocument): Boolean = withContext(Dispatchers.IO) {
        val existingZipTemp = copyExistingPptxZipToTemp(uri)
        return@withContext try {
            if (existingZipTemp != null) {
                savePresentationViaDeltaZip(existingZipTemp, uri, document)
            } else {
                val baos = ByteArrayOutputStream()
                writeCleanPptxPackage(document, baos)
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

    private fun copyExistingPptxZipToTemp(targetUri: Uri): File? {
        return try {
            val tmp = File.createTempFile("pptx_src_", ".zip", context.cacheDir)
            val copied = UriResolver.openInputStream(context, targetUri)?.use { input ->
                tmp.outputStream().use { out -> input.copyTo(out) }
                true
            } ?: false
            if (!copied || tmp.length() < 32L) {
                tmp.delete()
                return null
            }
            ZipFile(tmp).use { zf ->
                if (findZipEntryIgnoreCase(zf, "ppt/presentation.xml") == null) {
                    tmp.delete()
                    return null
                }
            }
            tmp
        } catch (_: Throwable) {
            null
        }
    }

    private fun savePresentationViaDeltaZip(sourceZipFile: File, targetUri: Uri, document: PresentationDocument): Boolean {
        val baos = ByteArrayOutputStream()
        ZipFile(sourceZipFile).use { srcZip ->
            val usedPaths = mutableSetOf<String>()
            var nextNewNum = (srcZip.entries().asSequence()
                .mapNotNull { Regex("""ppt/slides/slide(\d+)\.xml""", RegexOption.IGNORE_CASE).find(it.name)?.groupValues?.get(1)?.toIntOrNull() }
                .maxOrNull() ?: 0) + 1

            val resolvedSlides = document.slides.map { slide ->
                val candidate = slide.slideZipPath?.replace('\\', '/')?.trimStart('/')
                val targetPath = if (!candidate.isNullOrBlank() &&
                    findZipEntryIgnoreCase(srcZip, candidate) != null &&
                    usedPaths.add(candidate.lowercase())
                ) {
                    candidate
                } else {
                    val fresh = "ppt/slides/slide${nextNewNum++}.xml"
                    usedPaths.add(fresh.lowercase())
                    fresh
                }
                slide to targetPath
            }

            val defaultLayoutTarget = srcZip.entries().asSequence()
                .firstOrNull { it.name.contains("slideLayouts/slideLayout", ignoreCase = true) && it.name.endsWith(".xml", true) }
                ?.let { "../slideLayouts/" + it.name.substringAfterLast('/') }
                ?: "../slideLayouts/slideLayout1.xml"

            val existingPresRelsXml = findZipEntryIgnoreCase(srcZip, "ppt/_rels/presentation.xml.rels")?.let {
                srcZip.getInputStream(it).bufferedReader(Charsets.UTF_8).use { r -> r.readText() }
            }
            val existingPresXml = findZipEntryIgnoreCase(srcZip, "ppt/presentation.xml")?.let {
                srcZip.getInputStream(it).bufferedReader(Charsets.UTF_8).use { r -> r.readText() }
            }
            val origCtXml = findZipEntryIgnoreCase(srcZip, "[Content_Types].xml")?.let {
                srcZip.getInputStream(it).bufferedReader(Charsets.UTF_8).use { r -> r.readText() }
            }

            // Old slide XMLs/rels that are omitted if slides were deleted
            val oldSlidePathsLower = srcZip.entries().asSequence()
                .filter { it.name.replace('\\', '/').matches(Regex("""^ppt/slides/slide\d+\.xml$""", RegexOption.IGNORE_CASE)) }
                .map { it.name.replace('\\', '/').lowercase() }
                .toSet()

            val activeSlidePathsLower = resolvedSlides.map { it.second.lowercase() }.toSet()
            val skipLower = buildSet {
                add("ppt/presentation.xml")
                add("ppt/_rels/presentation.xml.rels")
                add("[content_types].xml")
                addAll(oldSlidePathsLower)
                oldSlidePathsLower.forEach { sp ->
                    val nameOnly = sp.substringAfterLast('/')
                    if (sp !in activeSlidePathsLower) {
                        add("ppt/slides/_rels/$nameOnly.rels")
                    }
                }
            }

            ZipOutputStream(baos).use { zos ->
                val entries = srcZip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val norm = entry.name.replace('\\', '/').trimStart('/').lowercase()
                    if (norm in skipLower) continue
                    zos.putNextEntry(ZipEntry(entry.name))
                    if (!entry.isDirectory) {
                        srcZip.getInputStream(entry).use { it.copyTo(zos) }
                    }
                    zos.closeEntry()
                }

                // Write updated or new slide XMLs (+ rels for brand new slides)
                resolvedSlides.forEach { (slide, path) ->
                    val existingEntry = findZipEntryIgnoreCase(srcZip, path)
                    val finalSlideXml = if (existingEntry != null) {
                        val origXml = srcZip.getInputStream(existingEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                        patchSlideXmlNonDestructively(origXml, slide)
                    } else {
                        buildSlideXml(slide)
                    }
                    zos.putNextEntry(ZipEntry(path))
                    zos.write(finalSlideXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    if (existingEntry == null) {
                        val relPath = "ppt/slides/_rels/${path.substringAfterLast('/')}.rels"
                        zos.putNextEntry(ZipEntry(relPath))
                        zos.write(buildSlideRelsXml(defaultLayoutTarget).toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }
                }

                // Patch ppt/_rels/presentation.xml.rels & ppt/presentation.xml preserving themes/masters
                val slideRels = resolvedSlides.mapIndexed { idx, (_, path) ->
                    val rId = "rIdDocLiteSlide${idx + 1}"
                    val target = if (path.startsWith("ppt/", ignoreCase = true)) path.substring(4) else path
                    rId to target
                }
                val newPresRelsXml = patchPresentationRelsXml(existingPresRelsXml, slideRels)
                zos.putNextEntry(ZipEntry("ppt/_rels/presentation.xml.rels"))
                zos.write(newPresRelsXml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                val newPresXml = patchPresentationXml(existingPresXml, slideRels.map { it.first })
                zos.putNextEntry(ZipEntry("ppt/presentation.xml"))
                zos.write(newPresXml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                val newCtXml = mergePptContentTypesXml(origCtXml, resolvedSlides.map { it.second })
                zos.putNextEntry(ZipEntry("[Content_Types].xml"))
                zos.write(newCtXml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }

        val bytes = baos.toByteArray()
        (UriResolver.openOutputStream(context, targetUri) ?: return false).use { out ->
            out.write(bytes)
        }
        return true
    }

    private fun patchSlideXmlNonDestructively(originalXml: String, slide: Slide): String {
        var xml = originalXml
        val matchedIds = mutableSetOf<String>()
        val spRegex = Regex("""<p:sp\b[\s\S]*?</p:sp>""")
        val cNvPrIdRegex = Regex("""<p:cNvPr\b[^>]*\bid="(\d+)"""")
        val txBodyRegex = Regex("""<p:txBody\b[\s\S]*?</p:txBody>""")

        val byShapeId = slide.elements.filter { !it.shapeId.isNullOrBlank() }.associateBy { it.shapeId!! }
        var fallbackElemIdx = 0
        val unmatchedElements = slide.elements.filter { it.shapeId.isNullOrBlank() }.toMutableList()

        xml = spRegex.replace(xml) { match ->
            val spBlock = match.value
            val idMatch = cNvPrIdRegex.find(spBlock)
            val idStr = idMatch?.groupValues?.get(1)
            val targetElem = when {
                idStr != null && byShapeId.containsKey(idStr) -> {
                    matchedIds.add(idStr)
                    byShapeId[idStr]
                }
                txBodyRegex.containsMatchIn(spBlock) && fallbackElemIdx < unmatchedElements.size -> {
                    unmatchedElements[fallbackElemIdx++]
                }
                else -> null
            }

            if (targetElem != null && txBodyRegex.containsMatchIn(spBlock)) {
                val szHundredths = (targetElem.fontSizeSp.coerceIn(10f, 64f) * 100).toInt()
                val newParas = targetElem.textContent.split('\n').joinToString("") { line ->
                    """<a:p><a:r><a:rPr lang="en-US" sz="$szHundredths" dirty="0"/><a:t>${escapeXml(line)}</a:t></a:r></a:p>"""
                }
                val newTxBody = """<p:txBody><a:bodyPr wrap="square"/><a:lstStyle/>$newParas</p:txBody>"""
                txBodyRegex.replaceFirst(spBlock, Regex.escapeReplacement(newTxBody))
            } else {
                spBlock
            }
        }

        // Append any extra elements newly added in editor
        val remaining = slide.elements.filter { elem ->
            (elem.shapeId == null || elem.shapeId !in matchedIds) &&
                !unmatchedElements.take(fallbackElemIdx).contains(elem) &&
                elem.textContent.isNotBlank()
        }
        if (remaining.isNotEmpty()) {
            val endTreeIdx = xml.lastIndexOf("</p:spTree>")
            if (endTreeIdx != -1) {
                var nextShapeNum = (cNvPrIdRegex.findAll(xml).mapNotNull { it.groupValues[1].toIntOrNull() }.maxOrNull() ?: 10) + 1
                var yEmu = 4500000L
                val extraShapes = remaining.joinToString("") { elem ->
                    val s = buildShapeXml(elem, nextShapeNum++, yEmu)
                    yEmu += 1200000L
                    s
                }
                xml = xml.substring(0, endTreeIdx) + extraShapes + xml.substring(endTreeIdx)
            }
        }
        return xml
    }

    private fun patchPresentationRelsXml(origRelsXml: String?, slideRels: List<Pair<String, String>>): String {
        if (origRelsXml.isNullOrBlank()) return buildPresentationRelsXml(slideRels.map { it.second })
        // Keep all non-slide relationships (slideMaster, theme, presProps, viewProps, tableStyles) intact
        val relTagRegex = Regex("""<Relationship\b[^>]*/>""")
        val preserved = relTagRegex.findAll(origRelsXml)
            .map { it.value }
            .filter { !it.contains("/slide\"", ignoreCase = true) }
            .joinToString("")
        val slidesXml = slideRels.joinToString("") { (rId, target) ->
            """<Relationship Id="$rId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="$target"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$preserved$slidesXml</Relationships>"""
    }

    private fun patchPresentationXml(origPresXml: String?, slideRelIds: List<String>): String {
        if (origPresXml.isNullOrBlank()) return buildPresentationXml(slideRelIds.size)
        val newLst = buildString {
            append("<p:sldIdLst>")
            slideRelIds.forEachIndexed { idx, rId ->
                append("""<p:sldId id="${256 + idx}" r:id="$rId"/>""")
            }
            append("</p:sldIdLst>")
        }
        val listRegex = Regex("""<p:sldIdLst\b[\s\S]*?</p:sldIdLst>|<p:sldIdLst\s*/>""")
        return if (listRegex.containsMatchIn(origPresXml)) {
            listRegex.replaceFirst(origPresXml, Regex.escapeReplacement(newLst))
        } else {
            val presEnd = origPresXml.lastIndexOf("</p:presentation>")
            if (presEnd != -1) origPresXml.substring(0, presEnd) + newLst + origPresXml.substring(presEnd)
            else buildPresentationXml(slideRelIds.size)
        }
    }

    private fun mergePptContentTypesXml(origCtXml: String?, slidePaths: List<String>): String {
        if (origCtXml.isNullOrBlank() || !origCtXml.contains("</Types>")) {
            return buildContentTypesXml(slidePaths.size)
        }
        val endIdx = origCtXml.lastIndexOf("</Types>")
        val extra = StringBuilder()
        slidePaths.forEach { sp ->
            val partName = if (sp.startsWith("/")) sp else "/$sp"
            if (!origCtXml.contains(partName, ignoreCase = true)) {
                extra.append("""<Override PartName="$partName" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
            }
        }
        return if (extra.isNotEmpty()) {
            origCtXml.substring(0, endIdx) + extra.toString() + origCtXml.substring(endIdx)
        } else origCtXml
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
        return UriResolver.getDisplayName(context, uri, "presentation.pptx")
    }
}
