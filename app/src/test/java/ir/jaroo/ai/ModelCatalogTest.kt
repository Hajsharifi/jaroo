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

    @Test
    fun everyChatModelIsUsableForChatAndTheEmbedderIsNot() {
        assertTrue(ModelCatalog.chatModels.isNotEmpty())
        assertTrue(ModelCatalog.chatModels.none { it.isEmbedding })
        assertEquals(1, ModelCatalog.embeddingModels.size)
        assertTrue(ModelCatalog.defaultEmbedding.isEmbedding)
        assertTrue(ModelCatalog.defaultEmbedding.supportsAudio)
        assertEquals(null, ModelCatalog.chatModelById(ModelCatalog.defaultEmbedding.id))
    }

    @Test
    fun heavyModelWarnsAboutMemory() {
        val e4b = ModelCatalog.byId("gemma-4-e4b-it")
        assertTrue(e4b != null)
        assertTrue(e4b!!.sizeBytes > ModelCatalog.default.sizeBytes)
        assertTrue(e4b.requiredRamGb >= 12)
    }

    @Test
    fun suppliedHashesAreUniquePerModel() {
        val hashes = ModelCatalog.all.map { it.sha256 }
        assertEquals(hashes.size, hashes.toSet().size)
    }
}
