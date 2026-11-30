package ir.jaroo.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationMetricsTest {

    @Test
    fun computesTtftAndThroughput() {
        val stats = GenerationMetrics.stats(
            startedAtMs = 1_000,
            firstTokenAtMs = 1_100,
            endedAtMs = 2_100,
            chars = 400
        )

        assertEquals(100L, stats.ttftMs)
        assertEquals(100, stats.tokenCount)
        assertEquals(100.0, stats.tokensPerSecond, 0.5)
    }

    @Test
    fun handlesAnEmptyAnswerWithoutDividingByZero() {
        val stats = GenerationMetrics.stats(
            startedAtMs = 0,
            firstTokenAtMs = 0,
            endedAtMs = 0,
            chars = 0
        )

        assertTrue(stats.ttftMs >= 0L)
        assertTrue(stats.tokenCount >= 1)
        assertTrue(stats.tokensPerSecond > 0.0)
        assertTrue(stats.tokensPerSecond.isFinite())
    }

    @Test
    fun missingFirstTokenFallsBackToTheEndTime() {
        val stats = GenerationMetrics.stats(
            startedAtMs = 0,
            firstTokenAtMs = 0,
            endedAtMs = 500,
            chars = 40
        )

        assertEquals(500L, stats.ttftMs)
    }
}
