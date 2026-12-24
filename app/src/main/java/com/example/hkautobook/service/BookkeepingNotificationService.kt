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
import com.example.hkautobook.parser.ParseOutcome
import com.example.hkautobook.parser.TransactionParser
import com.example.hkautobook.parser.rules.HongKongBankRules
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
    data object IgnoredNotTransactionLike : NotificationProcessResult()
    data class IgnoredBlacklisted(val rawLogId: Long) : NotificationProcessResult()
    data class NotParsed(val rawLogId: Long, val reason: String) : NotificationProcessResult()
    data class SkippedDuplicate(val rawLogId: Long, val reason: DuplicateReason) : NotificationProcessResult()
    data class Saved(val rawLogId: Long, val transactionId: Long, val merchant: String, val amount: Double, val currency: String) : NotificationProcessResult()
}

/**
 * 核心通知監聽服務：僅讀取用戶白名單內的銀行 / 電子錢包 / 支付 App 通知，
 * 經黑名單、自訂過濾關鍵字、解析引擎與跨 App 防重複機制後寫入本地 Room Database，
 * 並於原始通知日誌記錄詳細狀態原因。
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
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0

        val timestamp = if (sbn.postTime > 0L) sbn.postTime else System.currentTimeMillis()
        val app = applicationContext as? HKAutoBookApp ?: return

        serviceScope.launch {
            val isListening = app.userPreferences.isListeningEnabledNow()
            if (!isListening) return@launch

            val blacklistedPackages = app.userPreferences.getBlacklistedPackagesNow()
            val isWhitelisted = app.userPreferences.isPackageEnabledNow(pkg)
            val allowAll = app.userPreferences.isAllowAllAppsNow()
            if (allowAll) {
                if (pkg in IGNORED_SYSTEM_PACKAGES) return@launch
                // 略過非白名單 App 的常駐通知（如音樂播放、導航、計時器、下載進度）
                if (!isWhitelisted && isOngoing) return@launch
            } else {
                // 黑名單 App 若仍在白名單清單內，一樣寫入日誌並標記已黑名單忽略
                if (!isWhitelisted && pkg !in blacklistedPackages) return@launch
            }

            val resolvedAppName = resolveAppLabel(pkg)
            val treatTopUpAsTransfer = app.userPreferences.isTreatTopUpAsTransferNow()
            val customKeywords = app.userPreferences.getCustomExclusionKeywordsNow()
            val logOnlyTxLike = app.userPreferences.isLogOnlyTransactionLikeNow()
            processNotification(
                repository = app.repository,
                parser = parser,
                packageName = pkg,
                appName = resolvedAppName,
                title = title,
                text = text,
                timestamp = timestamp,
                treatTopUpAsTransfer = treatTopUpAsTransfer,
                blacklistedPackages = blacklistedPackages,
                customExclusionKeywords = customKeywords,
                isWhitelistedBankApp = isWhitelisted,
                logOnlyTransactionLike = logOnlyTxLike
            )
            val retentionYears = app.userPreferences.getTransactionRetentionYearsNow()
            maybePruneOldData(app.repository, timestamp, retentionYears)
        }
    }

    private suspend fun maybePruneOldData(
        repository: TransactionRepository,
        nowMs: Long,
        retentionYears: Int
    ) {
        if (nowMs - lastPruneTimestampMs >= PRUNE_INTERVAL_MS) {
            lastPruneTimestampMs = nowMs
            runCatching {
                repository.pruneOldRawNotifications(nowMs)
                repository.pruneOldTransactions(retentionYears, nowMs)
            }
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
            treatTopUpAsTransfer: Boolean = true,
            blacklistedPackages: Set<String> = emptySet(),
            customExclusionKeywords: List<String> = emptyList(),
            isWhitelistedBankApp: Boolean = true,
            logOnlyTransactionLike: Boolean = true
        ): NotificationProcessResult {
            // 0. 非白名單 App 且開啟「日誌只記似交易通知」時，略過純聊天／新聞等無金額與交易字眼雜訊
            if (!isWhitelistedBankApp && logOnlyTransactionLike &&
                !HongKongBankRules.looksLikeTransactionNotification(title, text)
            ) {
                return NotificationProcessResult.IgnoredNotTransactionLike
            }

            // 1. 紀錄原始通知至除錯日誌
            val rawLogId = repository.insertRawNotification(
                RawNotificationEntity(
                    packageName = packageName,
                    appName = appName,
                    title = title,
                    text = text,
                    timestamp = timestamp,
                    isParsed = false,
                    statusReason = ""
                )
            )

            // 1b. 黑名單 App：仍保留於日誌供檢查與還原，但唔會自動記帳
            if (packageName in blacklistedPackages) {
                repository.updateRawNotificationStatus(
                    rawLogId,
                    isParsed = false,
                    statusReason = RawNotificationEntity.REASON_BLACKLISTED
                )
                return NotificationProcessResult.IgnoredBlacklisted(rawLogId)
            }

            // 2. 執行解析引擎（含自訂過濾關鍵字）
            val outcome = parser.parseWithReason(
                packageName = packageName,
                title = title,
                text = text,
                appName = appName,
                treatTopUpAsTransfer = treatTopUpAsTransfer,
                customExclusionKeywords = customExclusionKeywords
            )
            val parsed = when (outcome) {
                is ParseOutcome.Success -> outcome.transaction
                is ParseOutcome.Ignored -> {
                    repository.updateRawNotificationStatus(
                        rawLogId,
                        isParsed = false,
                        statusReason = outcome.reason
                    )
                    return NotificationProcessResult.NotParsed(rawLogId, outcome.reason)
                }
            }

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
                val reasonLabel = when (duplicateReason) {
                    DuplicateReason.EXACT_HASH -> RawNotificationEntity.REASON_DUPLICATE_EXACT
                    DuplicateReason.CROSS_APP_MATCH -> RawNotificationEntity.REASON_DUPLICATE_CROSS
                    DuplicateReason.NONE -> ""
                }
                repository.updateRawNotificationStatus(
                    rawLogId,
                    isParsed = true,
                    statusReason = reasonLabel
                )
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
            repository.updateRawNotificationStatus(
                rawLogId,
                isParsed = true,
                statusReason = RawNotificationEntity.REASON_SAVED
            )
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
