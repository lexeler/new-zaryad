package com.lexeler.zaryad.data.repo

import android.content.Context
import com.lexeler.zaryad.data.backup.BackupData
import com.lexeler.zaryad.data.backup.BackupManager
import com.lexeler.zaryad.data.db.DayCompletion
import com.lexeler.zaryad.data.db.DayEntity
import com.lexeler.zaryad.data.db.DayStreakCount
import com.lexeler.zaryad.data.db.DayTotal
import com.lexeler.zaryad.data.db.HabitEntity
import com.lexeler.zaryad.data.db.HabitEntryEntity
import com.lexeler.zaryad.data.db.HabitRangeTotal
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.data.db.StudySessionEntity
import com.lexeler.zaryad.data.db.SubjectEntity
import com.lexeler.zaryad.data.db.SubjectTotal
import com.lexeler.zaryad.data.db.ZaryadDatabase
import com.lexeler.zaryad.data.prefs.SettingsRepository
import com.lexeler.zaryad.domain.DEFAULT_HABITS
import com.lexeler.zaryad.domain.DEFAULT_SUBJECTS
import com.lexeler.zaryad.domain.SUBJECT_PALETTE
import com.lexeler.zaryad.domain.currentStreak
import com.lexeler.zaryad.domain.currentStreakWithGrace
import com.lexeler.zaryad.util.epochDayOf
import com.lexeler.zaryad.util.todayEpochDay
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class ZaryadRepository(
    private val appContext: Context,
    db: ZaryadDatabase,
    val settings: SettingsRepository,
) {
    private val dayDao = db.dayDao()
    private val habitDao = db.habitDao()
    private val habitEntryDao = db.habitEntryDao()
    private val subjectDao = db.subjectDao()
    private val studyDao = db.studyDao()
    private val backupDao = db.backupDao()

    /** Хук обновления виджета; навешивается из Graph после инициализации виджета. */
    var onChanged: (() -> Unit)? = null

    private fun notifyChanged() = onChanged?.invoke()

    // --- Дни (заметки / календарь) ---

    fun observeDay(epochDay: Long): Flow<DayEntity?> = dayDao.observe(epochDay)
    fun observeDays(from: Long, to: Long): Flow<List<DayEntity>> = dayDao.observeRange(from, to)
    fun observeAllDays(): Flow<List<DayEntity>> = dayDao.observeAll()

    suspend fun getDayOnce(epochDay: Long): DayEntity =
        dayDao.getOnce(epochDay) ?: DayEntity(epochDay)

    /** Сохранить/очистить заметку дня. */
    suspend fun updateNote(epochDay: Long, note: String?) {
        val cur = dayDao.getOnce(epochDay) ?: DayEntity(epochDay)
        dayDao.upsert(cur.copy(note = note))
    }

    // --- Привычки: чтение ---

    fun observeHabits(): Flow<List<HabitEntity>> = habitDao.observeActive()
    fun observeAllHabits(): Flow<List<HabitEntity>> = habitDao.observeAll()

    suspend fun getHabitOnce(id: Long): HabitEntity? = habitDao.getOnce(id)
    suspend fun getActiveHabitsOnce(): List<HabitEntity> = habitDao.getActiveOnce()
    suspend fun getAllHabitsOnce(): List<HabitEntity> = habitDao.getAllOnce()

    fun observeEntriesForDay(epochDay: Long): Flow<List<HabitEntryEntity>> =
        habitEntryDao.observeForDay(epochDay)

    suspend fun getEntriesOnce(epochDay: Long): List<HabitEntryEntity> =
        habitEntryDao.getEntriesOnce(epochDay)

    fun observeEntriesInRange(from: Long, to: Long): Flow<List<HabitEntryEntity>> =
        habitEntryDao.observeRange(from, to)

    fun observeStreakCountsPerDay(): Flow<List<DayStreakCount>> =
        habitEntryDao.observeStreakCountsPerDay()

    fun observeHabitTotalsInRange(from: Long, to: Long): Flow<List<HabitRangeTotal>> =
        habitEntryDao.observeHabitTotalsInRange(from, to)

    fun observeDailyCompletionInRange(from: Long, to: Long): Flow<List<DayCompletion>> =
        habitEntryDao.observeDailyCompletionInRange(from, to)

    fun observeHabitDailyCompletion(habitId: Long, from: Long, to: Long): Flow<List<DayCompletion>> =
        habitEntryDao.observeHabitDailyCompletion(habitId, from, to)

    /**
     * Множество «закрытых» (по серии) дней одним запросом — для серии и маскота
     * виджета (без подписки на Flow). День закрыт, если выполнены все streak-слоты.
     */
    suspend fun completeStreakDaysOnce(): Set<Long> {
        val expected = habitDao.getAllOnce()
            .filter { !it.archived && it.streakWeight }
            .sumOf { it.slotsPerDay }
        if (expected == 0) return emptySet()
        return habitEntryDao.getStreakCountsOnce()
            .filter { it.entryCount >= expected }
            .map { it.epochDay }
            .toSet()
    }

    /** Текущая серия одним запросом — для виджета (без подписки на Flow). */
    suspend fun currentStreakOnce(today: Long): Int {
        val days = completeStreakDaysOnce()
        return if (settings.current().graceEnabled) {
            currentStreakWithGrace(days, today)
        } else {
            currentStreak(days, today)
        }
    }

    // --- Привычки: запись ---

    /** Toggle одного слота. Атомарен благодаря @Transaction в DAO. */
    suspend fun toggleHabitSlot(habitId: Long, epochDay: Long, slot: Int) {
        habitEntryDao.toggle(habitId, epochDay, slot)
        notifyChanged()
    }

    /** Установить значение счётчика. count = 0 → удалить строку. */
    suspend fun setCounter(habitId: Long, epochDay: Long, count: Int) {
        if (count > 0) {
            habitEntryDao.upsert(HabitEntryEntity(habitId, epochDay, slot = 0, count = count))
        } else {
            habitEntryDao.delete(habitId, epochDay, slot = 0)
        }
        notifyChanged()
    }

    /** Добавить новую пользовательскую привычку. */
    suspend fun addHabit(
        name: String,
        emoji: String,
        colorArgb: Int,
        type: HabitType,
        slotsPerDay: Int,
        target: Int = slotsPerDay,
        scheduleDays: Int = 127,
        streakWeight: Boolean = false,
        reminderEnabled: Boolean = false,
        reminderHour: Int = 9,
        reminderMinute: Int = 0,
    ): Long {
        val order = habitDao.maxOrder() + 1
        val today = LocalDate.now().toEpochDay()
        val slots = if (type == HabitType.COUNTER) 1 else slotsPerDay.coerceAtLeast(1)
        return habitDao.insert(
            HabitEntity(
                name = name.trim(),
                emoji = emoji,
                colorArgb = colorArgb,
                type = type.name,
                scheduleDays = scheduleDays,
                slotsPerDay = slots,
                target = if (type == HabitType.COUNTER) target.coerceAtLeast(1) else slots,
                sortOrder = order,
                createdEpochDay = today,
                streakWeight = streakWeight,
                reminderEnabled = reminderEnabled,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
            )
        ).also { notifyChanged() }
    }

    suspend fun updateHabit(habit: HabitEntity) {
        habitDao.update(habit)
        notifyChanged()
    }

    suspend fun archiveHabit(habit: HabitEntity) {
        habitDao.update(habit.copy(archived = true))
        notifyChanged()
    }

    /** Сидирование привычек при первом старте чистой v2-установки (без миграции). */
    suspend fun ensureHabitsSeeded() {
        if (habitDao.countActive() == 0) {
            val today = todayEpochDay()
            DEFAULT_HABITS.forEachIndexed { i, h ->
                habitDao.insert(
                    HabitEntity(
                        id = 0,
                        name = h.name,
                        emoji = h.emoji,
                        colorArgb = h.colorArgb,
                        type = h.type.name,
                        scheduleDays = 127,
                        slotsPerDay = h.slotsPerDay,
                        target = h.slotsPerDay,
                        sortOrder = i,
                        createdEpochDay = today,
                        streakWeight = h.streakWeight,
                    )
                )
            }
        }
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

    suspend fun studySecondsForDayOnce(epochDay: Long): Long = studyDao.totalForDayOnce(epochDay)

    fun observeSubjectTotalsForDay(epochDay: Long): Flow<List<SubjectTotal>> =
        studyDao.observeSubjectTotalsForDay(epochDay)

    fun observeSubjectTotalsInRange(from: Long, to: Long): Flow<List<SubjectTotal>> =
        studyDao.observeSubjectTotalsInRange(from, to)

    fun observeDailyTotalsInRange(from: Long, to: Long): Flow<List<DayTotal>> =
        studyDao.observeDailyTotalsInRange(from, to)

    fun observeSubjectDailyTotalsInRange(subjectId: Long, from: Long, to: Long): Flow<List<DayTotal>> =
        studyDao.observeSubjectDailyTotalsInRange(subjectId, from, to)

    fun observeStudyTotalAllTime(): Flow<Long> = studyDao.observeTotalAllTime()

    // --- Бэкап ---

    /** Сериализовать все данные и настройки в JSON. */
    suspend fun exportAll(exportedAtMillis: Long): String =
        BackupManager.export(
            habits = backupDao.allHabits(),
            entries = backupDao.allEntries(),
            subjects = backupDao.allSubjects(),
            sessions = backupDao.allSessions(),
            days = backupDao.allDays(),
            settings = settings.current(),
            exportedAtMillis = exportedAtMillis,
        )

    /** Полная замена данных + настроек в одной транзакции. Онбординг помечается пройденным. */
    suspend fun importAll(data: BackupData) {
        backupDao.replaceAll(data.habits, data.entries, data.subjects, data.sessions, data.days)
        settings.update {
            data.settings.copy(
                onboardingComplete = true,
                celebratedEpochDay = it.celebratedEpochDay,
            )
        }
        notifyChanged()
    }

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
