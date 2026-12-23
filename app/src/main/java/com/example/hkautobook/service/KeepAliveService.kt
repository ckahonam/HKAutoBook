package com.example.hkautobook.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.hkautobook.MainActivity
import com.example.hkautobook.R

/**
 * 可選的前台保活服務（START_STICKY），透過低干擾常駐通知大幅降低 Samsung One UI 殺後台機率，
 * 並提供「手動記帳」快捷按鈕。
 */
class KeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_STICKY
    }

    private fun ensureChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.keep_alive_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.keep_alive_channel_desc)
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            REQUEST_CODE_OPEN_APP,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val quickAddIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_QUICK_ADD
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val quickAddPendingIntent = PendingIntent.getActivity(
            this,
            REQUEST_CODE_QUICK_ADD,
            quickAddIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bookkeeping)
            .setContentTitle(getString(R.string.keep_alive_title))
            .setContentText(getString(R.string.keep_alive_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(
                0,
                getString(R.string.keep_alive_action_manual_add),
                quickAddPendingIntent
            )
            .build()
    }

    companion object {
        const val CHANNEL_ID = "hk_autobook_keep_alive"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.example.hkautobook.action.STOP_KEEP_ALIVE"
        const val ACTION_QUICK_ADD = "com.example.hkautobook.action.QUICK_ADD"
        private const val REQUEST_CODE_OPEN_APP = 0
        private const val REQUEST_CODE_QUICK_ADD = 1

        fun isNotificationVisible(context: Context): Boolean {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false
            return manager.activeNotifications.any { it.id == NOTIFICATION_ID }
        }

        fun ensureNotificationVisible(context: Context) {
            if (!isNotificationVisible(context)) {
                start(context)
            }
        }

        fun scheduleRestoreCheck(context: Context, intervalHours: Int) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager
                ?: return
            val intent = Intent(context, KeepAliveCheckReceiver::class.java).apply {
                action = KeepAliveCheckReceiver.ACTION_CHECK_KEEP_ALIVE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_RESTORE_ALARM,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
            if (intervalHours <= 0) return

            val intervalMs = intervalHours * 60L * 60L * 1000L
            val triggerAt = android.os.SystemClock.elapsedRealtime() + intervalMs
            alarmManager.setInexactRepeating(
                android.app.AlarmManager.ELAPSED_REALTIME,
                triggerAt,
                intervalMs,
                pendingIntent
            )
        }

        fun cancelRestoreCheck(context: Context) {
            scheduleRestoreCheck(context, 0)
        }

        private const val REQUEST_CODE_RESTORE_ALARM = 2

        fun start(context: Context) {
            val intent = Intent(context, KeepAliveService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            cancelRestoreCheck(context)
            val intent = Intent(context, KeepAliveService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.stopService(intent)
            }
        }
    }
}
