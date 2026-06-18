package com.lexeler.zaryad

import android.app.Application
import androidx.glance.appwidget.updateAll
import com.lexeler.zaryad.reminder.ReminderScheduler
import com.lexeler.zaryad.widget.DayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ZaryadApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch { Graph.repository.ensureSeeded() }
        scope.launch {
            // Онбординг: мигрированные/существующие пользователи (с привычками) его не видят —
            // помечаем флаг сразу. Свежая установка без привычек пройдёт онбординг, который
            // сам создаст выбранные привычки, поэтому здесь НЕ сидируем заранее.
            val s = Graph.settings.current()
            val hasHabits = Graph.repository.getActiveHabitsOnce().isNotEmpty()
            if (!s.onboardingComplete && hasHabits) {
                Graph.settings.update { it.copy(onboardingComplete = true) }
            } else if (s.onboardingComplete && !hasHabits) {
                Graph.repository.ensureHabitsSeeded() // страховка от пустого состояния
            }
            ReminderScheduler.applyFromSettings(this@ZaryadApp)
            ReminderScheduler.applyHabitReminders(this@ZaryadApp)
        }
        // При любом изменении данных обновляем виджет на главном экране.
        Graph.repository.onChanged = {
            scope.launch { DayWidget().updateAll(applicationContext) }
        }
        // На старте процесса перерисовываем виджет — гарантируем актуальный день.
        scope.launch { DayWidget().updateAll(applicationContext) }
    }
}
