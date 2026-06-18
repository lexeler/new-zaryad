package com.lexeler.zaryad.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class Settings(
    val remindersEnabled: Boolean = true,
    val morningHour: Int = 8,
    val morningMinute: Int = 0,
    val eveningHour: Int = 21,
    val eveningMinute: Int = 30,
    val dailyStudyGoalMin: Int = 60,
    val sportWeeklyGoal: Int = 3,
    val pomodoroEnabled: Boolean = false,
    val pomodoroFocusMin: Int = 25,
    val pomodoroBreakMin: Int = 5,
    val accentKey: String = "lime",
    val celebratedEpochDay: Long = -1L,
    val onboardingComplete: Boolean = false,
    val graceEnabled: Boolean = false,
)

class SettingsRepository(private val context: Context) {

    companion object {
        // Значения ключа TIMER_STATE — состояние активного таймера учёбы.
        const val STATE_IDLE = "IDLE"
        const val STATE_RUNNING = "RUNNING"
        const val STATE_PAUSED = "PAUSED"

        private val REMINDERS = booleanPreferencesKey("reminders_enabled")
        private val MORNING_H = intPreferencesKey("morning_h")
        private val MORNING_M = intPreferencesKey("morning_m")
        private val EVENING_H = intPreferencesKey("evening_h")
        private val EVENING_M = intPreferencesKey("evening_m")
        private val GOAL_MIN = intPreferencesKey("daily_goal_min")
        private val SPORT_GOAL = intPreferencesKey("sport_weekly_goal")
        private val POMODORO_ON = booleanPreferencesKey("pomodoro_enabled")
        private val POMODORO_FOCUS = intPreferencesKey("pomodoro_focus_min")
        private val POMODORO_BREAK = intPreferencesKey("pomodoro_break_min")
        private val ACCENT_KEY = stringPreferencesKey("accent_key")
        private val CELEBRATED_DAY = longPreferencesKey("celebrated_epoch_day")
        private val ONBOARDING_DONE = booleanPreferencesKey("onboarding_complete")
        private val GRACE_ENABLED = booleanPreferencesKey("grace_enabled")
        private val TIMER_START = longPreferencesKey("timer_start_millis")
        private val TIMER_SUBJECT = longPreferencesKey("timer_subject_id")
        private val TIMER_PAUSED_ELAPSED_SEC = longPreferencesKey("timer_paused_elapsed_sec")
        private val TIMER_STATE = stringPreferencesKey("timer_state")
    }

    private fun map(p: Preferences): Settings = Settings(
        remindersEnabled = p[REMINDERS] ?: true,
        morningHour = p[MORNING_H] ?: 8,
        morningMinute = p[MORNING_M] ?: 0,
        eveningHour = p[EVENING_H] ?: 21,
        eveningMinute = p[EVENING_M] ?: 30,
        dailyStudyGoalMin = p[GOAL_MIN] ?: 60,
        sportWeeklyGoal = p[SPORT_GOAL] ?: 3,
        pomodoroEnabled = p[POMODORO_ON] ?: false,
        pomodoroFocusMin = p[POMODORO_FOCUS] ?: 25,
        pomodoroBreakMin = p[POMODORO_BREAK] ?: 5,
        accentKey = p[ACCENT_KEY] ?: "lime",
        celebratedEpochDay = p[CELEBRATED_DAY] ?: -1L,
        onboardingComplete = p[ONBOARDING_DONE] ?: false,
        graceEnabled = p[GRACE_ENABLED] ?: false,
    )

    val settings: Flow<Settings> = context.dataStore.data.map { map(it) }

    suspend fun current(): Settings = map(context.dataStore.data.first())

    suspend fun update(transform: (Settings) -> Settings) {
        context.dataStore.edit { p ->
            val next = transform(map(p))
            p[REMINDERS] = next.remindersEnabled
            p[MORNING_H] = next.morningHour
            p[MORNING_M] = next.morningMinute
            p[EVENING_H] = next.eveningHour
            p[EVENING_M] = next.eveningMinute
            p[GOAL_MIN] = next.dailyStudyGoalMin
            p[SPORT_GOAL] = next.sportWeeklyGoal
            p[POMODORO_ON] = next.pomodoroEnabled
            p[POMODORO_FOCUS] = next.pomodoroFocusMin
            p[POMODORO_BREAK] = next.pomodoroBreakMin
            p[ACCENT_KEY] = next.accentKey
            p[CELEBRATED_DAY] = next.celebratedEpochDay
            p[ONBOARDING_DONE] = next.onboardingComplete
            p[GRACE_ENABLED] = next.graceEnabled
        }
    }

    // --- Активный таймер учёбы (источник правды, переживает kill процесса) ---
    //
    // Полное накопленное время = pausedElapsedSec + (если RUNNING: (now - startMillis)/1000).
    // pausedElapsedSec копит время прошлых отрезков (до паузы); во время паузы оно заморожено.

    /** millis старта текущего отрезка; 0 — таймер не запущен. */
    val timerStart: Flow<Long> = context.dataStore.data.map { it[TIMER_START] ?: 0L }
    val timerSubject: Flow<Long> = context.dataStore.data.map { it[TIMER_SUBJECT] ?: -1L }

    /** Накопленные секунды прошлых отрезков (0 — таймер не на паузе и без прошлых отрезков). */
    val timerPausedElapsed: Flow<Long> = context.dataStore.data.map { it[TIMER_PAUSED_ELAPSED_SEC] ?: 0L }
    val timerState: Flow<String> = context.dataStore.data.map { it[TIMER_STATE] ?: STATE_IDLE }

    suspend fun readTimerStart(): Long = context.dataStore.data.map { it[TIMER_START] ?: 0L }.first()
    suspend fun readTimerSubject(): Long = context.dataStore.data.map { it[TIMER_SUBJECT] ?: -1L }.first()
    suspend fun readTimerPausedElapsed(): Long =
        context.dataStore.data.map { it[TIMER_PAUSED_ELAPSED_SEC] ?: 0L }.first()
    suspend fun readTimerState(): String =
        context.dataStore.data.map { it[TIMER_STATE] ?: STATE_IDLE }.first()

    /** Таймер пошёл (свежий старт или продолжение): startMillis — начало нового отрезка. */
    suspend fun setTimerRunning(startMillis: Long, subjectId: Long, pausedElapsedSec: Long) {
        context.dataStore.edit {
            it[TIMER_START] = startMillis
            it[TIMER_SUBJECT] = subjectId
            it[TIMER_PAUSED_ELAPSED_SEC] = pausedElapsedSec.coerceAtLeast(0)
            it[TIMER_STATE] = STATE_RUNNING
        }
    }

    /** Пауза: фиксируем полное накопленное время; отрезок остановлен. */
    suspend fun setTimerPaused(pausedElapsedSec: Long) {
        context.dataStore.edit {
            it[TIMER_PAUSED_ELAPSED_SEC] = pausedElapsedSec.coerceAtLeast(0)
            it[TIMER_STATE] = STATE_PAUSED
        }
    }

    suspend fun clearTimer() {
        context.dataStore.edit {
            it[TIMER_START] = 0L
            it.remove(TIMER_SUBJECT)
            it[TIMER_PAUSED_ELAPSED_SEC] = 0L
            it[TIMER_STATE] = STATE_IDLE
        }
    }
}
