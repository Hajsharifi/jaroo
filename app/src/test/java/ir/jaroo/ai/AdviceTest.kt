package ir.jaroo.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdviceTest {

    private fun summary() = ScanSummary(
        sessionId = 1,
        totalFiles = 1200,
        totalBytes = 60_000_000_000,
        freedBytes = 1_000_000_000,
        trashBytes = 500_000_000,
        facts = listOf(
            StorageFact("LARGE_VIDEO", "ویدیوهای بزرگ", 12, 8_000_000_000, false),
            StorageFact("DUPLICATE_EXACT", "فایل‌های تکراری", 237, 2_000_000_000, false),
            StorageFact("OTHER_APP_MEDIA", "رسانهٔ اپ‌های دیگر", 300, 1_500_000_000, true)
        ),
        topFiles = listOf(
            FileFact(9, "IMG_1.jpg", "/storage/emulated/0/DCIM/IMG_1.jpg", 8_000_000_000)
        )
    )

    @Test
    fun routesBiggestSpaceQuestion() {
        assertEquals(
            RoutedQuestion.BiggestSpace,
            ChatRouter.route("چی بیشترین فضا رو گرفته؟")
        )
    }

    @Test
    fun routesCategoryQuestion() {
        assertEquals(
            RoutedQuestion.Category("DUPLICATE_EXACT"),
            ChatRouter.route("عکس‌های تکراری چقدر فضا می‌گیرند؟")
        )
    }

    @Test
    fun routesTrashQuestion() {
        assertEquals(RoutedQuestion.TrashStatus, ChatRouter.route("توی سبد چی دارم؟"))
    }

    @Test
    fun routesReportQuestion() {
        assertEquals(RoutedQuestion.Report, ChatRouter.route("گزارش حافظه بده"))
    }

    @Test
    fun reportIncludesTrashAndTopCategory() {
        val answer = AnswerComposer.compose("گزارش حافظه بده", summary())
        assertTrue(answer.contains("گزارش حافظه"))
        assertTrue(answer.contains("سبد"))
        assertTrue(answer.contains("ویدیوهای بزرگ"))
    }

    @Test
    fun dateIsNotABlurryQuestion() {
        assertEquals(RoutedQuestion.Fallback, ChatRouter.route("تاریخ امروز چیه؟"))
    }

    @Test
    fun starIsNotABlurryQuestion() {
        assertEquals(RoutedQuestion.Fallback, ChatRouter.route("ستاره‌ها را ببین"))
    }

    @Test
    fun routesSafeQuestion() {
        assertEquals(
            RoutedQuestion.SafeToDelete,
            ChatRouter.route("چه فایل‌هایی رو بدون ریسک می‌تونم حذف کنم؟")
        )
    }

    @Test
    fun biggestAnswerListsVideoFirst() {
        val answer = AnswerComposer.compose("چی بیشترین فضا رو گرفته؟", summary())
        assertTrue(answer.contains("ویدیوهای بزرگ"))
        assertTrue(answer.indexOf("ویدیوهای بزرگ") < answer.indexOf("فایل‌های تکراری"))
    }

    @Test
    fun safeAnswerExcludesWarningCategories() {
        val answer = AnswerComposer.compose("چه چیزی بدون ریسک قابل حذفه؟", summary())
        assertTrue(answer.contains("فایل‌های تکراری"))
        assertTrue(!answer.contains("رسانهٔ اپ‌های دیگر —"))
    }

    @Test
    fun categoryAnswerMentionsWarning() {
        val answer = AnswerComposer.compose("رسانهٔ اپ‌های دیگر چیه؟", summary())
        assertTrue(answer.contains("هشدار"))
    }

    @Test
    fun noScanYetExplainsWhatToDo() {
        val answer = AnswerComposer.compose("چی بیشترین فضا رو گرفته؟", null)
        assertTrue(answer.contains("اسکن"))
    }

    @Test
    fun promptContextSanitizesFilenamesAndTruncates() {
        val summary = summary().copy(
            topFiles = (1..100).map {
                FileFact(it.toLong(), "bad\n|name $it", "/p/$it", 1000L)
            }
        )
        val context = PromptContext.build(summary, tokenBudget = 50)

        assertTrue(!context.contains("\n|"))
        assertTrue(context.length < 50 * 3 + 500)
    }
}