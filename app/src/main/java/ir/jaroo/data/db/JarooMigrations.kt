package ir.jaroo.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Forward-only, data-preserving schema migrations.
 *
 * The application must never fall back to a destructive upgrade: losing the
 * user's scan history and trash records is worse than failing loudly. Every
 * shipped schema version gets an entry here, and every entry is covered by
 * [MigrationTest].
 */
object JarooMigrations {

    /**
     * Version 2 added the semantic index tables. Nothing existing changed, so
     * this is two `CREATE TABLE`s and one index — the wipe that shipped with
     * beta 8 was avoidable.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `semantic_vectors` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`fileId` INTEGER NOT NULL, " +
                    "`path` TEXT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`kind` TEXT NOT NULL, " +
                    "`mimeType` TEXT, " +
                    "`sizeBytes` INTEGER NOT NULL, " +
                    "`modifiedEpochMs` INTEGER NOT NULL, " +
                    "`vector` BLOB NOT NULL, " +
                    "`modelId` TEXT NOT NULL, " +
                    "`indexedAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_semantic_vectors_path` " +
                    "ON `semantic_vectors` (`path`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `semantic_meta` (" +
                    "`id` INTEGER NOT NULL, " +
                    "`modelId` TEXT NOT NULL, " +
                    "`dimension` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`))"
            )
        }
    }

    /**
     * Version 3 added the trash journal. Existing rows are mapped onto the new
     * states so a restored or purged entry is never mistaken for one still in
     * the trash.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `trash_entries` ADD COLUMN `state` TEXT NOT NULL DEFAULT 'TRASHED'"
            )
            db.execSQL(
                "ALTER TABLE `trash_entries` ADD COLUMN `pendingPath` TEXT"
            )
            db.execSQL(
                "UPDATE `trash_entries` SET `state` = 'RESTORED' WHERE `isRestored` = 1"
            )
            db.execSQL(
                "UPDATE `trash_entries` SET `state` = 'PURGED' WHERE `isPurged` = 1"
            )
        }
    }

    /**
     * Version 4 adds a file kind and the empty-folder table.
     *
     * `kind` is nullable at the SQL level so the ALTER is safe on every row;
     * the UPDATE immediately fills every existing row from its MIME type or
     * extension, so no screen ever sees a half-classified database.
     */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `scanned_files` ADD COLUMN `kind` TEXT")
            db.execSQL(
                """
                UPDATE `scanned_files` SET `kind` = CASE
                  WHEN `mimeType` LIKE 'image/%' THEN 'PHOTO'
                  WHEN `mimeType` LIKE 'video/%' THEN 'VIDEO'
                  WHEN `mimeType` LIKE 'audio/%' THEN 'AUDIO'
                  WHEN `mimeType` = 'application/vnd.android.package-archive' THEN 'APK'
                  WHEN `mimeType` = 'application/pdf' THEN 'DOCUMENT'
                  WHEN `mimeType` IN ('application/zip','application/x-rar-compressed','application/x-7z-compressed','application/gzip','application/x-tar') THEN 'ARCHIVE'
                  WHEN lower(`name`) LIKE '%.jpg' OR lower(`name`) LIKE '%.jpeg' OR lower(`name`) LIKE '%.png' OR lower(`name`) LIKE '%.webp' OR lower(`name`) LIKE '%.heic' OR lower(`name`) LIKE '%.heif' OR lower(`name`) LIKE '%.gif' OR lower(`name`) LIKE '%.bmp' OR lower(`name`) LIKE '%.tif' OR lower(`name`) LIKE '%.tiff' OR lower(`name`) LIKE '%.avif' OR lower(`name`) LIKE '%.dng' OR lower(`name`) LIKE '%.raw' THEN 'PHOTO'
                  WHEN lower(`name`) LIKE '%.mp4' OR lower(`name`) LIKE '%.mkv' OR lower(`name`) LIKE '%.avi' OR lower(`name`) LIKE '%.mov' OR lower(`name`) LIKE '%.webm' OR lower(`name`) LIKE '%.3gp' OR lower(`name`) LIKE '%.m4v' OR lower(`name`) LIKE '%.ts' OR lower(`name`) LIKE '%.flv' OR lower(`name`) LIKE '%.wmv' THEN 'VIDEO'
                  WHEN lower(`name`) LIKE '%.mp3' OR lower(`name`) LIKE '%.m4a' OR lower(`name`) LIKE '%.aac' OR lower(`name`) LIKE '%.wav' OR lower(`name`) LIKE '%.flac' OR lower(`name`) LIKE '%.ogg' OR lower(`name`) LIKE '%.opus' OR lower(`name`) LIKE '%.amr' OR lower(`name`) LIKE '%.wma' OR lower(`name`) LIKE '%.mid' OR lower(`name`) LIKE '%.midi' THEN 'AUDIO'
                  WHEN lower(`name`) LIKE '%.pdf' OR lower(`name`) LIKE '%.doc' OR lower(`name`) LIKE '%.docx' OR lower(`name`) LIKE '%.xls' OR lower(`name`) LIKE '%.xlsx' OR lower(`name`) LIKE '%.ppt' OR lower(`name`) LIKE '%.pptx' OR lower(`name`) LIKE '%.txt' OR lower(`name`) LIKE '%.rtf' OR lower(`name`) LIKE '%.odt' OR lower(`name`) LIKE '%.ods' OR lower(`name`) LIKE '%.odp' OR lower(`name`) LIKE '%.csv' OR lower(`name`) LIKE '%.md' OR lower(`name`) LIKE '%.epub' OR lower(`name`) LIKE '%.html' OR lower(`name`) LIKE '%.htm' OR lower(`name`) LIKE '%.xml' OR lower(`name`) LIKE '%.json' THEN 'DOCUMENT'
                  WHEN lower(`name`) LIKE '%.zip' OR lower(`name`) LIKE '%.rar' OR lower(`name`) LIKE '%.7z' OR lower(`name`) LIKE '%.tar' OR lower(`name`) LIKE '%.gz' OR lower(`name`) LIKE '%.tgz' OR lower(`name`) LIKE '%.bz2' OR lower(`name`) LIKE '%.xz' OR lower(`name`) LIKE '%.iso' OR lower(`name`) LIKE '%.jar' THEN 'ARCHIVE'
                  WHEN lower(`name`) LIKE '%.apk' OR lower(`name`) LIKE '%.apks' OR lower(`name`) LIKE '%.xapk' THEN 'APK'
                  ELSE 'OTHER'
                END
                """.trimIndent()
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `empty_folders` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`path` TEXT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`scanSessionId` INTEGER NOT NULL, " +
                    "`discoveredAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_empty_folders_scanSessionId_path` " +
                    "ON `empty_folders` (`scanSessionId`, `path`)"
            )
        }
    }

    /**
     * Version 5 adds per-photo insights and zero-shot tags. Both are additive
     * tables keyed by path, so no existing row is touched.
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `photo_metadata` (" +
                    "`path` TEXT NOT NULL, " +
                    "`dominantColors` TEXT, " +
                    "`latitude` REAL, " +
                    "`longitude` REAL, " +
                    "`source` TEXT, " +
                    "`qualityScore` INTEGER, " +
                    "`cameraMake` TEXT, " +
                    "`sizeBytes` INTEGER NOT NULL, " +
                    "`modifiedEpochMs` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`path`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `photo_tags` (" +
                    "`path` TEXT NOT NULL, " +
                    "`tag` TEXT NOT NULL, " +
                    "`score` REAL NOT NULL, " +
                    "PRIMARY KEY(`path`, `tag`))"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_photo_tags_tag` " +
                    "ON `photo_tags` (`tag`)"
            )
        }
    }

    /**
     * Version 6 adds face samples and document chunks/summaries. All three are
     * new tables; no existing row is touched.
     */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `face_samples` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`path` TEXT NOT NULL, " +
                    "`faceIndex` INTEGER NOT NULL, " +
                    "`vector` BLOB NOT NULL, " +
                    "`x` INTEGER NOT NULL, " +
                    "`y` INTEGER NOT NULL, " +
                    "`width` INTEGER NOT NULL, " +
                    "`height` INTEGER NOT NULL, " +
                    "`clusterId` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_face_samples_path` " +
                    "ON `face_samples` (`path`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_face_samples_clusterId` " +
                    "ON `face_samples` (`clusterId`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `document_chunks` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`path` TEXT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`chunkIndex` INTEGER NOT NULL, " +
                    "`text` TEXT NOT NULL, " +
                    "`vector` BLOB NOT NULL, " +
                    "`modelId` TEXT NOT NULL, " +
                    "`indexedAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_document_chunks_path` " +
                    "ON `document_chunks` (`path`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_document_chunks_chunkIndex` " +
                    "ON `document_chunks` (`chunkIndex`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `document_summaries` (" +
                    "`path` TEXT NOT NULL, " +
                    "`summary` TEXT NOT NULL, " +
                    "`modelId` TEXT NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`path`))"
            )
        }
    }

    /**
     * Version 7 adds user-given names for face clusters. Additive only.
     */
    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `face_clusters` (" +
                    "`clusterId` INTEGER NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`clusterId`))"
            )
        }
    }

    /** Every migration the app knows, in order. */
    val ALL: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7
    )
}
