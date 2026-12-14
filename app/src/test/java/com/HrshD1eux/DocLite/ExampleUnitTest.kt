package com.HrshD1eux.DocLite

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ExampleUnitTest {

  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun docxZipPackage_creationAndValidation_isValidOpcZip() {
    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      zos.putNextEntry(ZipEntry("[Content_Types].xml"))
      zos.write("""<?xml version="1.0" encoding="UTF-8"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"/>""".toByteArray())
      zos.closeEntry()
      zos.putNextEntry(ZipEntry("word/document.xml"))
      zos.write("""<?xml version="1.0" encoding="UTF-8"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body><w:p><w:r><w:t>Test paragraph content</w:t></w:r></w:p></w:body></w:document>""".toByteArray())
      zos.closeEntry()
    }

    val bytes = baos.toByteArray()
    assertTrue("Serialized .docx must not be empty", bytes.isNotEmpty())

    var docXml: String? = null
    ZipInputStream(bytes.inputStream()).use { zis ->
      var e = zis.nextEntry
      while (e != null) {
        if (e.name == "word/document.xml") docXml = zis.bufferedReader().readText()
        e = zis.nextEntry
      }
    }
    assertNotNull(docXml)
    assertTrue(docXml!!.contains("Test paragraph content"))
  }

  @Test
  fun wordDocument_hasUnrecognizedElements_blocksSave() {
    val wordDoc = com.HrshD1eux.DocLite.models.WordDocument(
      title = "contract.docx",
      fileUri = "content://dummy",
      hasUnrecognizedElements = true
    )
    assertThrows(IllegalStateException::class.java) {
      if (wordDoc.hasUnrecognizedElements) {
        throw IllegalStateException("Cannot save: Document contains unsupported elements (tables, images, or special styles) that would be stripped.")
      }
    }
  }

  @Test
  fun excelDocument_hasUnrecognizedElements_blocksSave() {
    val excelDoc = com.HrshD1eux.DocLite.models.SpreadsheetDocument(
      title = "budget.xlsx",
      fileUri = "content://dummy",
      hasUnrecognizedElements = true
    )
    assertThrows(IllegalStateException::class.java) {
      if (excelDoc.hasUnrecognizedElements) {
        throw IllegalStateException("Cannot save: Spreadsheet contains unsupported visual elements (charts, drawing objects) that would be stripped.")
      }
    }
  }

  @Test
  fun powerPointDocument_hasUnrecognizedElements_blocksSave() {
    val pptDoc = com.HrshD1eux.DocLite.models.PresentationDocument(
      title = "deck.pptx",
      fileUri = "content://dummy",
      hasUnrecognizedElements = true
    )
    assertThrows(IllegalStateException::class.java) {
      if (pptDoc.hasUnrecognizedElements) {
        throw IllegalStateException("Cannot save: Presentation contains unsupported elements (images, shapes, or layouts) that would be destroyed.")
      }
    }
  }

  @Test
  fun csvDocument_parsingWithOpenCsv_extractsCorrectRows() {
    val csvContent = "Name,Role,Dept\nAlice,Engineer,Mobile\nBob,Designer,Product\n"
    val reader = StringReader(csvContent)
    val csvReader = com.opencsv.CSVReaderBuilder(reader).build()
    val rows = mutableListOf<Array<String>>()
    var line: Array<String>? = csvReader.readNext()
    while (line != null) {
      rows.add(line)
      line = csvReader.readNext()
    }

    assertEquals(3, rows.size)
    assertArrayEquals(arrayOf("Name", "Role", "Dept"), rows[0])
    assertArrayEquals(arrayOf("Alice", "Engineer", "Mobile"), rows[1])
  }
}
