package com.lexeler.zaryad.data.repo

import android.content.Context
import com.lexeler.zaryad.data.db.DayEntity
import com.lexeler.zaryad.data.db.DayTotal
import com.lexeler.zaryad.data.db.StudySessionEntity
import com.lexeler.zaryad.data.db.SubjectEntity
import com.lexeler.zaryad.data.db.SubjectTotal
import com.lexeler.zaryad.data.db.ZaryadDatabase
import com.lexeler.zaryad.data.prefs.SettingsRepository
import com.lexeler.zaryad.domain.DEFAULT_SUBJECTS
import com.lexeler.zaryad.domain.SUBJECT_PALETTE
import com.lexeler.zaryad.util.epochDayOf
import kotlinx.coroutines.flow.Flow

class ZaryadRepository(
    private val appContext: Context,
    db: ZaryadDatabase,
    val settings: SettingsRepository,
) {
    private val dayDao = db.dayDao()
    private val subjectDao = db.subjectDao()
    private val studyDao = db.studyDao()

    /** Хук обновления виджета; навешивается из Graph после инициализации виджета. */
    var onChanged: (() -> Unit)? = null

    private fun notifyChanged() = onChanged?.invoke()

    // --- Дни / привычки ---

    fun observeDay(epochDay: Long): Flow<DayEntity?> = dayDao.observe(epochDay)
    fun observeDays(from: Long, to: Long): Flow<List<DayEntity>> = dayDao.observeRange(from, to)
    fun observeAllDays(): Flow<List<DayEntity>> = dayDao.observeAll()

    suspend fun getDayOnce(epochDay: Long): DayEntity =
        dayDao.getOnce(epochDay) ?: DayEntity(epochDay)

    suspend fun studySecondsForDayOnce(epochDay: Long): Long = studyDao.totalForDayOnce(epochDay)

    suspend fun completeDaysOnce(): List<Long> = dayDao.completeDaysOnce()

    suspend fun updateDay(epochDay: Long, transform: (DayEntity) -> DayEntity) {
        val cur = dayDao.getOnce(epochDay) ?: DayEntity(epochDay)
        dayDao.upsert(transform(cur))
        notifyChanged()
    }

    // --- Предметы ---

    fun observeSubjects(): Flow<List<SubjectEntity>> = subjectDao.observeActive()

    /** Все предметы, включая архивные — для корректного отображения исторических данных. */
    fun observeAllSubjects(): Flow<List<SubjectEntity>> = subjectDao.observeAll()

    suspend fun subjectOnce(id: Long): SubjectEntity? = subjectDao.getOnce(id)

    suspend fun addSubject(name: String): Long {
        val order = subjectDao.maxOrder() + 1
        val color = SUBJECT_PALETTE[order % SUBJECT_PALETTE.size]
        return subjectDao.insert(SubjectEntity(name = name.trim(), color = color, sortOrder = order))
    }

    suspend fun renameSubject(subject: SubjectEntity, name: String) {
        subjectDao.update(subject.copy(name = name.trim()))
    }

    suspend fun archiveSubject(subject: SubjectEntity) {
        subjectDao.update(subject.copy(archived = true))
    }

    suspend fun ensureSeeded() {
        if (subjectDao.count() == 0) {
            subjectDao.insertAll(
                DEFAULT_SUBJECTS.mapIndexed { i, d ->
                    SubjectEntity(name = d.name, color = d.color, sortOrder = i)
                },
            )
        }
    }

    // --- Учёба ---

    fun observeSessionsForDay(epochDay: Long): Flow<List<StudySessionEntity>> =
        studyDao.observeForDay(epochDay)

    fun observeStudyTotalForDay(epochDay: Long): Flow<Long> =
        studyDao.observeTotalForDay(epochDay)

    fun observeSubjectTotalsForDay(epochDay: Long): Flow<List<SubjectTotal>> =
        studyDao.observeSubjectTotalsForDay(epochDay)

    fun observeSubjectTotalsInRange(from: Long, to: Long): Flow<List<SubjectTotal>> =
        studyDao.observeSubjectTotalsInRange(from, to)

    fun observeDailyTotalsInRange(from: Long, to: Long): Flow<List<DayTotal>> =
        studyDao.observeDailyTotalsInRange(from, to)

    fun observeStudyTotalAllTime(): Flow<Long> = studyDao.observeTotalAllTime()

    suspend fun addSession(subjectId: Long, startMillis: Long, durationSec: Long) {
        if (durationSec <= 0) return
        studyDao.insert(
            StudySessionEntity(
                subjectId = subjectId,
                epochDay = epochDayOf(startMillis),
                startMillis = startMillis,
                durationSec = durationSec,
            ),
        )
        notifyChanged()
    }
}
