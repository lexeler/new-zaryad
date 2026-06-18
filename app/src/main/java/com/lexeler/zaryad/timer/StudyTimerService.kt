package com.lexeler.zaryad.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.lexeler.zaryad.Graph
import com.lexeler.zaryad.MainActivity
import com.lexeler.zaryad.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Фоновый таймер учёбы. CPU в фоне не крутится: elapsed = now - startMillis,
 * startMillis хранится в DataStore (переживает kill). Сервис нужен лишь для
 * постоянного уведомления с живым хронометром и кнопкой «Стоп».
 *
 * Важно: startForeground вызывается СРАЗУ (по данным из intent, без I/O),
 * а запись в DataStore/Room идёт асинхронно — чтобы не упереться в дедлайн FGS
 * и не блокировать главный поток.
 */
class StudyTimerService : Service() {

    companion object {
        const val ACTION_START = "com.lexeler.zaryad.timer.START"
        const val ACTION_STOP = "com.lexeler.zaryad.timer.STOP"
        const val EXTRA_START_MILLIS = "start_millis"
        const val EXTRA_SUBJECT_ID = "subject_id"
        const val EXTRA_SUBJECT_NAME = "subject_name"
        private const val CHANNEL_ID = "study_timer"
        private const val NOTIF_ID = 1001

        fun start(context: Context, subjectId: Long, subjectName: String, startMillis: Long) {
            val i = Intent(context, StudyTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SUBJECT_ID, subjectId)
                putExtra(EXTRA_SUBJECT_NAME, subjectName)
                putExtra(EXTRA_START_MILLIS, startMillis)
            }
            ContextCompat.startForegroundService(context, i)
        }

        /** Вызывать только из видимой Activity (приложение на переднем плане). */
        fun stop(context: Context) {
            val i = Intent(context, StudyTimerService::class.java).apply { action = ACTION_STOP }
            context.startService(i)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAndSave()
            return START_NOT_STICKY
        }

        val startMillis = intent?.getLongExtra(EXTRA_START_MILLIS, -1L)?.takeIf { it > 0 }
            ?: System.currentTimeMillis()
        val subjectId = intent?.getLongExtra(EXTRA_SUBJECT_ID, -1L) ?: -1L
        val subjectName = intent?.getStringExtra(EXTRA_SUBJECT_NAME) ?: "Учёба"

        // 1) Сразу поднимаем foreground — никаких I/O до этого момента.
        startForegroundCompat(buildNotification(startMillis, subjectName))

        // 2) Персистим состояние таймера в фоне.
        scope.launch {
            try {
                val sid = if (subjectId >= 0) subjectId else Graph.settings.readTimerSubject()
                Graph.settings.setTimer(startMillis, sid)
            } catch (_: Exception) {
            }
        }
        return START_REDELIVER_INTENT
    }

    private fun stopAndSave() {
        scope.launch {
            try {
                val start = Graph.settings.readTimerStart()
                val subjectId = Graph.settings.readTimerSubject()
                if (start > 0 && subjectId >= 0) {
                    Graph.repository.addSession(subjectId, start, (System.currentTimeMillis() - start) / 1000)
                }
                Graph.settings.clearTimer()
            } catch (_: Exception) {
            }
            withContext(Dispatchers.Main) {
                ServiceCompat.stopForeground(this@StudyTimerService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    private fun startForegroundCompat(notification: Notification) {
        when {
            Build.VERSION.SDK_INT >= 34 ->
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else ->
                startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(startMillis: Long, subjectName: String): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.channel_timer_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = getString(R.string.channel_timer_desc)
                    setShowBadge(false)
                },
            )
        }

        val stopPending = PendingIntent.getService(
            this, 0,
            Intent(this, StudyTimerService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val openPending = PendingIntent.getActivity(
            this, 1,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_zaryad)
            .setContentTitle(subjectName)
            .setContentText("Идёт занятие")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(startMillis)
            .setUsesChronometer(true)
            .setContentIntent(openPending)
            .addAction(R.drawable.ic_stop, "Стоп", stopPending)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
