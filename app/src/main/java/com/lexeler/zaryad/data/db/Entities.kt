package com.lexeler.zaryad.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * День — теперь только якорь для заметки (булевы привычки переехали в [HabitEntryEntity]).
 * Используется заметками дня и PDF-календарём.
 */
@Entity(tableName = "day")
data class DayEntity(
    @PrimaryKey val epochDay: Long,
    val note: String? = null,
)

/**
 * Определение привычки, созданной пользователем (или мигрированной из v1).
 * type хранится как String (HabitType.name) — совместимо с SQL-миграцией без конвертера.
 * scheduleDays — битовая маска дней: бит 0 = пн, ..., бит 6 = вс; 127 = каждый день.
 * slotsPerDay — сколько раз за день (1 = один раз, 2 = утром и вечером).
 * target — для COUNTER: целевое значение; для BOOLEAN: равно slotsPerDay.
 * streakWeight — учитывается ли в общей серии дня.
 */
@Entity(tableName = "habit")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val colorArgb: Int,
    val type: String,           // HabitType.name: "BOOLEAN" | "COUNTER"
    val scheduleDays: Int,      // битовая маска, 127 = ежедневно
    val slotsPerDay: Int,       // 1..N (для COUNTER всегда 1)
    val target: Int,            // для COUNTER: цель; для BOOLEAN: = slotsPerDay
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val createdEpochDay: Long,
    val streakWeight: Boolean = true,
    // Индивидуальное напоминание (per-habit). reminderEnabled=false → будильник не ставится.
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
)

/** Тип привычки. TIMED зарезервирован для v3 — таймер учёбы остаётся отдельным. */
enum class HabitType { BOOLEAN, COUNTER, TIMED }

/**
 * Запись о выполнении одного слота привычки за конкретный день.
 *
 * Для BOOLEAN:
 *   Строка присутствует → слот выполнен. Удалить строку = снять галку. count всегда 1.
 *
 * Для COUNTER:
 *   Всегда slot = 0. count = текущее значение счётчика. Удалить строку = сбросить в 0.
 *
 * Внешний ключ с CASCADE удаляет записи при архивировании/удалении привычки.
 */
@Entity(
    tableName = "habit_entry",
    primaryKeys = ["habitId", "epochDay", "slot"],
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["epochDay"]),
        Index(value = ["habitId", "epochDay"]),
    ],
)
data class HabitEntryEntity(
    val habitId: Long,
    val epochDay: Long,
    val slot: Int,
    val count: Int = 1,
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

/** Проекция: число streak-слотов за день (для вычисления серии). */
data class DayStreakCount(
    val epochDay: Long,
    @ColumnInfo(name = "entryCount") val entryCount: Int,
)

/** Проекция: число выполненных слотов по привычке за диапазон дней. */
data class HabitRangeTotal(
    val habitId: Long,
    @ColumnInfo(name = "completedSlots") val completedSlots: Int,
)

/** Проекция: число выполненных слотов по дням за диапазон (для год-хитмапа в v3). */
data class DayCompletion(
    val epochDay: Long,
    @ColumnInfo(name = "completedSlots") val completedSlots: Int,
)
