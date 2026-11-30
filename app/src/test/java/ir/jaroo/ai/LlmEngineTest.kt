package ir.jaroo.ai

import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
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
        engine.load("/tmp/model.litertlm")

        val tokens = engine.generate("سلام", GenParams())
            .filterIsInstance<GenEvent.Token>()
            .map { it.text }
            .toList()

        assertEquals(listOf("یک ", "دو ", "سه"), tokens)
    }

    @Test
    fun generatingBeforeLoadReportsAnError() = runBlocking {
        val engine = FakeLlmEngine()

        val events = engine.generate("x", GenParams()).toList()

        assertTrue(events.single() is GenEvent.Error)
    }

    @Test
    fun unloadStopsGeneration() = runBlocking {
        val engine = FakeLlmEngine()
        engine.load("m")
        assertTrue(engine.isLoaded)

        engine.unload()
        assertFalse(engine.isLoaded)

        val events = engine.generate("x", GenParams()).toList()
        assertTrue(events.single() is GenEvent.Error)
    }

    @Test
    fun unavailableEngineNeverLoads() = runBlocking {
        val engine = UnavailableLlmEngine()
        assertFalse(engine.load("m"))
        assertFalse(engine.isLoaded)

        val events = engine.generate("x", GenParams()).toList()
        assertTrue(events.single() is GenEvent.Error)
    }
}
