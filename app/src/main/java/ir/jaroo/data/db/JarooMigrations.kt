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

    /** Every migration the app knows, in order. */
    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
