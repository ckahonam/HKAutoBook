package com.example.hkautobook.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.hkautobook.HKAutoBookApp
import com.example.hkautobook.data.local.RawNotificationEntity
import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.parser.rules.GenericAmountParser
import com.example.hkautobook.service.BookkeepingNotificationService
import com.example.hkautobook.service.KeepAliveService
import com.example.hkautobook.service.NotificationProcessResult
import com.example.hkautobook.util.AppUpdateChecker
import com.example.hkautobook.util.DuplicateReason
import com.example.hkautobook.util.ExchangeRateManager
import com.example.hkautobook.util.PermissionUtils
import com.example.hkautobook.util.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

data class MonthlySummary(
    val hkdExpense: Double = 0.0,
    val hkdIncome: Double = 0.0,
    val convertedHkdExpense: Double = 0.0,
    val convertedHkdIncome: Double = 0.0,
    val transferHkdTotal: Double = 0.0,
    val foreignExpenseByCurrency: Map<String, Double> = emptyMap(),
    val foreignIncomeByCurrency: Map<String, Double> = emptyMap()
) {
    val hasForeignCurrency: Boolean
        get() = foreignExpenseByCurrency.isNotEmpty() || foreignIncomeByCurrency.isNotEmpty()
    val hkdNet: Double get() = convertedHkdIncome - convertedHkdExpense
}

data class PermissionStatus(
    val notificationListenerGranted: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val postNotificationsGranted: Boolean = false
)

