package com.lexeler.zaryad.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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

    @Query("SELECT epochDay FROM day WHERE exMorning = 1 AND exEvening = 1")
    suspend fun completeDaysOnce(): List<Long>

    @Upsert
    suspend fun upsert(day: DayEntity)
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

    @Query("SELECT COALESCE(SUM(durationSec), 0) FROM study_session")
    fun observeTotalAllTime(): Flow<Long>
}
