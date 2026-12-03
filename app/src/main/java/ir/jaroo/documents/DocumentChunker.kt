package ir.jaroo.documents

/** Splits a document into overlapping chunks that fit a model context. */
object DocumentChunker {

    fun chunk(text: String, maxChars: Int = 2500, overlap: Int = 200): List<String> {
        val clean = text.replace("\r\n", "\n").trim()
        if (clean.isEmpty()) return emptyList()
        val limit = maxChars.coerceAtLeast(200)
        val overlapSize = overlap.coerceIn(0, limit / 2)

        val paragraphs = clean.split(Regex("\n{2,}"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val chunks = mutableListOf<String>()
        val current = StringBuilder()

        fun flush() {
            if (current.isNotBlank()) {
                chunks += current.toString().trim()
                val tail = current.takeLast(overlapSize.coerceAtMost(current.length))
                current.clear()
                if (tail.isNotBlank()) current.append(tail).append("\n\n")
            }
        }

        for (paragraph in paragraphs) {
            if (paragraph.length > limit) {
                flush()
                var start = 0
                while (start < paragraph.length) {
                    val end = (start + limit).coerceAtMost(paragraph.length)
                    chunks += paragraph.substring(start, end)
                    if (end >= paragraph.length) break
                    start = (end - overlapSize).coerceAtLeast(start + 1)
                }
            } else {
                if (current.length + paragraph.length + 2 > limit) flush()
                current.append(paragraph).append("\n\n")
            }
        }
        flush()
        return chunks.filter { it.isNotBlank() }
    }
}
