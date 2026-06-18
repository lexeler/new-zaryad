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
        scope.launch { Graph.repository.ensureHabitsSeeded() }
        scope.launch { ReminderScheduler.applyFromSettings(this@ZaryadApp) }
        // При любом изменении данных обновляем виджет на главном экране.
        Graph.repository.onChanged = {
            scope.launch { DayWidget().updateAll(applicationContext) }
        }
        // На старте процесса перерисовываем виджет — гарантируем актуальный день.
        scope.launch { DayWidget().updateAll(applicationContext) }
    }
}
