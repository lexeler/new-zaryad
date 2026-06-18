package com.lexeler.zaryad.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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
)

class SettingsRepository(private val context: Context) {

    private companion object {
        val REMINDERS = booleanPreferencesKey("reminders_enabled")
        val MORNING_H = intPreferencesKey("morning_h")
        val MORNING_M = intPreferencesKey("morning_m")
        val EVENING_H = intPreferencesKey("evening_h")
        val EVENING_M = intPreferencesKey("evening_m")
        val GOAL_MIN = intPreferencesKey("daily_goal_min")
        val SPORT_GOAL = intPreferencesKey("sport_weekly_goal")
        val TIMER_START = longPreferencesKey("timer_start_millis")
        val TIMER_SUBJECT = longPreferencesKey("timer_subject_id")
    }

    private fun map(p: Preferences): Settings = Settings(
        remindersEnabled = p[REMINDERS] ?: true,
        morningHour = p[MORNING_H] ?: 8,
        morningMinute = p[MORNING_M] ?: 0,
        eveningHour = p[EVENING_H] ?: 21,
        eveningMinute = p[EVENING_M] ?: 30,
        dailyStudyGoalMin = p[GOAL_MIN] ?: 60,
        sportWeeklyGoal = p[SPORT_GOAL] ?: 3,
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
        }
    }

    // --- Активный таймер учёбы (источник правды, переживает kill процесса) ---

    /** millis старта; 0 — таймер не запущен. */
    val timerStart: Flow<Long> = context.dataStore.data.map { it[TIMER_START] ?: 0L }
    val timerSubject: Flow<Long> = context.dataStore.data.map { it[TIMER_SUBJECT] ?: -1L }

    suspend fun readTimerStart(): Long = context.dataStore.data.map { it[TIMER_START] ?: 0L }.first()
    suspend fun readTimerSubject(): Long = context.dataStore.data.map { it[TIMER_SUBJECT] ?: -1L }.first()

    suspend fun setTimer(startMillis: Long, subjectId: Long) {
        context.dataStore.edit {
            it[TIMER_START] = startMillis
            it[TIMER_SUBJECT] = subjectId
        }
    }

    suspend fun clearTimer() {
        context.dataStore.edit {
            it[TIMER_START] = 0L
            it.remove(TIMER_SUBJECT)
        }
    }
}
