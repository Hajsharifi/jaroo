package ir.jaroo.di

import android.content.Context
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.data.repo.TrashRepository

object DatabaseModule {

    /**
     * One database instance per process. Building a new [Room][androidx.room.Room]
     * instance per ViewModel meant several connection pools and invalidation
     * trackers over the same file; the singleton lives in [JarooDatabase].
     */
    fun provideDatabase(context: Context): JarooDatabase =
        JarooDatabase.getInstance(context)

    fun provideFileRepository(database: JarooDatabase): FileRepository =
        FileRepository(database)

    fun provideScanRepository(database: JarooDatabase): ScanRepository =
        ScanRepository(database)

    fun provideTrashRepository(database: JarooDatabase): TrashRepository =
        TrashRepository(database)

    fun provideSettingsRepository(context: Context): SettingsRepository =
        SettingsRepository(context)
}
