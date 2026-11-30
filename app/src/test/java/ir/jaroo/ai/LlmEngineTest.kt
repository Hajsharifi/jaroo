package ir.jaroo.ai

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LlmEngineTest {

    @Test
    fun fakeStreamsTokensInOrder() = runBlocking {
        val engine = FakeLlmEngine(chunks = listOf("یک ", "دو ", "سه"))
        engine.load("/tmp/model.gguf")

        val tokens = engine.generate("سلام").toList()

        assertEquals(listOf("یک ", "دو ", "سه"), tokens)
    }

    @Test
    fun unloadedEngineEmitsNothing() = runBlocking {
        val engine = FakeLlmEngine()
        assertTrue(engine.generate("x").toList().isEmpty())
    }

    @Test
    fun unloadStopsGeneration() = runBlocking {
        val engine = FakeLlmEngine()
        engine.load("m")
        assertTrue(engine.isLoaded)
        engine.unload()
        assertFalse(engine.isLoaded)
        assertTrue(engine.generate("x").toList().isEmpty())
    }

    @Test
    fun unavailableEngineNeverLoads() = runBlocking {
        val engine = UnavailableLlmEngine()
        assertFalse(engine.load("m"))
        assertFalse(engine.isLoaded)
        assertTrue(engine.generate("x").toList().all { it.isEmpty() })
    }
}