data class SimulatedSample(
    val label: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as HKAutoBookApp
    private val repository = app.repository
    private val userPreferences = app.userPreferences

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    val selectedMonth: StateFlow<YearMonth> = _selectedMonth.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _permissionStatus = MutableStateFlow(PermissionStatus())
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isRefreshingFx = MutableStateFlow(false)
    val isRefreshingFx: StateFlow<Boolean> = _isRefreshingFx.asStateFlow()

    private val _lastDeleted = MutableStateFlow<TransactionEntity?>(null)

    val isAutoUpdateFxRates: StateFlow<Boolean> = userPreferences.isAutoUpdateFxRates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val cachedFxRates: StateFlow<Map<String, Double>> = userPreferences.cachedFxRates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExchangeRateManager.DEFAULT_RATES_PER_HKD)

    val lastFxUpdateMs: StateFlow<Long> = userPreferences.lastFxUpdateMs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val keepAliveRestoreHours: StateFlow<Int> = userPreferences.keepAliveRestoreHours
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 12)

    val treatTopUpAsTransfer: StateFlow<Boolean> = userPreferences.treatTopUpAsTransfer
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val blacklistedPackages: StateFlow<Set<String>> = userPreferences.blacklistedPackages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val customExclusionKeywords: StateFlow<List<String>> = userPreferences.customExclusionKeywords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val transactionRetentionYears: StateFlow<Int> = userPreferences.transactionRetentionYears
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 3)

    val isLogOnlyTransactionLike: StateFlow<Boolean> = userPreferences.isLogOnlyTransactionLike
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private val monthTransactions: StateFlow<List<TransactionEntity>> = _selectedMonth
        .flatMapLatest { month ->
            val zone = ZoneId.systemDefault()
            val startMs = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val endMs = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            repository.observeTransactionsBetween(startMs, endMs)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredTransactions: StateFlow<List<TransactionEntity>> = combine(
        monthTransactions,
        _searchQuery
    ) { list, query ->
        val trimmed = query.trim().lowercase(Locale.ENGLISH)
        if (trimmed.isEmpty()) {
            list
        } else {
            list.filter { tx ->
                tx.merchant.lowercase(Locale.ENGLISH).contains(trimmed) ||
                    tx.category.lowercase(Locale.ENGLISH).contains(trimmed) ||
                    tx.sourceApp.lowercase(Locale.ENGLISH).contains(trimmed) ||
                    tx.note.lowercase(Locale.ENGLISH).contains(trimmed) ||
                    tx.currency.lowercase(Locale.ENGLISH).contains(trimmed)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val monthlySummary: StateFlow<MonthlySummary> = combine(
        monthTransactions,
        cachedFxRates
    ) { list, rates ->
        var hkdExpense = 0.0
        var hkdIncome = 0.0
        var convertedExpense = 0.0
        var convertedIncome = 0.0
        var transferHkdTotal = 0.0
        val foreignExpense = mutableMapOf<String, Double>()
        val foreignIncome = mutableMapOf<String, Double>()

        for (tx in list) {
            if (tx.type == TransactionEntity.TYPE_TRANSFER) {
                val hkdEquiv = ExchangeRateManager.convertToHkd(tx.amount, tx.currency, rates)
                if (hkdEquiv != null) transferHkdTotal += hkdEquiv
                continue
            }
            if (tx.currency.equals("HKD", ignoreCase = true)) {
                if (tx.type == TransactionEntity.TYPE_EXPENSE) {
                    hkdExpense += tx.amount
                    convertedExpense += tx.amount
                } else {
                    hkdIncome += tx.amount
                    convertedIncome += tx.amount
                }
            } else {
                val code = tx.currency.uppercase(Locale.ENGLISH)
                val hkdEquiv = ExchangeRateManager.convertToHkd(tx.amount, code, rates)
                if (tx.type == TransactionEntity.TYPE_EXPENSE) {
                    foreignExpense[code] = (foreignExpense[code] ?: 0.0) + tx.amount
                    if (hkdEquiv != null) convertedExpense += hkdEquiv
                } else {
                    foreignIncome[code] = (foreignIncome[code] ?: 0.0) + tx.amount
                    if (hkdEquiv != null) convertedIncome += hkdEquiv
                }
            }
        }
        MonthlySummary(
            hkdExpense = hkdExpense,
            hkdIncome = hkdIncome,
            convertedHkdExpense = convertedExpense,
            convertedHkdIncome = convertedIncome,
            transferHkdTotal = transferHkdTotal,
            foreignExpenseByCurrency = foreignExpense,
            foreignIncomeByCurrency = foreignIncome
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthlySummary())

    val rawNotifications: StateFlow<List<RawNotificationEntity>> =
        repository.observeRawNotifications(200)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val isListeningEnabled: StateFlow<Boolean> = userPreferences.isListeningEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val isKeepAliveEnabled: StateFlow<Boolean> = userPreferences.isKeepAliveEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val isAllowAllApps: StateFlow<Boolean> = userPreferences.isAllowAllApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val currentVersionName: String = runCatching {
        app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "0.0.0"
    }.getOrDefault("0.0.0")

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateDownloadProgress = MutableStateFlow<Int?>(null)
    val updateDownloadProgress: StateFlow<Int?> = _updateDownloadProgress.asStateFlow()

    val isNotifyAppUpdates: StateFlow<Boolean> = userPreferences.isNotifyAppUpdates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val lastUpdateCheckMs: StateFlow<Long> = userPreferences.lastUpdateCheckMs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val availableUpdate: StateFlow<UpdateInfo?> = combine(
        userPreferences.availableUpdateTag,
        userPreferences.availableUpdateUrl,
        userPreferences.availableUpdateApkUrl
    ) { tag, url, apkUrl ->
        if (tag.isNullOrBlank() || url.isNullOrBlank()) {
            null
        } else if (AppUpdateChecker.compareVersions(tag, currentVersionName) > 0) {
            UpdateInfo(
                tagName = tag,
                versionName = AppUpdateChecker.normalizeVersion(tag),
                releaseUrl = url,
                apkDownloadUrl = apkUrl
            )
        } else {
            null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val enabledPackages: StateFlow<Set<String>> = userPreferences.enabledPackages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    init {
        refreshPermissions()
        viewModelScope.launch(Dispatchers.IO) {
            userPreferences.applyV114DefaultsIfNeeded()
            AppUpdateChecker.cleanupDownloadedApks(app)
            val notifyEnabled = userPreferences.isNotifyAppUpdatesNow()
            AppUpdateChecker.scheduleBackgroundUpdateCheck(app, notifyEnabled)
        }
        viewModelScope.launch {
            repository.pruneOldRawNotifications()
            val retentionYears = userPreferences.getTransactionRetentionYearsNow()
            repository.pruneOldTransactions(retentionYears)
        }
        viewModelScope.launch {
            maybeRefreshFxRatesIfDue()
        }
        viewModelScope.launch {
            maybeCheckForUpdatesIfDue()
        }
    }

    fun refreshPermissions() {
        _permissionStatus.value = PermissionStatus(
            notificationListenerGranted = PermissionUtils.isNotificationListenerEnabled(app),
            batteryOptimizationIgnored = PermissionUtils.isIgnoringBatteryOptimizations(app),
            postNotificationsGranted = PermissionUtils.isPostNotificationsGranted(app)
        )
    }

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(1)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearMessage() {
        _message.value = null
    }

    fun postMessage(msg: String) {
        _message.value = msg
    }

    fun saveTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            if (transaction.id == 0L) {
                repository.insertTransaction(transaction)
                _message.value = "已新增記帳"
            } else {
                repository.updateTransaction(transaction)
                _message.value = "已更新記帳"
            }
        }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            _lastDeleted.value = transaction
            repository.deleteTransaction(transaction)
        }
    }

    fun undoDelete() {
        val deleted = _lastDeleted.value ?: return
        _lastDeleted.value = null
        viewModelScope.launch {
            repository.insertTransaction(deleted.copy(id = 0))
        }
    }

    fun clearLastDeleted() {
        _lastDeleted.value = null
    }

    fun deleteRawLog(id: Long) {
        viewModelScope.launch {
            repository.deleteRawNotificationById(id)
        }
    }

    fun buildPrefillFromRawLog(log: RawNotificationEntity): TransactionEntity {
        val parsed = GenericAmountParser.parse(log.title, log.text, log.appName)
        return TransactionEntity(
            amount = parsed?.amount ?: 0.0,
            currency = parsed?.currency ?: "HKD",
            type = parsed?.type ?: TransactionEntity.TYPE_EXPENSE,
            merchant = parsed?.merchant ?: log.title.ifBlank { log.appName },
            category = parsed?.category ?: TransactionEntity.CATEGORY_OTHER,
            sourceApp = log.appName,
            packageName = log.packageName,
            timestamp = log.timestamp,
            note = parsed?.note ?: "",
            isAutoCaptured = false
        )
    }

    fun simulateNotification(sample: SimulatedSample) {
        viewModelScope.launch {
            val result = BookkeepingNotificationService.processNotification(
                repository = repository,
                packageName = sample.packageName,
                appName = sample.appName,
                title = sample.title,
                text = sample.text,
                timestamp = System.currentTimeMillis(),
                treatTopUpAsTransfer = treatTopUpAsTransfer.value,
                blacklistedPackages = blacklistedPackages.value,
                customExclusionKeywords = customExclusionKeywords.value
            )
            _message.value = when (result) {
                is NotificationProcessResult.Saved ->
                    "✅ 已自動記帳：${result.merchant} ${result.currency} ${String.format(Locale.US, "%.2f", result.amount)}"
                is NotificationProcessResult.SkippedDuplicate -> {
                    val reasonText = when (result.reason) {
                        DuplicateReason.EXACT_HASH -> "10 分鐘內完全重複通知"
                        DuplicateReason.CROSS_APP_MATCH -> "跨 App 同金額重複通知"
                        DuplicateReason.NONE -> ""
                    }
                    "🛡️ 已攔截重複（$reasonText）"
                }
                is NotificationProcessResult.IgnoredBlacklisted ->
                    "🚫 已記錄日誌，並標記「已黑名單忽略」"
                is NotificationProcessResult.NotParsed ->
                    "ℹ️ 已記錄日誌，原因：${result.reason}"
                NotificationProcessResult.IgnoredNotTransactionLike ->
                    "🧹 已略過非交易雜訊（未寫入日誌）"
                NotificationProcessResult.IgnoredDisabled -> "監聽已暫停"
                NotificationProcessResult.IgnoredNotWhitelisted -> "不在白名單內"
            }
        }
    }

    fun toggleListening(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setListeningEnabled(enabled)
            if (!enabled) {
                KeepAliveService.stop(app)
            } else if (isKeepAliveEnabled.value) {
                KeepAliveService.start(app)
                KeepAliveService.scheduleRestoreCheck(app, keepAliveRestoreHours.value)
            }
        }
    }

    fun toggleKeepAlive(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setKeepAliveEnabled(enabled)
            if (enabled) {
                KeepAliveService.start(app)
                KeepAliveService.scheduleRestoreCheck(app, keepAliveRestoreHours.value)
                _message.value = "已開啟前景保活守護通知"
            } else {
                KeepAliveService.stop(app)
                _message.value = "已關閉前景保活服務"
            }
        }
    }

    fun setKeepAliveRestoreHours(hours: Int) {
        viewModelScope.launch {
            userPreferences.setKeepAliveRestoreHours(hours)
            if (isListeningEnabled.value && isKeepAliveEnabled.value) {
                KeepAliveService.scheduleRestoreCheck(app, hours)
            }
            _message.value = if (hours <= 0) {
                "已關閉自動補回通知偵測"
            } else {
                "已設為每 $hours 小時偵測一次並靜默補回通知"
            }
        }
    }

    fun setTreatTopUpAsTransfer(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setTreatTopUpAsTransfer(enabled)
            _message.value = if (enabled) {
                "已開啟：增值／還款視為轉帳（不計入支出）"
            } else {
                "已關閉：增值／還款將直接計入支出"
            }
        }
    }

    fun togglePackageBlacklisted(packageName: String, blacklisted: Boolean, displayName: String = packageName) {
        val clean = packageName.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            userPreferences.setPackageBlacklisted(clean, blacklisted)
            _message.value = if (blacklisted) {
                "已將「$displayName」加入黑名單（仍保留於日誌供檢查）"
            } else {
                "已將「$displayName」移出黑名單"
            }
        }
    }

    fun addCustomExclusionKeywords(rawInput: String) {
        viewModelScope.launch {
            val count = userPreferences.addCustomExclusionKeywords(rawInput)
            _message.value = if (count > 0) {
                "已新增 $count 個自訂過濾關鍵字"
            } else {
                "未新增新關鍵字（請檢查是否空白或重複）"
            }
        }
    }

    fun removeCustomExclusionKeyword(keyword: String) {
        viewModelScope.launch {
            userPreferences.removeCustomExclusionKeyword(keyword)
            _message.value = "已移除過濾關鍵字「$keyword」"
        }
    }

    fun setTransactionRetentionYears(years: Int) {
        viewModelScope.launch {
            userPreferences.setTransactionRetentionYears(years)
            val deleted = repository.pruneOldTransactions(years)
            _message.value = when {
                years <= 0 -> "已設為永久保留所有記帳紀錄"
                deleted > 0 -> "已設為保留 $years 年（已自動清理 $deleted 筆過期紀錄）"
                else -> "已設為自動保留最近 $years 年記帳紀錄"
            }
        }
    }

    fun toggleLogOnlyTransactionLike(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setLogOnlyTransactionLike(enabled)
            _message.value = if (enabled) {
                "已開啟：非白名單 App 只記錄似交易通知"
            } else {
                "已關閉：記錄所有 App 的全部通知（除錯模式）"
            }
        }
    }

    fun toggleAllowAllApps(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setAllowAllApps(enabled)
            _message.value = if (enabled) {
                "已開啟「監聽所有 App」（略過系統通知）"
            } else {
                "已恢復只監聽白名單 App"
            }
        }
    }

    fun toggleAutoUpdateFxRates(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setAutoUpdateFxRates(enabled)
            if (enabled) {
                maybeRefreshFxRatesIfDue()
                _message.value = "已開啟每日自動更新匯率"
            } else {
                _message.value = "已改為離線模式，沿用最後快取匯率"
            }
        }
    }

    fun refreshFxRatesNow() {
        if (_isRefreshingFx.value) return
        viewModelScope.launch {
            _isRefreshingFx.value = true
            val result = withContext(Dispatchers.IO) {
                ExchangeRateManager.fetchLatestRatesPerHkd()
            }
            result.onSuccess { rates ->
                userPreferences.saveCachedFxRates(rates, System.currentTimeMillis())
                _message.value = "✅ 已更新最新匯率（${rates.size - 1} 種外幣）"
            }.onFailure { err ->
                _message.value = "更新匯率失敗（已保留最後快取）：${err.localizedMessage ?: "無網絡"}"
            }
            _isRefreshingFx.value = false
        }
    }

    private suspend fun maybeRefreshFxRatesIfDue() {
        if (!userPreferences.isAutoUpdateFxRatesNow()) return
        val lastUpdate = userPreferences.getLastFxUpdateMsNow()
        val now = System.currentTimeMillis()
        if (now - lastUpdate < ExchangeRateManager.REFRESH_INTERVAL_MS) return

        val result = withContext(Dispatchers.IO) {
            ExchangeRateManager.fetchLatestRatesPerHkd()
        }
        result.onSuccess { rates ->
            userPreferences.saveCachedFxRates(rates, now)
        }
    }

    fun toggleNotifyAppUpdates(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setNotifyAppUpdates(enabled)
            AppUpdateChecker.scheduleBackgroundUpdateCheck(app, enabled)
            _message.value = if (enabled) {
                "已開啟：每 12 小時背景檢查新版本並發送通知"
            } else {
                "已關閉背景更新通知（仍會於開啟 App 時每日檢查）"
            }
        }
    }

    fun checkForUpdatesNow() {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            val now = System.currentTimeMillis()
            val result = withContext(Dispatchers.IO) {
                AppUpdateChecker.checkForUpdate(currentVersionName)
            }
            result.onSuccess { update ->
                userPreferences.saveUpdateCheckResult(
                    checkedAtMs = now,
                    tagName = update?.tagName,
                    releaseUrl = update?.releaseUrl,
                    apkDownloadUrl = update?.apkDownloadUrl
                )
                _message.value = if (update != null) {
                    "🎉 發現新版本 ${update.tagName}！可直接喺 App 內下載更新"
                } else {
                    "✅ 已是最新版本 (v$currentVersionName)"
                }
            }.onFailure { err ->
                _message.value = "檢查更新失敗：${err.localizedMessage ?: "無網絡"}"
            }
            _isCheckingUpdate.value = false
        }
    }

    fun downloadAndInstallUpdate(update: UpdateInfo) {
        if (_updateDownloadProgress.value != null) return

        if (!AppUpdateChecker.canInstallPackages(app)) {
            AppUpdateChecker.openUnknownSourcesSettings(app)
            _message.value = "請先開啟「允許來自此來源」，再返嚟撳一次更新"
            return
        }

        viewModelScope.launch {
            _updateDownloadProgress.value = 0
            try {
                val apkUrl = if (!update.apkDownloadUrl.isNullOrBlank()) {
                    update.apkDownloadUrl
                } else {
                    val refreshed = withContext(Dispatchers.IO) {
                        AppUpdateChecker.checkForUpdate(currentVersionName).getOrNull()
                    }
                    refreshed?.apkDownloadUrl
                }

                if (apkUrl.isNullOrBlank()) {
                    PermissionUtils.openGitHubReleases(app, update.releaseUrl)
                    _message.value = "搵唔到 APK 直接下載連結，已為你開啟 GitHub Releases 頁面"
                    return@launch
                }

                val downloadResult = withContext(Dispatchers.IO) {
                    AppUpdateChecker.downloadApk(app, apkUrl) { percent ->
                        _updateDownloadProgress.value = percent
                    }
                }

                downloadResult.onSuccess { apkFile ->
                    val launchResult = AppUpdateChecker.launchApkInstaller(app, apkFile)
                    launchResult.onFailure { err ->
                        _message.value = "未能開啟系統安裝器：${err.localizedMessage ?: "請手動從 Releases 安裝"}"
                    }
                }.onFailure { err ->
                    _message.value = "下載更新失敗：${err.localizedMessage ?: "網絡錯誤"}"
                }
            } finally {
                _updateDownloadProgress.value = null
            }
        }
    }

    private suspend fun maybeCheckForUpdatesIfDue() {
        val lastCheck = userPreferences.getLastUpdateCheckMsNow()
        val now = System.currentTimeMillis()
        if (now - lastCheck < AppUpdateChecker.CHECK_INTERVAL_MS) return

        val result = withContext(Dispatchers.IO) {
            AppUpdateChecker.checkForUpdate(currentVersionName)
        }
        result.onSuccess { update ->
            userPreferences.saveUpdateCheckResult(
                checkedAtMs = now,
                tagName = update?.tagName,
                releaseUrl = update?.releaseUrl,
                apkDownloadUrl = update?.apkDownloadUrl
            )
        }
    }

    fun togglePackage(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setPackageEnabled(packageName, enabled)
        }
    }

    fun resetWhitelist() {
        viewModelScope.launch {
            userPreferences.resetWhitelistToDefault()
            _message.value = "已重設預設白名單"
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            _message.value = "已清空所有交易及通知日誌"
        }
    }

    suspend fun getAllTransactionsForExport(): List<TransactionEntity> {
        return repository.getAllTransactionsOnce()
    }

    companion object {
        val SIMULATED_SAMPLES: List<SimulatedSample> = listOf(
            SimulatedSample(
                label = "Samsung Wallet 消費",
                packageName = "com.samsung.android.spay",
                appName = "Samsung Wallet",
                title = "付款通知",
                text = "HK$45.00 - 麥當勞 交易成功 (Visa ••1234)"
            ),
            SimulatedSample(
                label = "八達通自動增值 (轉帳)",
                packageName = "com.samsung.android.spay",
                appName = "Samsung Wallet",
                title = "付款通知",
                text = "HK$500.00 - 八達通自動增值 交易成功"
            ),
            SimulatedSample(
                label = "HSBC 重複通知測試",
                packageName = "hk.com.hsbc.hsbchkmobilebanking",
                appName = "HSBC HK",
                title = "HSBC 信用卡簽賬",
                text = "您已於 麥當勞 消費 HK$45.00。"
            ),
            SimulatedSample(
                label = "HSBC 出糧/收款 (收入)",
                packageName = "hk.com.hsbc.hsbchkmobilebanking",
                appName = "HSBC HK",
                title = "存款通知",
                text = "您的戶口已收到薪金 HKD 25,000.00"
            ),
            SimulatedSample(
                label = "雲閃付雙幣 (CNY→HKD)",
                packageName = "com.unionpay",
                appName = "雲閃付 UnionPay",
                title = "交易成功提醒",
                text = "商戶：喜茶（深圳灣）消費人民幣 100.00 元（折合港幣 HK$108.50）"
            ),
            SimulatedSample(
                label = "雲閃付純外幣 (CNY)",
                packageName = "com.unionpay",
                appName = "雲閃付 UnionPay",
                title = "掃碼付款成功",
                text = "商戶：美團外賣，已支付 RMB 68.50"
            ),
            SimulatedSample(
                label = "同 App 連買 #1",
                packageName = "com.samsung.android.spay",
                appName = "Samsung Wallet",
                title = "付款通知",
                text = "HK$15.00 - 7-Eleven 交易成功 (單號 A01)"
            ),
            SimulatedSample(
                label = "同 App 連買 #2",
                packageName = "com.samsung.android.spay",
                appName = "Samsung Wallet",
                title = "付款通知",
                text = "HK$15.00 - 7-Eleven 交易成功 (單號 A02)"
            ),
            SimulatedSample(
                label = "PayMe 收款 (收入)",
                packageName = "hk.com.hsbc.paymefromhsbc",
                appName = "PayMe",
                title = "PayMe",
                text = "陳大文 已支付給你 HK$120.00"
            ),
            SimulatedSample(
                label = "OTP 驗證碼 (應過濾)",
                packageName = "hk.com.hsbc.hsbchkmobilebanking",
                appName = "HSBC HK",
                title = "一次性密碼",
                text = "您的 OTP 驗證碼為 482910，用於 HK$500.00 網上交易，請勿告知他人。"
            )
        )
    }
}
