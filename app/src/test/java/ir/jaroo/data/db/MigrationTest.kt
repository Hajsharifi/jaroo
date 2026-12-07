package ir.jaroo.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import ir.jaroo.data.db.entity.DocumentChunk
import ir.jaroo.data.db.entity.DocumentSummary
import ir.jaroo.data.db.entity.EmptyFolder
import ir.jaroo.data.db.entity.FaceSample
import ir.jaroo.data.db.entity.PhotoMetadata
import ir.jaroo.data.db.entity.PhotoTag
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.db.entity.SemanticMeta
import ir.jaroo.data.db.entity.SemanticVector
import ir.jaroo.data.db.entity.TrashState
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Replays actual version-1 and version-2 databases, built from the exported
 * schemas that beta 7 and beta 8 shipped, and opens them with the current code.
 *
 * The regression this guards against is silent: without a migration path Room
 * drops every table, and the user only notices that their scan history and
 * trash list vanished.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val opened = mutableListOf<JarooDatabase>()

    @After
    fun closeDatabases() {
        opened.forEach { it.close() }
        opened.clear()
    }

    @Test
    fun upgradeFromVersionOneKeepsUserRecords() {
        val name = "migration-keeps-records.db"
        createDatabase(name, version = 1)

        val db = open(name)

        val file = runBlocking { db.fileDao().getById(1) }
        assertNotNull("scan history was dropped during upgrade", file)
        assertEquals("/sdcard/DCIM/keep.jpg", file!!.path)
        assertEquals(1234L, file.sizeBytes)
        assertEquals("image/jpeg", file.mimeType)

        val trash = runBlocking { db.trashDao().getById(1) }
        assertNotNull("trash entry was dropped during upgrade", trash)
        assertEquals("/sdcard/Download/gone.zip", trash!!.originalPath)
        assertEquals(TrashState.TRASHED, trash.state)

        assertEquals(7, userVersion(db))
    }

    @Test
    fun upgradeFromVersionTwoAddsTheTrashJournal() {
        val name = "migration-journal.db"
        createDatabase(name, version = 2)

        val db = open(name)

        val active = runBlocking { db.trashDao().getById(1) }!!
        assertEquals(TrashState.TRASHED, active.state)
        assertEquals(null, active.pendingPath)

        val restored = runBlocking { db.trashDao().getById(2) }!!
        assertEquals(TrashState.RESTORED, restored.state)
        assertTrue(restored.isRestored)

        assertEquals(7, userVersion(db))
    }

    @Test
    fun upgradeFromVersionThreeBackfillsKindAndAddsFolders() {
        val name = "migration-kind.db"
        createDatabase(name, version = 3)

        val db = open(name)

        val file = runBlocking { db.fileDao().getById(1) }!!
        assertEquals("/sdcard/DCIM/keep.jpg", file.path)
        assertEquals("PHOTO", file.kind)
        assertEquals(7, userVersion(db))

        val folderId = runBlocking {
            db.emptyFolderDao().insert(
                EmptyFolder(path = "/sdcard/DCIM/empty", name = "empty", scanSessionId = 7)
            )
        }
        assertTrue(folderId > 0)
        assertEquals(1, runBlocking { db.emptyFolderDao().countBySession(7) })
    }

    @Test
    fun semanticTablesExistAndWorkAfterUpgrade() = runBlocking {
        val name = "migration-semantic.db"
        createDatabase(name, version = 1)

        val db = open(name)
        val dao = db.semanticDao()

        dao.upsert(
            SemanticVector(
                fileId = 1,
                path = "/sdcard/DCIM/keep.jpg",
                name = "keep.jpg",
                kind = "PHOTO",
                mimeType = "image/jpeg",
                sizeBytes = 1234,
                modifiedEpochMs = 111,
                vector = ByteArray(8),
                modelId = "embedding-test"
            )
        )
        assertEquals(1, dao.count())
        assertEquals("/sdcard/DCIM/keep.jpg", dao.getByPath("/sdcard/DCIM/keep.jpg")?.path)

        dao.upsertMeta(SemanticMeta(id = 1, modelId = "embedding-test", dimension = 256))
        assertEquals("embedding-test", dao.meta()?.modelId)
        assertEquals(256, dao.meta()?.dimension)
    }

    @Test
    fun upgradeFromVersionFourAddsPhotoInsightTables() = runBlocking {
        val name = "migration-photo.db"
        createDatabase(name, version = 4)

        val db = open(name)

        assertEquals(7, userVersion(db))
        db.photoMetadataDao().upsert(
            PhotoMetadata(
                path = "/sdcard/DCIM/keep.jpg",
                dominantColors = "#112233,#445566",
                source = "CAMERA",
                qualityScore = 80
            )
        )
        assertEquals(1, db.photoMetadataDao().count())
        assertEquals("CAMERA", db.photoMetadataDao().get("/sdcard/DCIM/keep.jpg")?.source)

        db.photoTagDao().upsertAll(listOf(PhotoTag("/sdcard/DCIM/keep.jpg", "ساحل", 0.8f)))
        assertEquals(listOf("ساحل"), db.photoTagDao().allTags())
    }

    @Test
    fun upgradeFromVersionFiveAddsFaceAndDocumentTables() = runBlocking {
        val name = "migration-face-docs.db"
        createDatabase(name, version = 5)

        val db = open(name)

        assertEquals(7, userVersion(db))
        db.faceSampleDao().upsertAll(
            listOf(
                FaceSample(
                    path = "/sdcard/DCIM/keep.jpg",
                    faceIndex = 0,
                    vector = ByteArray(8),
                    x = 1,
                    y = 2,
                    width = 3,
                    height = 4
                )
            )
        )
        assertEquals(1, db.faceSampleDao().count())

        db.documentChunkDao().upsertAll(
            listOf(
                DocumentChunk(
                    path = "/sdcard/Download/a.txt",
                    name = "a.txt",
                    chunkIndex = 0,
                    text = "hello",
                    vector = ByteArray(8),
                    modelId = "embedding-test"
                )
            )
        )
        assertEquals(1, db.documentChunkDao().count())

        db.documentSummaryDao().upsert(
            DocumentSummary(
                path = "/sdcard/Download/a.txt",
                summary = "خلاصه",
                modelId = "chat-test"
            )
        )
        assertEquals("خلاصه", db.documentSummaryDao().get("/sdcard/Download/a.txt")?.summary)
    }

    @Test
    fun upgradeFromVersionSixAddsFaceClusterNames() = runBlocking {
        val name = "migration-face-names.db"
        createDatabase(name, version = 6)

        val db = open(name)

        assertEquals(7, userVersion(db))
        db.faceClusterDao().upsert(ir.jaroo.data.db.entity.FaceCluster(clusterId = 3, name = "مامان"))
        assertEquals("مامان", db.faceClusterDao().nameOf(3))
        db.faceClusterDao().delete(3)
        assertEquals(null, db.faceClusterDao().nameOf(3))
    }

    @Test
    fun freshInstallCreatesUsableDatabase() = runBlocking {
        val name = "migration-fresh.db"
        context.deleteDatabase(name)

        val db = open(name)
        assertEquals(7, userVersion(db))
        assertEquals(0, db.semanticDao().count())

        val id = db.fileDao().insert(
            ScannedFile(
                path = "/sdcard/DCIM/new.jpg",
                name = "new.jpg",
                sizeBytes = 10,
                lastModifiedEpochMs = 1,
                mimeType = "image/jpeg",
                width = null,
                height = null,
                durationMs = null,
                scanSessionId = 1
            )
        )
        assertTrue(id > 0)
        assertEquals("/sdcard/DCIM/new.jpg", db.fileDao().getById(id)?.path)
    }

    private fun open(name: String): JarooDatabase =
        JarooDatabase.build(context, name).also { opened += it }

    private fun userVersion(db: JarooDatabase): Int =
        db.openHelper.readableDatabase
            .query("PRAGMA user_version")
            .use { cursor ->
                assertTrue(cursor.moveToFirst())
                cursor.getInt(0)
            }

    /**
     * Recreates the exact tables and indices of the given exported schema, then
     * seeds the rows a real user would have at that version.
     */
    private fun createDatabase(name: String, version: Int) {
        context.deleteDatabase(name)
        val path = context.getDatabasePath(name)
        path.parentFile?.mkdirs()

        val schema = readSchema(version)
        val raw = SQLiteDatabase.openOrCreateDatabase(path, null)
        try {
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                exec(raw, entity.getString("createSql"), table)
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    exec(raw, indices.getJSONObject(j).getString("createSql"), table)
                }
            }
            val setup = schema.optJSONArray("setupQueries")
            if (setup != null) {
                for (i in 0 until setup.length()) raw.execSQL(setup.getString(i))
            }

            raw.execSQL(
                """
                INSERT INTO scanned_files
                    (id, path, name, sizeBytes, lastModifiedEpochMs, mimeType,
                     width, height, durationMs, hashPrefix, hashFull, perceptualHash,
                     blurScore, scanSessionId, isDeleted, createdAt, updatedAt)
                VALUES
                    (1, '/sdcard/DCIM/keep.jpg', 'keep.jpg', 1234, 111, 'image/jpeg',
                     NULL, NULL, NULL, 'aa', 'bb', NULL,
                     NULL, 7, 0, 900, 900)
                """.trimIndent()
            )
            raw.execSQL(
                """
                INSERT INTO trash_entries
                    (id, originalPath, trashPath, name, sizeBytes, mimeType,
                     trashedAt, originalLastModified, scanSessionId,
                     isRestored, restoredAt, isPurged, purgedAt)
                VALUES
                    (1, '/sdcard/Download/gone.zip', '/sdcard/Android/media/ir.jaroo/trash/gone.zip',
                     'gone.zip', 999, 'application/zip', 950, 940, 7, 0, NULL, 0, NULL)
                """.trimIndent()
            )
            if (version >= 2) {
                raw.execSQL(
                    """
                    INSERT INTO trash_entries
                        (id, originalPath, trashPath, name, sizeBytes, mimeType,
                         trashedAt, originalLastModified, scanSessionId,
                         isRestored, restoredAt, isPurged, purgedAt)
                    VALUES
                        (2, '/sdcard/Download/back.zip', '/sdcard/Android/media/ir.jaroo/trash/back.zip',
                         'back.zip', 50, NULL, 950, 940, NULL, 1, 960, 0, NULL)
                    """.trimIndent()
                )
            }

            raw.version = version
        } finally {
            raw.close()
        }
    }

    private fun readSchema(version: Int): JSONObject {
        val stream = javaClass.classLoader!!
            .getResourceAsStream("ir.jaroo.data.db.JarooDatabase/$version.json")
            ?: error("exported schema $version.json is missing from the test classpath")
        val text = stream.bufferedReader().use { it.readText() }
        return JSONObject(text).getJSONObject("database")
    }

    private fun exec(db: SQLiteDatabase, sql: String, table: String) {
        db.execSQL(sql.replace("\${TABLE_NAME}", table))
    }
}
