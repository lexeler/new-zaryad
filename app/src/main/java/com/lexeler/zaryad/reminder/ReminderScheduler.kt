package com.lexeler.zaryad.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.lexeler.zaryad.Graph
import com.lexeler.zaryad.data.prefs.Settings
import java.time.LocalDateTime
import java.time.ZoneId

object ReminderScheduler {

    const val ACTION_FIRE = "com.lexeler.zaryad.reminder.FIRE"
    const val EXTRA_SLOT = "slot"
    const val SLOT_MORNING = "morning"
    const val SLOT_EVENING = "evening"
    private const val RC_MORNING = 101
    private const val RC_EVENING = 102

    fun apply(context: Context, settings: Settings) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        cancel(context, am, SLOT_MORNING, RC_MORNING)
        cancel(context, am, SLOT_EVENING, RC_EVENING)
        if (!settings.remindersEnabled) return
        scheduleAt(context, am, SLOT_MORNING, RC_MORNING, settings.morningHour, settings.morningMinute)
        scheduleAt(context, am, SLOT_EVENING, RC_EVENING, settings.eveningHour, settings.eveningMinute)
    }

    suspend fun applyFromSettings(context: Context) {
        Graph.init(context)
        apply(context, Graph.settings.current())
    }

    suspend fun rescheduleSlot(context: Context, slot: String) {
        Graph.init(context)
        val s = Graph.settings.current()
        if (!s.remindersEnabled) return
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        if (slot == SLOT_MORNING) {
            scheduleAt(context, am, SLOT_MORNING, RC_MORNING, s.morningHour, s.morningMinute)
        } else {
            scheduleAt(context, am, SLOT_EVENING, RC_EVENING, s.eveningHour, s.eveningMinute)
        }
    }

    private fun scheduleAt(context: Context, am: AlarmManager, slot: String, rc: Int, hour: Int, minute: Int) {
        val pi = pendingIntent(context, slot, rc)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger(hour, minute), pi)
    }

    private fun cancel(context: Context, am: AlarmManager, slot: String, rc: Int) {
        am.cancel(pendingIntent(context, slot, rc))
    }

    private fun pendingIntent(context: Context, slot: String, rc: Int): PendingIntent {
        val intent = Intent(context, ReminderFireReceiver::class.java).apply {
            action = ACTION_FIRE
            putExtra(EXTRA_SLOT, slot)
        }
        return PendingIntent.getBroadcast(
            context, rc, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun nextTrigger(hour: Int, minute: Int): Long {
        val now = LocalDateTime.now()
        var t = now.withHour(hour.coerceIn(0, 23)).withMinute(minute.coerceIn(0, 59)).withSecond(0).withNano(0)
        if (!t.isAfter(now)) t = t.plusDays(1)
        return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
}
