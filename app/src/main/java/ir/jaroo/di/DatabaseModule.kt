package ir.jaroo.di

import android.content.Context
import androidx.room.Room
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.data.repo.TrashRepository

object DatabaseModule {

    fun provideDatabase(context: Context): JarooDatabase {
        return Room.databaseBuilder(
            context.applicationContext,
            JarooDatabase::class.java,
            "jaroo.db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    fun provideFileRepository(database: JarooDatabase): FileRepository =
        FileRepository(database)

    fun provideScanRepository(database: JarooDatabase): ScanRepository =
        ScanRepository(database)

    fun provideTrashRepository(database: JarooDatabase): TrashRepository =
        TrashRepository(database)

    fun provideSettingsRepository(context: Context): SettingsRepository =
        SettingsRepository(context)
}