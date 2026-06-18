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

    private fun showNotification(context: Context, slot: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.channel_reminder_name), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = context.getString(R.string.channel_reminder_desc)
                },
            )
        }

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
