package ir.jaroo.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentChunkerTest {

    @Test
    fun shortTextIsOneChunk() {
        val chunks = DocumentChunker.chunk("سلام دنیا")
        assertEquals(1, chunks.size)
        assertEquals("سلام دنیا", chunks.first())
    }

    @Test
    fun longTextIsSplitUnderTheLimit() {
        val text = (1..200).joinToString("\n\n") { "پاراگراف شماره $it با کمی متن." }
        val chunks = DocumentChunker.chunk(text, maxChars = 500, overlap = 50)

        assertTrue(chunks.size > 1)
        chunks.forEach { assertTrue("chunk was ${it.length}", it.length <= 500) }
    }

    @Test
    fun emptyTextProducesNoChunks() {
        assertTrue(DocumentChunker.chunk("   ").isEmpty())
    }
}
