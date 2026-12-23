package com.example.hkautobook.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.hkautobook.HKAutoBookApp
import com.example.hkautobook.util.AppUpdateChecker
import com.example.hkautobook.util.PermissionUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 開機或 App 更新後自動檢查權限，嘗試重新綁定 NotificationListenerService 並按設定恢復前台保活服務。
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    AppUpdateChecker.cleanupDownloadedApks(context)
                }
                val app = context.applicationContext as? HKAutoBookApp ?: return@launch
                val listeningEnabled = app.userPreferences.isListeningEnabledNow()
                val keepAliveEnabled = app.userPreferences.isKeepAliveEnabledNow()

                if (listeningEnabled && PermissionUtils.isNotificationListenerEnabled(context)) {
                    BookkeepingNotificationService.requestServiceRebind(context)
                }

                if (listeningEnabled && keepAliveEnabled) {
                    KeepAliveService.start(context)
                    val intervalHours = app.userPreferences.getKeepAliveRestoreHoursNow()
                    KeepAliveService.scheduleRestoreCheck(context, intervalHours)
                }

                val notifyUpdates = app.userPreferences.isNotifyAppUpdatesNow()
                AppUpdateChecker.scheduleBackgroundUpdateCheck(context, notifyUpdates)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
