package com.lexeler.zaryad.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DayEntity::class, SubjectEntity::class, StudySessionEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class ZaryadDatabase : RoomDatabase() {
    abstract fun dayDao(): DayDao
    abstract fun subjectDao(): SubjectDao
    abstract fun studyDao(): StudyDao

    companion object {
        @Volatile private var instance: ZaryadDatabase? = null

        fun get(context: Context): ZaryadDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZaryadDatabase::class.java,
                    "zaryad.db",
                ).build().also { instance = it }
            }
    }
}
