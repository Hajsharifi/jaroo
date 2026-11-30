package ir.jaroo.ai

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LlmEngineStreamTest {

    @Test
    fun fakeStreamsTokensAndFinishesWithStats() = runBlocking {
        val engine = FakeLlmEngine(chunks = listOf("سلام ", "دنیا"))
        engine.load("/tmp/model.litertlm")

        val events = engine.generate("سلام", GenParams()).toList()

        val text = events.filterIsInstance<GenEvent.Token>().joinToString("") { it.text }
        assertEquals("سلام دنیا", text)

        val done = events.filterIsInstance<GenEvent.Done>().single()
        assertTrue(done.stats.tokenCount > 0)
        assertTrue(done.stats.tokensPerSecond > 0)
        assertTrue(done.stats.ttftMs >= 0)
    }

    @Test
    fun generatingWithoutALoadedModelReportsAnError() = runBlocking {
        val events = FakeLlmEngine().generate("سلام", GenParams()).toList()

        assertTrue(events.first() is GenEvent.Error)
        assertTrue(events.filterIsInstance<GenEvent.Token>().isEmpty())
    }

    @Test
    fun cancelStopsEmissionOfFurtherTokens() = runBlocking {
        val engine = FakeLlmEngine(chunks = listOf("a", "b", "c"), chunkDelayMs = 5)
        engine.load("/tmp/model.litertlm")

        val seen = mutableListOf<String>()
        val job = launch {
            engine.generate("x", GenParams()).collect { event ->
                if (event is GenEvent.Token) {
                    seen += event.text
                    engine.cancel()
                }
            }
        }
        job.join()

        assertEquals(listOf("a"), seen)
    }
}
