package ir.jaroo.ai.tools

import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet

/**
 * Thin annotation layer that exposes [StorageTools] to LiteRT-LM's automatic
 * tool calling. Every tool is read-only.
 */
class StorageToolSet(private val tools: StorageTools) : ToolSet {

    @Tool(
        description = "خلاصهٔ حافظه: تعداد فایل‌های اسکن‌شده، حجم کل، فضای سبد بازیافت، " +
            "و فهرست دسته‌ها با تعداد و حجم."
    )
    fun get_storage_summary(): Map<String, Any> = tools.storageSummary()

    @Tool(description = "بزرگ‌ترین فایل‌های اسکن‌شده، مرتب از بزرگ به کوچک.")
    fun list_largest_files(
        @ToolParam(description = "تعداد فایل مورد نظر، بین ۱ تا ۲۰") limit: Int = 10
    ): List<Map<String, Any>> = tools.largestFiles(limit)

    @Tool(
        description = "جزئیات یک دستهٔ خاص، مثلاً DUPLICATE_EXACT، BLURRY، LARGE_FILE " +
            "یا OLD_DOWNLOAD."
    )
    fun get_category(
        @ToolParam(description = "شناسهٔ دسته") tag: String
    ): Map<String, Any> = tools.category(tag)

    @Tool(
        description = "طرح پیشنهادی پاک‌سازی بر اساس دسته‌های کم‌ریسک. این ابزار فقط پیشنهاد " +
            "می‌دهد و هیچ فایلی را حذف نمی‌کند."
    )
    fun propose_cleanup_plan(): Map<String, Any> = tools.cleanupPlan()
}
