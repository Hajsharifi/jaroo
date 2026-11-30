package ir.jaroo.ai

/** Turns wall-clock marks into the stats the chat UI shows. */
object GenerationMetrics {

    /** Roughly four characters per token for mixed Persian/Latin text. */
    fun estimateTokens(chars: Int): Int = (chars / 4).coerceAtLeast(1)

    fun stats(
        startedAtMs: Long,
        firstTokenAtMs: Long,
        endedAtMs: Long,
        chars: Int
    ): GenStats {
        val first = if (firstTokenAtMs > 0L) firstTokenAtMs else endedAtMs
        val decodeWindowMs = (endedAtMs - first).coerceAtLeast(1L)
        val tokens = estimateTokens(chars)
        return GenStats(
            ttftMs = (first - startedAtMs).coerceAtLeast(0L),
            tokenCount = tokens,
            tokensPerSecond = tokens / (decodeWindowMs / 1000.0)
        )
    }
}
