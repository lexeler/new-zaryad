package com.lexeler.zaryad.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DayDao {
    @Query("SELECT * FROM day WHERE epochDay = :epochDay")
    fun observe(epochDay: Long): Flow<DayEntity?>

    @Query("SELECT * FROM day WHERE epochDay = :epochDay")
    suspend fun getOnce(epochDay: Long): DayEntity?

    @Query("SELECT * FROM day WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay")
    fun observeRange(from: Long, to: Long): Flow<List<DayEntity>>

    @Query("SELECT * FROM day ORDER BY epochDay")
    fun observeAll(): Flow<List<DayEntity>>

    @Upsert
    suspend fun upsert(day: DayEntity)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habit WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habit ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habit WHERE archived = 0 ORDER BY sortOrder, id")
    suspend fun getActiveOnce(): List<HabitEntity>

    @Query("SELECT * FROM habit ORDER BY sortOrder, id")
    suspend fun getAllOnce(): List<HabitEntity>

    @Query("SELECT * FROM habit WHERE id = :id")
    suspend fun getOnce(id: Long): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(habit: HabitEntity): Long

    @Update
    suspend fun update(habit: HabitEntity)

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM habit")
    suspend fun maxOrder(): Int

    @Query("SELECT COUNT(*) FROM habit WHERE archived = 0")
    suspend fun countActive(): Int
}

@Dao
interface HabitEntryDao {

    // --- Чтение ---

    @Query("SELECT * FROM habit_entry WHERE epochDay = :epochDay")
    fun observeForDay(epochDay: Long): Flow<List<HabitEntryEntity>>

    @Query("SELECT * FROM habit_entry WHERE epochDay = :epochDay")
    suspend fun getEntriesOnce(epochDay: Long): List<HabitEntryEntity>

    @Query("SELECT * FROM habit_entry WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay")
    fun observeRange(from: Long, to: Long): Flow<List<HabitEntryEntity>>

    @Query(
        "SELECT * FROM habit_entry WHERE habitId = :habitId AND epochDay = :epochDay AND slot = :slot LIMIT 1"
    )
    suspend fun getEntry(habitId: Long, epochDay: Long, slot: Int): HabitEntryEntity?

    /**
     * Для вычисления серии: число выполненных streak-слотов по дням.
     * Учитываются только неархивированные привычки с streakWeight = 1.
     */
    @Query(
        """
        SELECT he.epochDay AS epochDay, COUNT(*) AS entryCount
        FROM habit_entry he
        INNER JOIN habit h ON he.habitId = h.id
        WHERE h.archived = 0 AND h.streakWeight = 1
        GROUP BY he.epochDay
        """
    )
    fun observeStreakCountsPerDay(): Flow<List<DayStreakCount>>

    @Query(
        """
        SELECT he.epochDay AS epochDay, COUNT(*) AS entryCount
        FROM habit_entry he
        INNER JOIN habit h ON he.habitId = h.id
        WHERE h.archived = 0 AND h.streakWeight = 1
        GROUP BY he.epochDay
        """
    )
    suspend fun getStreakCountsOnce(): List<DayStreakCount>

    /** Число выполненных слотов по привычке за диапазон дней. */
    @Query(
        """
        SELECT he.habitId AS habitId, COUNT(*) AS completedSlots
        FROM habit_entry he
        WHERE he.epochDay BETWEEN :from AND :to
        GROUP BY he.habitId
        """
    )
    fun observeHabitTotalsInRange(from: Long, to: Long): Flow<List<HabitRangeTotal>>

    /** Год-хитмап (v3): число выполненных слотов по дням за диапазон. */
    @Query(
        """
        SELECT epochDay AS epochDay, COUNT(*) AS completedSlots
        FROM habit_entry
        WHERE epochDay BETWEEN :from AND :to
        GROUP BY epochDay ORDER BY epochDay
        """
    )
    fun observeDailyCompletionInRange(from: Long, to: Long): Flow<List<DayCompletion>>

    /** Год-хитмап и deep-dive одной привычки: выполненные слоты по дням за диапазон. */
    @Query(
        """
        SELECT epochDay AS epochDay, COUNT(*) AS completedSlots
        FROM habit_entry
        WHERE habitId = :habitId AND epochDay BETWEEN :from AND :to
        GROUP BY epochDay ORDER BY epochDay
        """
    )
    fun observeHabitDailyCompletion(habitId: Long, from: Long, to: Long): Flow<List<DayCompletion>>

    // --- Запись ---

    @Upsert
    suspend fun upsert(entry: HabitEntryEntity)

    @Query(
        "DELETE FROM habit_entry WHERE habitId = :habitId AND epochDay = :epochDay AND slot = :slot"
    )
    suspend fun delete(habitId: Long, epochDay: Long, slot: Int)

