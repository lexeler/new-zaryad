package com.lexeler.zaryad.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.lexeler.zaryad.MainActivity
import com.lexeler.zaryad.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Неэкспортированный приёмник срабатывания будильника: показать уведомление и перепланировать. */
class ReminderFireReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_FIRE) return
        val app = context.applicationContext
        val habitId = intent.getLongExtra(ReminderScheduler.EXTRA_HABIT_ID, -1L)
        if (habitId > 0) {
            // Индивидуальное напоминание привычки — нужен доступ к БД, всё в goAsync.
            val pending = goAsync()
            CoroutineScope(Dispatchers.Default).launch {
                try {
                    com.lexeler.zaryad.Graph.init(app)
                    val h = com.lexeler.zaryad.Graph.repository.getHabitOnce(habitId)
                    if (h != null && h.reminderEnabled && !h.archived) {
                        showHabitNotification(app, h)
                        ReminderScheduler.rescheduleHabit(app, habitId)
                    }
                } finally {
                    pending.finish()
                }
            }
            return
        }
        val slot = intent.getStringExtra(ReminderScheduler.EXTRA_SLOT) ?: ReminderScheduler.SLOT_MORNING
        showNotification(app, slot)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ReminderScheduler.rescheduleSlot(app, slot)
            } finally {
                pending.finish()
            }
        }
    }

    private fun showHabitNotification(context: Context, habit: com.lexeler.zaryad.data.db.HabitEntity) {
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_zaryad)
            .setContentTitle("${habit.emoji} ${habit.name}")
            .setContentText("Пора отметить — не теряй заряд!")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .build()
        nm(context).notify(3000 + habit.id.toInt(), notif)
    }

    private fun nm(context: Context): NotificationManager =
        context.getSystemService(NotificationManager::class.java)

    private fun ensureChannel(context: Context) {
        val nm = nm(context)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.channel_reminder_name), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = context.getString(R.string.channel_reminder_desc)
                },
            )
        }
    }

    private fun showNotification(context: Context, slot: String) {
        ensureChannel(context)
        val nm = nm(context)

        val (title, text, id) = if (slot == ReminderScheduler.SLOT_MORNING) {
            Triple("Доброе утро! ⚡", "Время зарядки. Заряди день с самого утра.", 2001)
        } else {
            Triple("Вечер 🌙", "Сделай зарядку и почисти зубы перед сном.", 2002)
        }

        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_zaryad)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .build()

        nm.notify(id, notif)
    }

    private companion object {
        const val CHANNEL_ID = "reminders"
    }
}
