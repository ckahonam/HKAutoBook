package com.example.hkautobook.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.hkautobook.HKAutoBookApp
import com.example.hkautobook.util.AppUpdateChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 定期（每 12 小時，透過 AlarmManager.setInexactRepeating 省電排程）於背景檢查 GitHub Releases。
 * 若發現新版本且該版本尚未通知過，發出一次性系統通知提醒用戶點擊更新。
 */
class UpdateCheckReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_CHECK_APP_UPDATE) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? HKAutoBookApp ?: return@launch
                if (!app.userPreferences.isNotifyAppUpdatesNow()) return@launch

                val currentVersionName = runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
                }.getOrDefault("0.0.0")

                val now = System.currentTimeMillis()
                val update = AppUpdateChecker.checkForUpdate(currentVersionName).getOrNull() ?: return@launch

                app.userPreferences.saveUpdateCheckResult(
                    checkedAtMs = now,
                    tagName = update.tagName,
                    releaseUrl = update.releaseUrl,
                    apkDownloadUrl = update.apkDownloadUrl
                )

                val lastNotified = app.userPreferences.getLastNotifiedUpdateTagNow()
                if (AppUpdateChecker.shouldNotifyForTag(update.tagName, lastNotified)) {
                    val posted = AppUpdateChecker.showUpdateAvailableNotification(context, update)
                    if (posted) {
                        app.userPreferences.setLastNotifiedUpdateTag(update.tagName)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CHECK_APP_UPDATE = "com.example.hkautobook.action.CHECK_APP_UPDATE"
    }
}
