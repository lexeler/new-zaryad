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
import com.lexeler.zaryad.data.prefs.SettingsRepository
import com.lexeler.zaryad.util.formatStopwatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Фоновый таймер учёбы. CPU в фоне не крутится: полное время =
 * pausedElapsedSec + (now - startMillis), где startMillis/pausedElapsedSec
 * хранятся в DataStore (переживают kill). Сервис нужен лишь для постоянного
 * уведомления (хронометр + кнопки) и для удержания процесса живым.
 *
 * Состояния: RUNNING (хронометр идёт) и PAUSED (хронометр заморожен).
 * На паузе FGS НЕ снимается (stopForeground не вызывается — безопаснее на API 34+),
 * меняется только содержимое уведомления.
 *
 * Важно: startForeground вызывается СРАЗУ (по данным из intent, без I/O),
 * а запись в DataStore/Room идёт асинхронно — чтобы не упереться в дедлайн FGS
 * и не блокировать главный поток. startMillis всегда абсолютный и передаётся в
 * intent, поэтому при redelivery после kill состояние восстанавливается без
 * потери накопленного времени.
 */
class StudyTimerService : Service() {

    companion object {
        const val ACTION_START = "com.lexeler.zaryad.timer.START"
        const val ACTION_STOP = "com.lexeler.zaryad.timer.STOP"
        const val ACTION_PAUSE = "com.lexeler.zaryad.timer.PAUSE"
        const val ACTION_RESUME = "com.lexeler.zaryad.timer.RESUME"
        const val EXTRA_START_MILLIS = "start_millis"
        const val EXTRA_SUBJECT_ID = "subject_id"
        const val EXTRA_SUBJECT_NAME = "subject_name"
        const val EXTRA_PAUSED_ELAPSED = "paused_elapsed_sec"
        private const val CHANNEL_ID = "study_timer"
        private const val NOTIF_ID = 1001

        /** Свежий старт занятия: startMillis — момент нажатия «Старт». */
        fun start(context: Context, subjectId: Long, subjectName: String, startMillis: Long) {
            val i = runningIntent(context, ACTION_START, subjectId, subjectName, startMillis, 0L)
            ContextCompat.startForegroundService(context, i)
        }

        /**
         * Продолжить после паузы (или восстановить RUNNING после kill).
         * startMillis — начало нового отрезка (now при возобновлении из UI,
         * либо сохранённый старт при восстановлении состояния).
         */
        fun resume(
            context: Context,
            subjectId: Long,
            subjectName: String,
            startMillis: Long,
            pausedElapsedSec: Long,
        ) {
            val i = runningIntent(context, ACTION_RESUME, subjectId, subjectName, startMillis, pausedElapsedSec)
            ContextCompat.startForegroundService(context, i)
        }

        /** Пауза: pausedElapsedSec — полное накопленное время на момент паузы. */
        fun pause(context: Context, subjectId: Long, subjectName: String, pausedElapsedSec: Long) {
            val i = Intent(context, StudyTimerService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(EXTRA_SUBJECT_ID, subjectId)
                putExtra(EXTRA_SUBJECT_NAME, subjectName)
                putExtra(EXTRA_PAUSED_ELAPSED, pausedElapsedSec)
            }
            context.startService(i)
        }

        /** Вызывать только из видимой Activity или из действия уведомления. */
        fun stop(context: Context) {
            val i = Intent(context, StudyTimerService::class.java).apply { action = ACTION_STOP }
            context.startService(i)
        }

        private fun runningIntent(
            context: Context,
            action: String,
            subjectId: Long,
            subjectName: String,
            startMillis: Long,
            pausedElapsedSec: Long,
        ) = Intent(context, StudyTimerService::class.java).apply {
            this.action = action
            putExtra(EXTRA_SUBJECT_ID, subjectId)
            putExtra(EXTRA_SUBJECT_NAME, subjectName)
            putExtra(EXTRA_START_MILLIS, startMillis)
            putExtra(EXTRA_PAUSED_ELAPSED, pausedElapsedSec)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = when (intent?.action) {
        ACTION_STOP -> {
            stopAndSave()
            START_NOT_STICKY
        }
        ACTION_PAUSE -> handlePause(intent)
        else -> handleRunning(intent) // ACTION_START / ACTION_RESUME / redelivery
    }

    /** Поднять/обновить уведомление с идущим хронометром. */
    private fun handleRunning(intent: Intent?): Int {
        val explicitStart = intent?.getLongExtra(EXTRA_START_MILLIS, -1L) ?: -1L
        val startMillis = explicitStart.takeIf { it > 0 } ?: System.currentTimeMillis()
        val pausedElapsed = (intent?.getLongExtra(EXTRA_PAUSED_ELAPSED, 0L) ?: 0L).coerceAtLeast(0)
        val subjectId = intent?.getLongExtra(EXTRA_SUBJECT_ID, -1L) ?: -1L
        val subjectName = intent?.getStringExtra(EXTRA_SUBJECT_NAME) ?: "Учёба"

        // Хронометр считает (now - when). Чтобы он показывал полное время,
        // сдвигаем точку отсчёта на накопленное на паузах: when = start - paused.
        val chronoBase = startMillis - pausedElapsed * 1000

        // 1) Сразу поднимаем foreground — никаких I/O до этого момента.
        startForegroundCompat(buildRunningNotification(chronoBase, subjectName))

        // 2) Персистим состояние таймера в фоне.
        scope.launch {
            try {
                val sid = if (subjectId >= 0) subjectId else Graph.settings.readTimerSubject()
                Graph.settings.setTimerRunning(startMillis, sid, pausedElapsed)
            } catch (_: Exception) {
            }
        }

        // Абсолютный startMillis в intent → redelivery восстанавливает время точно.
        // Без него (возобновление из уведомления) полагаемся на DataStore + сверку при открытии.
        return if (explicitStart > 0) START_REDELIVER_INTENT else START_NOT_STICKY
    }

    /** Перевести уведомление в состояние паузы (FGS не снимаем). */
    private fun handlePause(intent: Intent): Int {
        val pausedElapsed = intent.getLongExtra(EXTRA_PAUSED_ELAPSED, 0L).coerceAtLeast(0)
        val subjectId = intent.getLongExtra(EXTRA_SUBJECT_ID, -1L)
        val subjectName = intent.getStringExtra(EXTRA_SUBJECT_NAME) ?: "Учёба"

        startForegroundCompat(buildPausedNotification(pausedElapsed, subjectId, subjectName))

        scope.launch {
            try {
                Graph.settings.setTimerPaused(pausedElapsed)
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
                val paused = Graph.settings.readTimerPausedElapsed()
                val state = Graph.settings.readTimerState()
                val runSec = if (state == SettingsRepository.STATE_RUNNING && start > 0) {
                    (System.currentTimeMillis() - start) / 1000
                } else {
                    0L
                }
                val totalSec = paused + runSec
                val sessionStart = if (start > 0) start else System.currentTimeMillis()
                if (subjectId >= 0 && totalSec > 0) {
                    Graph.repository.addSession(subjectId, sessionStart, totalSec)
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

    private fun ensureChannel() {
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
    }

    private fun openIntent(): PendingIntent = PendingIntent.getActivity(
        this, 1,
        Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun stopIntent(): PendingIntent = PendingIntent.getService(
        this, 0,
        Intent(this, StudyTimerService::class.java).apply { action = ACTION_STOP },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun buildRunningNotification(chronoBase: Long, subjectName: String): Notification {
        ensureChannel()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_zaryad)
            .setContentTitle(subjectName)
            .setContentText("Идёт занятие")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(chronoBase)
            .setUsesChronometer(true)
            .setContentIntent(openIntent())
            .addAction(R.drawable.ic_stop, "Стоп", stopIntent())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun buildPausedNotification(pausedElapsedSec: Long, subjectId: Long, subjectName: String): Notification {
        ensureChannel()
        // Возобновление из уведомления: момент отсчёта нового отрезка вычислит сам
        // сервис (now), поэтому абсолютный startMillis в intent не кладём.
        val resumeIntent = Intent(this, StudyTimerService::class.java).apply {
            action = ACTION_RESUME
            putExtra(EXTRA_SUBJECT_ID, subjectId)
            putExtra(EXTRA_SUBJECT_NAME, subjectName)
            putExtra(EXTRA_PAUSED_ELAPSED, pausedElapsedSec)
        }
        val resumePending = PendingIntent.getService(
            this, 2, resumeIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_zaryad)
            .setContentTitle(subjectName)
            .setContentText("На паузе · ${formatStopwatch(pausedElapsedSec)}")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(false)
            .setContentIntent(openIntent())
            .addAction(R.drawable.ic_stat_zaryad, "Продолжить", resumePending)
            .addAction(R.drawable.ic_stop, "Стоп", stopIntent())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