    /**
     * Атомарный toggle: проверяет существование и вставляет или удаляет.
     * @Transaction гарантирует атомарность — устраняет гонку из v1.
     */
    @Transaction
    suspend fun toggle(habitId: Long, epochDay: Long, slot: Int): Boolean {
        return if (getEntry(habitId, epochDay, slot) != null) {
            delete(habitId, epochDay, slot)
            false
        } else {
            upsert(HabitEntryEntity(habitId, epochDay, slot))
            true
        }
    }
}

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subject WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subject ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subject WHERE id = :id")
    suspend fun getOnce(id: Long): SubjectEntity?

    @Query("SELECT COUNT(*) FROM subject")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(subject: SubjectEntity): Long

    @Insert
    suspend fun insertAll(subjects: List<SubjectEntity>)

    @Update
    suspend fun update(subject: SubjectEntity)

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM subject")
    suspend fun maxOrder(): Int
}

@Dao
interface StudyDao {
    @Insert
    suspend fun insert(session: StudySessionEntity): Long

    @Query("SELECT * FROM study_session WHERE epochDay = :epochDay ORDER BY startMillis")
    fun observeForDay(epochDay: Long): Flow<List<StudySessionEntity>>

    @Query("SELECT COALESCE(SUM(durationSec), 0) FROM study_session WHERE epochDay = :epochDay")
    fun observeTotalForDay(epochDay: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(durationSec), 0) FROM study_session WHERE epochDay = :epochDay")
    suspend fun totalForDayOnce(epochDay: Long): Long

    @Query(
        "SELECT subjectId, SUM(durationSec) AS totalSec FROM study_session " +
            "WHERE epochDay = :epochDay GROUP BY subjectId"
    )
    fun observeSubjectTotalsForDay(epochDay: Long): Flow<List<SubjectTotal>>

    @Query(
        "SELECT subjectId, SUM(durationSec) AS totalSec FROM study_session " +
            "WHERE epochDay BETWEEN :from AND :to GROUP BY subjectId"
    )
    fun observeSubjectTotalsInRange(from: Long, to: Long): Flow<List<SubjectTotal>>

    @Query(
        "SELECT epochDay, SUM(durationSec) AS totalSec FROM study_session " +
            "WHERE epochDay BETWEEN :from AND :to GROUP BY epochDay ORDER BY epochDay"
    )
    fun observeDailyTotalsInRange(from: Long, to: Long): Flow<List<DayTotal>>

    /** Deep-dive предмета: секунды по дням за диапазон (хитмап, лучшие дни, месяцы). */
    @Query(
        "SELECT epochDay, SUM(durationSec) AS totalSec FROM study_session " +
            "WHERE subjectId = :subjectId AND epochDay BETWEEN :from AND :to " +
            "GROUP BY epochDay ORDER BY epochDay"
    )
    fun observeSubjectDailyTotalsInRange(subjectId: Long, from: Long, to: Long): Flow<List<DayTotal>>

    @Query("SELECT COALESCE(SUM(durationSec), 0) FROM study_session")
    fun observeTotalAllTime(): Flow<Long>
}

/**
 * Полный экспорт/импорт всех таблиц. Импорт — атомарная замена в одной транзакции:
 * сначала чистим (с учётом FK: записи до привычек), затем вставляем (привычки до записей).
 */
@Dao
interface BackupDao {
    @Query("SELECT * FROM habit") suspend fun allHabits(): List<HabitEntity>
    @Query("SELECT * FROM habit_entry") suspend fun allEntries(): List<HabitEntryEntity>
    @Query("SELECT * FROM subject") suspend fun allSubjects(): List<SubjectEntity>
    @Query("SELECT * FROM study_session") suspend fun allSessions(): List<StudySessionEntity>
    @Query("SELECT * FROM day") suspend fun allDays(): List<DayEntity>

    @Query("DELETE FROM habit_entry") suspend fun clearEntries()
    @Query("DELETE FROM habit") suspend fun clearHabits()
    @Query("DELETE FROM study_session") suspend fun clearSessions()
    @Query("DELETE FROM subject") suspend fun clearSubjects()
    @Query("DELETE FROM day") suspend fun clearDays()

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertHabits(items: List<HabitEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertEntries(items: List<HabitEntryEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSubjects(items: List<SubjectEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSessions(items: List<StudySessionEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertDays(items: List<DayEntity>)

    @Transaction
    suspend fun replaceAll(
        habits: List<HabitEntity>,
        entries: List<HabitEntryEntity>,
        subjects: List<SubjectEntity>,
        sessions: List<StudySessionEntity>,
        days: List<DayEntity>,
    ) {
        clearEntries()
        clearSessions()
        clearHabits()
        clearSubjects()
        clearDays()
        insertHabits(habits)
        insertSubjects(subjects)
        insertEntries(entries)
        insertSessions(sessions)
        insertDays(days)
    }
}
