package ir.jaroo.documents

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocumentTextExtractorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun readsPlainText() {
        val file = File(tmp.root, "a.txt").apply { writeText("سلام دنیا") }
        assertTrue(DocumentTextExtractor.extract(file.absolutePath)!!.contains("سلام"))
    }

    @Test
    fun readsDocxDocumentXml() {
        val file = File(tmp.root, "a.docx")
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(
                """
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                  <w:body>
                    <w:p><w:r><w:t>سلام از سند</w:t></w:r></w:p>
                  </w:body>
                </w:document>
                """.trimIndent().toByteArray()
            )
            zip.closeEntry()
        }

        val text = DocumentTextExtractor.extract(file.absolutePath)
        assertTrue(text!!.contains("سلام از سند"))
    }

    @Test
    fun unsupportedFormatReturnsNull() {
        val file = File(tmp.root, "a.pdf").apply { writeText("not really a pdf") }
        assertNull(DocumentTextExtractor.extract(file.absolutePath))
    }
}
