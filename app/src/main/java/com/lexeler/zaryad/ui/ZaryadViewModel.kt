@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.lexeler.zaryad.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lexeler.zaryad.Graph
import com.lexeler.zaryad.data.db.DayEntity
import com.lexeler.zaryad.data.db.DayTotal
import com.lexeler.zaryad.data.db.HabitEntity
import com.lexeler.zaryad.data.db.HabitEntryEntity
import com.lexeler.zaryad.data.db.HabitRangeTotal
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.data.db.SubjectEntity
import com.lexeler.zaryad.data.db.SubjectTotal
import com.lexeler.zaryad.data.prefs.Settings
import com.lexeler.zaryad.domain.bestStreak
import com.lexeler.zaryad.domain.currentStreak
import com.lexeler.zaryad.reminder.ReminderScheduler
import com.lexeler.zaryad.timer.StudyTimerService
import com.lexeler.zaryad.util.todayEpochDay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

data class StreakInfo(val current: Int, val best: Int)

data class TimerUi(
    val running: Boolean,
    val subjectId: Long,
    val subjectName: String,
    val color: Int,
    val startMillis: Long,
)

private const val ACCENT_INT = 0xFFB5FF3A.toInt()

class ZaryadViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Graph.repository
    private val settingsRepo = Graph.settings

    private val _today = MutableStateFlow(todayEpochDay())
    val today: StateFlow<Long> = _today

    fun refreshToday() {
        _today.value = todayEpochDay()
    }

    private val started = SharingStarted.WhileSubscribed(5_000)

    // --- Привычки ---

    val habits: StateFlow<List<HabitEntity>> =
        repo.observeHabits().stateIn(viewModelScope, started, emptyList())

    val allHabits: StateFlow<List<HabitEntity>> =
        repo.observeAllHabits().stateIn(viewModelScope, started, emptyList())

    val todayEntries: StateFlow<List<HabitEntryEntity>> =
        _today.flatMapLatest { repo.observeEntriesForDay(it) }
            .stateIn(viewModelScope, started, emptyList())

    fun entriesForDay(epochDay: Long): Flow<List<HabitEntryEntity>> =
        repo.observeEntriesForDay(epochDay)

    /** Карта epochDay → число выполненных streak-слотов (для календаря и статистики). */
    val streakCountsByDay: StateFlow<Map<Long, Int>> =
        repo.observeStreakCountsPerDay()
            .map { list -> list.associate { it.epochDay to it.entryCount } }
            .stateIn(viewModelScope, started, emptyMap())

    /** Сколько streak-слотов ожидается за день (сумма slotsPerDay активных streak-привычек). */
    val expectedStreakSlots: StateFlow<Int> =
        repo.observeAllHabits()
            .map { habits -> habits.filter { !it.archived && it.streakWeight }.sumOf { it.slotsPerDay } }
            .stateIn(viewModelScope, started, 0)

    /** Выполнение привычек за последние 30 дней (по числу слотов). */
    val recentHabitTotals: StateFlow<List<HabitRangeTotal>> =
        _today.flatMapLatest { repo.observeHabitTotalsInRange(it - 29, it) }
            .stateIn(viewModelScope, started, emptyList())

    // --- Предметы ---

    val subjects: StateFlow<List<SubjectEntity>> =
        repo.observeSubjects().stateIn(viewModelScope, started, emptyList())

    /** Все предметы, включая архивные — для пончиков/легенд с историей. */
    val allSubjects: StateFlow<List<SubjectEntity>> =
        repo.observeAllSubjects().stateIn(viewModelScope, started, emptyList())

    // --- Текущий день ---

    val todayDay: StateFlow<DayEntity> =
        _today.flatMapLatest { d -> repo.observeDay(d).map { it ?: DayEntity(d) } }
            .stateIn(viewModelScope, started, DayEntity(_today.value))

    val todayStudySeconds: StateFlow<Long> =
        _today.flatMapLatest { repo.observeStudyTotalForDay(it) }
            .stateIn(viewModelScope, started, 0L)

    val todaySubjectTotals =
        _today.flatMapLatest { repo.observeSubjectTotalsForDay(it) }
            .stateIn(viewModelScope, started, emptyList())

    val settings: StateFlow<Settings> =
        settingsRepo.settings.stateIn(viewModelScope, started, Settings())

    // --- Серия ---

    val streak: StateFlow<StreakInfo> =
        combine(
            repo.observeAllHabits(),
            repo.observeStreakCountsPerDay(),
            _today,
        ) { habits, counts, today ->
            val expected = habits
                .filter { !it.archived && it.streakWeight }
                .sumOf { it.slotsPerDay }
            if (expected == 0) {
                StreakInfo(0, 0)
            } else {
                val complete = counts
                    .filter { it.entryCount >= expected }
                    .map { it.epochDay }
                    .toSet()
                StreakInfo(currentStreak(complete, today), bestStreak(complete))
            }
        }.stateIn(viewModelScope, started, StreakInfo(0, 0))

    // --- Таймер ---

    val timer: StateFlow<TimerUi> =
        combine(settingsRepo.timerStart, settingsRepo.timerSubject, subjects) { start, subjId, subs ->
            if (start > 0L) {
                val s = subs.find { it.id == subjId }
                TimerUi(true, subjId, s?.name ?: "Учёба", s?.color ?: ACCENT_INT, start)
            } else {
                TimerUi(false, -1, "", ACCENT_INT, 0L)
            }
        }.stateIn(viewModelScope, started, TimerUi(false, -1, "", ACCENT_INT, 0L))

    /** Тикер раз в секунду для живого отображения elapsed. */
    val nowMillis: StateFlow<Long> =
        flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(1000)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(1000), System.currentTimeMillis())

    // --- Статистика учёбы ---

    val weeklyDailyTotals: StateFlow<List<DayTotal>> =
        _today.flatMapLatest { repo.observeDailyTotalsInRange(it - 6, it) }
            .stateIn(viewModelScope, started, emptyList())

    val weeklySubjectTotals: StateFlow<List<SubjectTotal>> =
        _today.flatMapLatest { repo.observeSubjectTotalsInRange(it - 6, it) }
            .stateIn(viewModelScope, started, emptyList())

    val totalStudySeconds: StateFlow<Long> =
        repo.observeStudyTotalAllTime().stateIn(viewModelScope, started, 0L)

    fun studyInMonth(ym: YearMonth): Flow<List<DayTotal>> =
        repo.observeDailyTotalsInRange(ym.atDay(1).toEpochDay(), ym.atEndOfMonth().toEpochDay())

    // --- Действия: привычки ---

    fun toggleHabitSlot(habitId: Long, epochDay: Long, slot: Int) {
        viewModelScope.launch { repo.toggleHabitSlot(habitId, epochDay, slot) }
    }

    fun incrementCounter(habitId: Long, epochDay: Long, current: Int) {
        viewModelScope.launch { repo.setCounter(habitId, epochDay, current + 1) }
    }

    fun decrementCounter(habitId: Long, epochDay: Long, current: Int) {
        viewModelScope.launch { repo.setCounter(habitId, epochDay, (current - 1).coerceAtLeast(0)) }
    }

    fun addHabit(
        name: String,
        emoji: String,
        colorArgb: Int,
        type: HabitType,
        slotsPerDay: Int,
        target: Int = slotsPerDay,
        scheduleDays: Int = 127,
        streakWeight: Boolean = false,
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.addHabit(name, emoji, colorArgb, type, slotsPerDay, target, scheduleDays, streakWeight)
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch { repo.updateHabit(habit) }
    }

    fun archiveHabit(habit: HabitEntity) {
        viewModelScope.launch { repo.archiveHabit(habit) }
    }

    fun updateNote(epochDay: Long, note: String?) {
        viewModelScope.launch { repo.updateNote(epochDay, note) }
    }

    // --- Действия: таймер ---

    fun startTimer(subject: SubjectEntity) {
        StudyTimerService.start(
            getApplication(),
            subject.id,
            subject.name,
            System.currentTimeMillis(),
        )
    }

    fun stopTimer() {
        StudyTimerService.stop(getApplication())
    }

    // --- Действия: предметы и настройки ---

    fun addSubject(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repo.addSubject(name) }
    }

    fun archiveSubject(subject: SubjectEntity) {
        viewModelScope.launch { repo.archiveSubject(subject) }
    }

    fun renameSubject(subject: SubjectEntity, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repo.renameSubject(subject, name) }
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        viewModelScope.launch { settingsRepo.update(transform) }
    }

    /** Меняет настройки напоминаний и сразу перепланирует будильники. */
    fun updateReminderSettings(transform: (Settings) -> Settings) {
        viewModelScope.launch {
            settingsRepo.update(transform)
            ReminderScheduler.applyFromSettings(getApplication())
        }
    }
}
