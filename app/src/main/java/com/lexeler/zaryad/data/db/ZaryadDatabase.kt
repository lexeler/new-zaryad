package com.lexeler.zaryad.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DayEntity::class,
        HabitEntity::class,
        HabitEntryEntity::class,
        SubjectEntity::class,
        StudySessionEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class ZaryadDatabase : RoomDatabase() {
    abstract fun dayDao(): DayDao
    abstract fun habitDao(): HabitDao
    abstract fun habitEntryDao(): HabitEntryDao
    abstract fun subjectDao(): SubjectDao
    abstract fun studyDao(): StudyDao
    abstract fun backupDao(): BackupDao

    companion object {
        @Volatile private var instance: ZaryadDatabase? = null

        fun get(context: Context): ZaryadDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZaryadDatabase::class.java,
                    "zaryad.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
    }
}
