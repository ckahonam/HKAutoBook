package com.example.hkautobook.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.hkautobook.HKAutoBookApp
import com.example.hkautobook.data.local.RawNotificationEntity
import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.data.preferences.DefaultWhitelistApps
import com.example.hkautobook.data.repository.TransactionRepository
import com.example.hkautobook.parser.DefaultTransactionParser
import com.example.hkautobook.parser.TransactionParser
import com.example.hkautobook.util.DeduplicationHelper
import com.example.hkautobook.util.DuplicateReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

sealed class NotificationProcessResult {
    data object IgnoredNotWhitelisted : NotificationProcessResult()
    data object IgnoredDisabled : NotificationProcessResult()
    data class NotParsed(val rawLogId: Long) : NotificationProcessResult()
    data class SkippedDuplicate(val rawLogId: Long, val reason: DuplicateReason) : NotificationProcessResult()
    data class Saved(val rawLogId: Long, val transactionId: Long, val merchant: String, val amount: Double, val currency: String) : NotificationProcessResult()
}

/**
 * 核心通知監聽服務：僅讀取用戶白名單內的銀行 / 電子錢包 / 支付 App 通知，
 * 經解析引擎與跨 App 防重複機制後寫入本地 Room Database。
 */
class BookkeepingNotificationService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val parser: TransactionParser = DefaultTransactionParser()

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "NotificationListenerService connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.w(TAG, "NotificationListenerService disconnected, requesting rebind...")
        runCatching {
            requestRebind(ComponentName(this, BookkeepingNotificationService::class.java))
        }.onFailure { err ->
            Log.e(TAG, "Failed to request rebind", err)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val shortText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val text = if (bigText.isNotBlank()) bigText else shortText

        // 略過空的群組摘要通知
        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        if ((title.isBlank() && text.isBlank()) || (isGroupSummary && text.isBlank())) {
            return
        }

        val timestamp = if (sbn.postTime > 0L) sbn.postTime else System.currentTimeMillis()
        val app = applicationContext as? HKAutoBookApp ?: return

        serviceScope.launch {
            val isListening = app.userPreferences.isListeningEnabledNow()
            if (!isListening) return@launch

            val allowAll = app.userPreferences.isAllowAllAppsNow()
            if (allowAll) {
                if (pkg in IGNORED_SYSTEM_PACKAGES) return@launch
            } else {
                val isWhitelisted = app.userPreferences.isPackageEnabledNow(pkg)
                if (!isWhitelisted) return@launch
            }

            val resolvedAppName = resolveAppLabel(pkg)
            val treatTopUpAsTransfer = app.userPreferences.isTreatTopUpAsTransferNow()
            processNotification(
                repository = app.repository,
                parser = parser,
                packageName = pkg,
                appName = resolvedAppName,
                title = title,
                text = text,
                timestamp = timestamp,
                treatTopUpAsTransfer = treatTopUpAsTransfer
            )
            maybePruneOldRawLogs(app.repository, timestamp)
        }
    }

    private suspend fun maybePruneOldRawLogs(repository: TransactionRepository, nowMs: Long) {
        if (nowMs - lastPruneTimestampMs >= PRUNE_INTERVAL_MS) {
            lastPruneTimestampMs = nowMs
            runCatching { repository.pruneOldRawNotifications(nowMs) }
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        val mapped = DefaultWhitelistApps.displayNameFor(pkg)
        if (mapped != pkg) return mapped
        return runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "HKAutoBookNLS"
        private const val PRUNE_INTERVAL_MS = 24L * 60L * 60L * 1000L

        @Volatile
        private var lastPruneTimestampMs: Long = 0L

        private val IGNORED_SYSTEM_PACKAGES = setOf(
            "android",
            "com.android.systemui"
        )

        fun requestServiceRebind(context: Context) {
            runCatching {
                requestRebind(ComponentName(context, BookkeepingNotificationService::class.java))
            }
        }

        /**
         * 共用處理管道（供真實通知監聽及「模擬測試通知」共用，確保測試結果完全真實一致）。
         */
        suspend fun processNotification(
            repository: TransactionRepository,
            parser: TransactionParser = DefaultTransactionParser(),
            packageName: String,
            appName: String = DefaultWhitelistApps.displayNameFor(packageName),
            title: String,
            text: String,
            timestamp: Long = System.currentTimeMillis(),
            treatTopUpAsTransfer: Boolean = true
        ): NotificationProcessResult {
            // 1. 紀錄白名單原始通知至除錯日誌
            val rawLogId = repository.insertRawNotification(
                RawNotificationEntity(
                    packageName = packageName,
                    appName = appName,
                    title = title,
                    text = text,
                    timestamp = timestamp,
                    isParsed = false
                )
            )

            // 2. 執行解析引擎
            val parsed = parser.parse(
                packageName = packageName,
                title = title,
                text = text,
                appName = appName,
                treatTopUpAsTransfer = treatTopUpAsTransfer
            ) ?: return NotificationProcessResult.NotParsed(rawLogId)

            // 3. 跨 App 去重與防誤殺檢查
            val rawHash = DeduplicationHelper.computeRawHash(title, text)
            val recentAuto = repository.getRecentAutoTransactionsSince(
                sinceMs = timestamp - DeduplicationHelper.WINDOW_MS
            )
            val duplicateReason = DeduplicationHelper.checkDuplicate(
                candidatePackageName = packageName,
                candidateAmount = parsed.amount,
                candidateCurrency = parsed.currency,
                candidateType = parsed.type,
                candidateRawHash = rawHash,
                candidateTimestamp = timestamp,
                recentTransactions = recentAuto
            )

            if (duplicateReason != DuplicateReason.NONE) {
                repository.updateRawNotificationParsedStatus(rawLogId, isParsed = true)
                Log.i(TAG, "Skipped duplicate ($duplicateReason) for $packageName ${parsed.currency} ${parsed.amount}")
                return NotificationProcessResult.SkippedDuplicate(rawLogId, duplicateReason)
            }

            // 4. 寫入正式記帳資料表
            val txId = repository.insertTransaction(
                TransactionEntity(
                    amount = parsed.amount,
                    currency = parsed.currency,
                    type = parsed.type,
                    merchant = parsed.merchant,
                    category = parsed.category,
                    sourceApp = appName,
                    packageName = packageName,
                    timestamp = timestamp,
                    note = parsed.note,
                    rawHash = rawHash,
                    isAutoCaptured = true
                )
            )
            repository.updateRawNotificationParsedStatus(rawLogId, isParsed = true)
            return NotificationProcessResult.Saved(
                rawLogId = rawLogId,
                transactionId = txId,
                merchant = parsed.merchant,
                amount = parsed.amount,
                currency = parsed.currency
            )
        }
    }
}
