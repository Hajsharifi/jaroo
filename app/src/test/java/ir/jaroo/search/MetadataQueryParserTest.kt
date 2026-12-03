package ir.jaroo.search

import ir.jaroo.scan.FileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetadataQueryParserTest {

    private val now = 1_700_000_000_000L
    private val mb = 1024L * 1024
    private val gb = 1024L * mb

    @Test
    fun parsesPhotoSizeAndYear() {
        val query = MetadataQueryParser.parse("عکس‌های بزرگ‌تر از ۵ مگابایت از پارسال", now)

        assertEquals(setOf(FileKind.PHOTO), query.kinds)
        assertEquals(5 * mb, query.minBytes)
        assertNotNull(query.modifiedAfter)
    }

    @Test
    fun parsesDuplicateVideos() {
        val query = MetadataQueryParser.parse("ویدیوهای تکراری", now)

        assertEquals(setOf(FileKind.VIDEO), query.kinds)
        assertTrue(query.duplicate)
    }

    @Test
    fun parsesScreenshotsFromLastMonth() {
        val query = MetadataQueryParser.parse("اسکرین‌شات‌های ماه گذشته", now)

        assertTrue(query.screenshot)
        assertNotNull(query.modifiedAfter)
    }

    @Test
    fun parsesGigabyteLimit() {
        val query = MetadataQueryParser.parse("فایل‌های بزرگ‌تر از ۲ گیگابایت", now)
        assertEquals(2 * gb, query.minBytes)
    }

    @Test
    fun parsesBlurryPhotos() {
        val query = MetadataQueryParser.parse("عکس‌های تار", now)
        assertEquals(setOf(FileKind.PHOTO), query.kinds)
        assertTrue(query.blurry)
    }

    @Test
    fun parsesSortOrder() {
        val query = MetadataQueryParser.parse("جدیدترین ویدیوها", now)
        assertEquals(setOf(FileKind.VIDEO), query.kinds)
        assertEquals(MetadataSort.DATE_DESC, query.sort)
    }

    @Test
    fun parsesFolder() {
        val query = MetadataQueryParser.parse("عکس‌های در پوشهٔ DCIM", now)
        assertEquals("DCIM", query.folderContains)
    }

    @Test
    fun plainTextStaysAsNameSearch() {
        val query = MetadataQueryParser.parse("قرارداد", now)
        assertEquals("قرارداد", query.text)
        assertTrue(query.kinds.isEmpty())
    }
}
