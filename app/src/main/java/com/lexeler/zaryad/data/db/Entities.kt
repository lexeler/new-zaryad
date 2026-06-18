package com.lexeler.zaryad.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "day")
data class DayEntity(
    @PrimaryKey val epochDay: Long,
    val exMorning: Boolean = false,
    val exEvening: Boolean = false,
    val teethMorning: Boolean = false,
    val teethEvening: Boolean = false,
    val sport: Boolean = false,
    val note: String? = null,
)

@Entity(tableName = "subject")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

@Entity(
    tableName = "study_session",
    indices = [Index("epochDay"), Index("subjectId")],
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val epochDay: Long,
    val startMillis: Long,
    val durationSec: Long,
)

/** Проекция: суммарные секунды по предмету. */
data class SubjectTotal(
    val subjectId: Long,
    @ColumnInfo(name = "totalSec") val totalSec: Long,
)

/** Проекция: суммарные секунды по дню. */
data class DayTotal(
    val epochDay: Long,
    @ColumnInfo(name = "totalSec") val totalSec: Long,
)
