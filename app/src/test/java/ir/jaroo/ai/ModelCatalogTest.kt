package ir.jaroo.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogTest {

    @Test
    fun everyEntryIsDownloadableAndPinned() {
        assertTrue(ModelCatalog.all.isNotEmpty())

        ModelCatalog.all.forEach { model ->
            assertTrue("${model.id} has no name", model.displayName.isNotBlank())
            assertTrue("${model.id} url", model.url.startsWith("https://"))
            assertEquals("${model.id} sha256 length", 64, model.sha256.length)
            assertTrue(
                "${model.id} sha256 chars",
                model.sha256.all { it in "0123456789abcdef" }
            )
            assertTrue("${model.id} size", model.sizeBytes > 100L * 1024 * 1024)
            assertTrue("${model.id} file", model.effectiveFileName.endsWith(".litertlm"))
            assertTrue("${model.id} license", model.license.isNotBlank())
            assertTrue("${model.id} homepage", model.homepage.startsWith("https://"))
            assertTrue("${model.id} enabled", model.enabled)
        }
    }

    @Test
    fun idsAreUnique() {
        val ids = ModelCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun defaultIsTheMultimodalGemma4() {
        assertEquals("gemma-4-e2b-it", ModelCatalog.default.id)
        assertTrue(ModelCatalog.default.multimodal)
        assertEquals(ModelCatalog.default, ModelCatalog.all.first())
    }

    @Test
    fun lightModelFitsAWeakDevice() {
        val light = ModelCatalog.byId("qwen3-0.6b")
        assertTrue(light != null)
        assertTrue(light!!.sizeBytes < ModelCatalog.default.sizeBytes / 3)
    }

    @Test
    fun unknownIdReturnsNull() {
        assertEquals(null, ModelCatalog.byId("does-not-exist"))
    }
}
