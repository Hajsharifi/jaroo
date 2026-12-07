package ir.jaroo.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import ir.jaroo.data.db.dao.ChatDao
import ir.jaroo.data.db.dao.DuplicateGroupDao
import ir.jaroo.data.db.dao.EmptyFolderDao
import ir.jaroo.data.db.dao.ExplanationDao
import ir.jaroo.data.db.dao.DocumentChunkDao
import ir.jaroo.data.db.dao.DocumentSummaryDao
import ir.jaroo.data.db.dao.FaceClusterDao
import ir.jaroo.data.db.dao.FaceSampleDao
import ir.jaroo.data.db.dao.FileDao
import ir.jaroo.data.db.dao.PhotoMetadataDao
import ir.jaroo.data.db.dao.PhotoTagDao
import ir.jaroo.data.db.dao.ScanSessionDao
import ir.jaroo.data.db.dao.SemanticDao
import ir.jaroo.data.db.dao.TagDao
import ir.jaroo.data.db.dao.TrashDao
import ir.jaroo.data.db.entity.ChatMessage
import ir.jaroo.data.db.entity.DuplicateGroup
import ir.jaroo.data.db.entity.EmptyFolder
import ir.jaroo.data.db.entity.Explanation
import ir.jaroo.data.db.entity.DocumentChunk
import ir.jaroo.data.db.entity.DocumentSummary
import ir.jaroo.data.db.entity.FaceCluster
import ir.jaroo.data.db.entity.FaceSample
import ir.jaroo.data.db.entity.FileTag
import ir.jaroo.data.db.entity.FileTagCrossRef
import ir.jaroo.data.db.entity.PhotoMetadata
import ir.jaroo.data.db.entity.PhotoTag
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.db.entity.ScanSession
import ir.jaroo.data.db.entity.SemanticMeta
import ir.jaroo.data.db.entity.SemanticVector
import ir.jaroo.data.db.entity.TrashEntry

@Database(
    entities = [
        ScannedFile::class,
        FileTag::class,
        FileTagCrossRef::class,
        DuplicateGroup::class,
        EmptyFolder::class,
        ScanSession::class,
        TrashEntry::class,
        ChatMessage::class,
        Explanation::class,
        SemanticVector::class,
        SemanticMeta::class,
        PhotoMetadata::class,
        PhotoTag::class,
        FaceSample::class,
        FaceCluster::class,
        DocumentChunk::class,
        DocumentSummary::class
    ],
    version = 7,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class JarooDatabase : RoomDatabase() {
    abstract fun fileDao(): FileDao
    abstract fun tagDao(): TagDao
    abstract fun duplicateGroupDao(): DuplicateGroupDao
    abstract fun emptyFolderDao(): EmptyFolderDao
    abstract fun scanSessionDao(): ScanSessionDao
    abstract fun trashDao(): TrashDao
    abstract fun chatDao(): ChatDao
    abstract fun explanationDao(): ExplanationDao
    abstract fun semanticDao(): SemanticDao
    abstract fun photoMetadataDao(): PhotoMetadataDao
    abstract fun photoTagDao(): PhotoTagDao
    abstract fun faceSampleDao(): FaceSampleDao
    abstract fun faceClusterDao(): FaceClusterDao
    abstract fun documentChunkDao(): DocumentChunkDao
    abstract fun documentSummaryDao(): DocumentSummaryDao

    companion object {
        @Volatile private var INSTANCE: JarooDatabase? = null

        /**
         * The one way to build this database. Shared by the singleton below and
         * by migration tests, so what the tests open is exactly what ships.
         */
        internal fun build(context: Context, name: String = "jaroo.db"): JarooDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                JarooDatabase::class.java,
                name
            )
                .addMigrations(*JarooMigrations.ALL)
                .build()

        fun getInstance(context: Context): JarooDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context).also { INSTANCE = it }
            }
        }
    }
}