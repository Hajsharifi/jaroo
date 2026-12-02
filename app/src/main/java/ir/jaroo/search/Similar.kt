package ir.jaroo.search

/** One indexed item that looks like the photo the user asked about. */
data class SimilarItem(
    val path: String,
    val name: String,
    val mimeType: String?,
    val percent: Int
)

data class SimilarState(
    val loading: Boolean = false,
    val items: List<SimilarItem> = emptyList(),
    val message: String? = null
)
