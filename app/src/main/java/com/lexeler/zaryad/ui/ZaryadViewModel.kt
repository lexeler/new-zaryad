@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.lexeler.zaryad.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lexeler.zaryad.Graph
import com.lexeler.zaryad.data.db.DayEntity
import com.lexeler.zaryad.data.db.DayTotal
import com.lexeler.zaryad.data.db.SubjectEntity
import com.lexeler.zaryad.data.db.SubjectTotal
import com.lexeler.zaryad.data.prefs.Settings
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth
import com.lexeler.zaryad.domain.isStreakComplete
import com.lexeler.zaryad.domain.bestStreak
import com.lexeler.zaryad.domain.currentStreak
import com.lexeler.zaryad.reminder.ReminderScheduler
import com.lexeler.zaryad.timer.StudyTimerService
import com.lexeler.zaryad.util.todayEpochDay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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

    val subjects: StateFlow<List<SubjectEntity>> =
        repo.observeSubjects().stateIn(viewModelScope, started, emptyList())

    /** Все предметы, включая архивные — для пончиков/легенд с историей. */
    val allSubjects: StateFlow<List<SubjectEntity>> =
        repo.observeAllSubjects().stateIn(viewModelScope, started, emptyList())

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

    val streak: StateFlow<StreakInfo> =
        combine(repo.observeAllDays(), _today) { days, today ->
            val complete = days.filter { it.isStreakComplete }.map { it.epochDay }.toSet()
            StreakInfo(currentStreak(complete, today), bestStreak(complete))
        }.stateIn(viewModelScope, started, StreakInfo(0, 0))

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

    val weeklyDailyTotals: StateFlow<List<DayTotal>> =
        _today.flatMapLatest { repo.observeDailyTotalsInRange(it - 6, it) }
            .stateIn(viewModelScope, started, emptyList())

    val weeklySubjectTotals: StateFlow<List<SubjectTotal>> =
        _today.flatMapLatest { repo.observeSubjectTotalsInRange(it - 6, it) }
            .stateIn(viewModelScope, started, emptyList())

    val recentDays: StateFlow<List<DayEntity>> =
        _today.flatMapLatest { repo.observeDays(it - 29, it) }
            .stateIn(viewModelScope, started, emptyList())

    val totalStudySeconds: StateFlow<Long> =
        repo.observeStudyTotalAllTime().stateIn(viewModelScope, started, 0L)

    fun daysInMonth(ym: YearMonth): Flow<List<DayEntity>> =
        repo.observeDays(ym.atDay(1).toEpochDay(), ym.atEndOfMonth().toEpochDay())

    fun studyInMonth(ym: YearMonth): Flow<List<DayTotal>> =
        repo.observeDailyTotalsInRange(ym.atDay(1).toEpochDay(), ym.atEndOfMonth().toEpochDay())

    // --- Действия: привычки ---

    fun toggleExerciseMorning() = mutateToday { it.copy(exMorning = !it.exMorning) }
    fun toggleExerciseEvening() = mutateToday { it.copy(exEvening = !it.exEvening) }
    fun toggleTeethMorning() = mutateToday { it.copy(teethMorning = !it.teethMorning) }
    fun toggleTeethEvening() = mutateToday { it.copy(teethEvening = !it.teethEvening) }
    fun toggleSport() = mutateToday { it.copy(sport = !it.sport) }

    fun toggleField(epochDay: Long, transform: (DayEntity) -> DayEntity) {
        viewModelScope.launch { repo.updateDay(epochDay) { transform(it) } }
    }

    private fun mutateToday(transform: (DayEntity) -> DayEntity) {
        viewModelScope.launch { repo.updateDay(_today.value, transform) }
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
