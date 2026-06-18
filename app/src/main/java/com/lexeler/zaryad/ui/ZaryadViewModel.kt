@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.lexeler.zaryad.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lexeler.zaryad.Graph
import com.lexeler.zaryad.data.backup.BackupManager
import com.lexeler.zaryad.data.backup.IncompatibleBackupException
import com.lexeler.zaryad.data.db.DayCompletion
import com.lexeler.zaryad.data.db.DayEntity
import com.lexeler.zaryad.data.db.DayTotal
import com.lexeler.zaryad.data.db.HabitEntity
import com.lexeler.zaryad.data.db.HabitEntryEntity
import com.lexeler.zaryad.data.db.HabitRangeTotal
import com.lexeler.zaryad.data.db.HabitType
import com.lexeler.zaryad.data.db.SubjectEntity
import com.lexeler.zaryad.data.db.SubjectTotal
import com.lexeler.zaryad.data.prefs.Settings
import com.lexeler.zaryad.data.prefs.SettingsRepository
import com.lexeler.zaryad.domain.DefaultHabit
import com.lexeler.zaryad.domain.MascotMood
import com.lexeler.zaryad.domain.bestStreak
import com.lexeler.zaryad.domain.currentStreak
import com.lexeler.zaryad.domain.currentStreakWithGrace
import com.lexeler.zaryad.domain.daysMissed
import com.lexeler.zaryad.domain.moodForState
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

/** Состояния фокус-таймера. CONFIRM — предмет выбран, но FGS ещё не запущен. */
enum class TimerState { IDLE, CONFIRM, RUNNING, PAUSED }

data class TimerUi(
    val state: TimerState,
    val subjectId: Long,
    val subjectName: String,
    val color: Int,
    val startMillis: Long,
    val pausedElapsedSec: Long,
)

private const val ACCENT_INT = 0xFFB5FF3A.toInt()

