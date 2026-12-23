package com.example.hkautobook.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.hkautobook.HKAutoBookApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 定期（6 / 12 / 24 小時）檢查前台保活通知是否被用戶按 Clear 清走，
 * 若已消失且保活開關仍開啟，則靜默補回通知及「手動記帳」快捷按鈕。
 */
class KeepAliveCheckReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_CHECK_KEEP_ALIVE) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? HKAutoBookApp ?: return@launch
                val listening = app.userPreferences.isListeningEnabledNow()
                val keepAlive = app.userPreferences.isKeepAliveEnabledNow()
                val intervalHours = app.userPreferences.getKeepAliveRestoreHoursNow()
                if (listening && keepAlive && intervalHours > 0) {
                    KeepAliveService.ensureNotificationVisible(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CHECK_KEEP_ALIVE = "com.example.hkautobook.action.CHECK_KEEP_ALIVE"
    }
}
