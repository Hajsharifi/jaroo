package ir.jaroo.ai

import org.junit.Assert.assertTrue
import org.junit.Test

class FileExplainerTest {

    private fun input(
        name: String,
        kind: String?,
        size: Long = 2_000_000,
        width: Int? = null,
        height: Int? = null,
        modifiedDaysAgo: Long? = null
    ) = FileExplainInput(
        name = name,
        kind = kind,
        sizeBytes = size,
        width = width,
        height = height,
        lastModifiedEpochMs = modifiedDaysAgo?.let { 1_700_000_000_000L - it * 24L * 60 * 60 * 1000 },
        nowEpochMs = 1_700_000_000_000L
    )

    @Test
    fun photoExplainsDimensionsAndAge() {
        val text = FileExplainer.explain(
            input("a.jpg", "PHOTO", width = 4000, height = 3000, modifiedDaysAgo = 10)
        )
        assertTrue(text.contains("عکس"))
        assertTrue(text.contains("ابعادش"))
        assertTrue(text.contains("افقی"))
        assertTrue(text.contains("۱۰ روز"))
    }

    @Test
    fun apkIsExplainedAsAnInstaller() {
        assertTrue(
            FileExplainer.explain(input("app.apk", "APK")).contains("بستهٔ نصب")
        )
    }

    @Test
    fun archiveMentionsTheContentsPreview() {
        assertTrue(
            FileExplainer.explain(input("backup.zip", "ARCHIVE")).contains("آرشیو")
        )
    }

    @Test
    fun oldFileMentionsMoreThanAYear() {
        assertTrue(
            FileExplainer.explain(input("old.jpg", "PHOTO", modifiedDaysAgo = 800))
                .contains("بیش از یک سال")
        )
    }

    @Test
    fun unknownKindStillGetsANonEmptyExplanation() {
        val text = FileExplainer.explain(input("blob.bin", null))
        assertTrue(text.contains("فایل"))
        assertTrue(text.contains("تصمیم تو"))
    }
}