private val IDLE_TIMER = TimerUi(TimerState.IDLE, -1, "", ACCENT_INT, 0L, 0L)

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
            settingsRepo.settings,
        ) { habits, counts, today, s ->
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
                val cur = if (s.graceEnabled) currentStreakWithGrace(complete, today) else currentStreak(complete, today)
                StreakInfo(cur, bestStreak(complete))
            }
        }.stateIn(viewModelScope, started, StreakInfo(0, 0))

    // --- Кольца дня и маскот ---

    /** Все сегодняшние кольца (до двух BOOLEAN-привычек + учёба) закрыты. */
    val allRingsClosedToday: StateFlow<Boolean> =
        combine(habits, todayEntries, todayStudySeconds, settings) { habits, entries, studySec, s ->
            val ringHabits = habits.filter { it.type == HabitType.BOOLEAN.name }.take(2)
            val goalSec = (s.dailyStudyGoalMin * 60).coerceAtLeast(1)
            val boolDone = ringHabits.all { h ->
                entries.count { it.habitId == h.id } >= h.slotsPerDay.coerceAtLeast(1)
            }
            val studyDone = studySec.toFloat() / goalSec >= 1f
            ringHabits.isNotEmpty() && boolDone && studyDone
        }.stateIn(viewModelScope, started, false)

    /** Настроение маскота из серии, закрытия дня и пропусков. */
    val mascotMood: StateFlow<MascotMood> =
        combine(
            streak,
            allRingsClosedToday,
            streakCountsByDay,
            expectedStreakSlots,
            _today,
        ) { streak, allClosed, counts, expected, today ->
            val completeDays = if (expected > 0) {
                counts.filterValues { it >= expected }.keys
            } else {
                emptySet()
            }
            moodForState(streak.current, allClosed, daysMissed(completeDays, today))
        }.stateIn(viewModelScope, started, MascotMood.IDLE)

    /** Фиксируем, что празднование за этот день уже показано (одно за день, переживает рестарт). */
    fun markDayCelebrated(epochDay: Long) {
        viewModelScope.launch { settingsRepo.update { it.copy(celebratedEpochDay = epochDay) } }
    }

    // --- Таймер ---

    /** Выбранный, но ещё не запущенный предмет (состояние CONFIRM). Не персистится. */
    private val selectedSubjectId = MutableStateFlow<Long?>(null)

    private data class TimerPersisted(
        val start: Long,
        val subjectId: Long,
        val state: String,
        val pausedElapsedSec: Long,
    )

    private val timerPersisted: Flow<TimerPersisted> =
        combine(
            settingsRepo.timerStart,
            settingsRepo.timerSubject,
            settingsRepo.timerState,
            settingsRepo.timerPausedElapsed,
        ) { start, subjId, state, paused -> TimerPersisted(start, subjId, state, paused) }

    val timer: StateFlow<TimerUi> =
        combine(timerPersisted, subjects, selectedSubjectId) { p, subs, selected ->
            when (p.state) {
                SettingsRepository.STATE_RUNNING -> {
                    val s = subs.find { it.id == p.subjectId }
                    TimerUi(TimerState.RUNNING, p.subjectId, s?.name ?: "Учёба", s?.color ?: ACCENT_INT, p.start, p.pausedElapsedSec)
                }
                SettingsRepository.STATE_PAUSED -> {
                    val s = subs.find { it.id == p.subjectId }
                    TimerUi(TimerState.PAUSED, p.subjectId, s?.name ?: "Учёба", s?.color ?: ACCENT_INT, p.start, p.pausedElapsedSec)
                }
                else -> {
                    val s = selected?.let { sel -> subs.find { it.id == sel } }
                    if (s != null) {
                        TimerUi(TimerState.CONFIRM, s.id, s.name, s.color, 0L, 0L)
                    } else {
                        IDLE_TIMER
                    }
                }
            }
        }.stateIn(viewModelScope, started, IDLE_TIMER)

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

    // --- Год-хитмап и deep-dive ---

    /** Длина окна хитмапа: ~52 недели до сегодня включительно. */
    val yearSpanDays: Long = 363

    /** Учёба по дням за год — для хитмапа активности учёбы. */
    val yearStudyDaily: StateFlow<List<DayTotal>> =
        _today.flatMapLatest { repo.observeDailyTotalsInRange(it - yearSpanDays, it) }
            .stateIn(viewModelScope, started, emptyList())

    /** Выполненные слоты всех привычек по дням за год — для общего хитмапа привычек. */
    val yearHabitCompletion: StateFlow<List<DayCompletion>> =
        _today.flatMapLatest { repo.observeDailyCompletionInRange(it - yearSpanDays, it) }
            .stateIn(viewModelScope, started, emptyList())

    /** Deep-dive привычки: её выполненные слоты по дням за год. */
    fun habitYearCompletion(habitId: Long): Flow<List<DayCompletion>> =
        _today.flatMapLatest { repo.observeHabitDailyCompletion(habitId, it - yearSpanDays, it) }

    /** Deep-dive предмета: его секунды по дням за год. */
    fun subjectYearDaily(subjectId: Long): Flow<List<DayTotal>> =
        _today.flatMapLatest { repo.observeSubjectDailyTotalsInRange(subjectId, it - yearSpanDays, it) }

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
        reminderEnabled: Boolean = false,
        reminderHour: Int = 9,
        reminderMinute: Int = 0,
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.addHabit(
                name, emoji, colorArgb, type, slotsPerDay, target, scheduleDays, streakWeight,
                reminderEnabled, reminderHour, reminderMinute,
            )
            ReminderScheduler.applyHabitReminders(getApplication())
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repo.updateHabit(habit)
            ReminderScheduler.applyHabitReminders(getApplication())
        }
    }

    fun archiveHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repo.archiveHabit(habit)
            ReminderScheduler.applyHabitReminders(getApplication())
        }
    }

    /** Завершение онбординга: создаём выбранные привычки, применяем напоминания, ставим флаг. */
    fun completeOnboarding(
        habits: List<DefaultHabit>,
        remindersEnabled: Boolean,
        morningHour: Int,
        morningMinute: Int,
        eveningHour: Int,
        eveningMinute: Int,
    ) {
        viewModelScope.launch {
            habits.forEach { h ->
                repo.addHabit(
                    h.name, h.emoji, h.colorArgb, h.type, h.slotsPerDay, h.slotsPerDay, 127, h.streakWeight,
                )
            }
            settingsRepo.update {
                it.copy(
                    onboardingComplete = true,
                    remindersEnabled = remindersEnabled,
                    morningHour = morningHour,
                    morningMinute = morningMinute,
                    eveningHour = eveningHour,
                    eveningMinute = eveningMinute,
                )
            }
            ReminderScheduler.applyFromSettings(getApplication())
        }
    }

    // --- Бэкап (SAF) ---

    fun exportTo(uri: Uri, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = try {
                val json = repo.exportAll(System.currentTimeMillis())
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                    it.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("no stream")
                true
            } catch (_: Exception) {
                false
            }
            onDone(ok)
        }
    }

    fun importFrom(uri: Uri, onDone: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try {
                val text = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                } ?: throw IncompatibleBackupException("Не удалось открыть файл.")
                val data = BackupManager.parse(text)
                repo.importAll(data)
                ReminderScheduler.applyFromSettings(getApplication())
                ReminderScheduler.applyHabitReminders(getApplication())
                onDone(true, null)
            } catch (e: IncompatibleBackupException) {
                onDone(false, e.message)
            } catch (e: Exception) {
                onDone(false, "Не удалось импортировать данные.")
            }
        }
    }

    fun updateNote(epochDay: Long, note: String?) {
        viewModelScope.launch { repo.updateNote(epochDay, note) }
    }

    // --- Действия: таймер ---

    /** Тап по предмету: переход в CONFIRM (таймер ещё НЕ запущен). */
    fun selectSubject(subject: SubjectEntity) {
        selectedSubjectId.value = subject.id
    }

    /** Отмена выбора: CONFIRM → IDLE. */
    fun cancelSelection() {
        selectedSubjectId.value = null
    }

    /** «Старт» из CONFIRM: запускаем FGS и сбрасываем выбор. */
    fun startTimer() {
        val sid = selectedSubjectId.value ?: return
        val subject = subjects.value.find { it.id == sid } ?: return
        StudyTimerService.start(
            getApplication(),
            subject.id,
            subject.name,
            System.currentTimeMillis(),
        )
        selectedSubjectId.value = null
    }

    /** «Пауза»: фиксируем полное накопленное время и переводим сервис в паузу. */
    fun pauseTimer() {
        val t = timer.value
        if (t.state != TimerState.RUNNING) return
        val now = System.currentTimeMillis()
        val total = t.pausedElapsedSec + ((now - t.startMillis) / 1000).coerceAtLeast(0)
        StudyTimerService.pause(getApplication(), t.subjectId, t.subjectName, total)
    }

    /** «Продолжить»: новый отрезок стартует с текущего момента. */
    fun resumeTimer() {
        val t = timer.value
        if (t.state != TimerState.PAUSED) return
        StudyTimerService.resume(
            getApplication(),
            t.subjectId,
            t.subjectName,
            System.currentTimeMillis(),
            t.pausedElapsedSec,
        )
    }

    fun stopTimer() {
        selectedSubjectId.value = null
        StudyTimerService.stop(getApplication())
    }

    /**
     * Сверка таймера при старте процесса: если в DataStore остался активный
     * сеанс (RUNNING/PAUSED) — переподнимаем уведомление/FGS под сохранённое
     * состояние. Время не теряется: для RUNNING передаём абсолютный startMillis.
     */
    private fun reconcileTimer() {
        viewModelScope.launch {
            try {
                val state = settingsRepo.readTimerState()
                val subjectId = settingsRepo.readTimerSubject()
                val paused = settingsRepo.readTimerPausedElapsed()
                val name = repo.subjectOnce(subjectId)?.name ?: "Учёба"
                when (state) {
                    SettingsRepository.STATE_RUNNING -> {
                        val start = settingsRepo.readTimerStart()
                        if (start > 0 && subjectId >= 0) {
                            StudyTimerService.resume(getApplication(), subjectId, name, start, paused)
                        }
                    }
                    SettingsRepository.STATE_PAUSED -> {
                        if (subjectId >= 0) {
                            StudyTimerService.pause(getApplication(), subjectId, name, paused)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    init {
        reconcileTimer()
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
