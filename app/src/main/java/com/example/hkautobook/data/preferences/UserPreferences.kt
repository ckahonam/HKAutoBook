package com.example.hkautobook.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.hkautobook.util.ExchangeRateManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hk_autobook_prefs"
)

enum class WhitelistGroup(val title: String) {
    PAYMENT("感應與掃碼支付"),
    WALLET("電子錢包 / 轉帳"),
    BANK("銀行 / 信用卡"),
    MESSAGE("Email / SMS 通知（捕捉銀行電郵與短訊）")
}

data class WhitelistApp(
    val packageName: String,
    val displayName: String,
    val group: WhitelistGroup
)

/**
 * 預設香港銀行、電子錢包、感應與掃碼支付、Email/SMS 白名單（均已核對 Google Play 套件名稱）。
 */
object DefaultWhitelistApps {
    val EMAIL_SMS_APPS: List<WhitelistApp> = listOf(
        WhitelistApp("com.google.android.gm", "Gmail", WhitelistGroup.MESSAGE),
        WhitelistApp("com.microsoft.office.outlook", "Outlook", WhitelistGroup.MESSAGE),
        WhitelistApp("com.google.android.apps.messaging", "Google Messages (SMS)", WhitelistGroup.MESSAGE),
        WhitelistApp("com.samsung.android.messaging", "Samsung Messages (SMS)", WhitelistGroup.MESSAGE)
    )

    val DEFAULT_EMAIL_SMS_PACKAGES: Set<String> = EMAIL_SMS_APPS.map { it.packageName }.toSet()

    val ALL: List<WhitelistApp> = listOf(
        // 感應與掃碼支付（優先顯示）
        WhitelistApp("com.samsung.android.spay", "Samsung Wallet", WhitelistGroup.PAYMENT),
        WhitelistApp("com.google.android.apps.walletnfcrel", "Google Wallet", WhitelistGroup.PAYMENT),
        WhitelistApp("com.unionpay", "雲閃付 UnionPay", WhitelistGroup.PAYMENT),

        // 電子錢包 / 轉帳
        WhitelistApp("hk.com.hsbc.paymefromhsbc", "PayMe", WhitelistGroup.WALLET),
        WhitelistApp("hk.alipay.wallet", "AlipayHK", WhitelistGroup.WALLET),
        WhitelistApp("com.tencent.mm", "WeChat Pay HK", WhitelistGroup.WALLET),
        WhitelistApp("com.octopuscards.nfc_reader", "Octopus 八達通", WhitelistGroup.WALLET),
        WhitelistApp("com.bochk.bocpay", "BoC Pay+", WhitelistGroup.WALLET),

        // 銀行 / 信用卡
        WhitelistApp("hk.com.hsbc.hsbchkmobilebanking", "HSBC HK", WhitelistGroup.BANK),
        WhitelistApp("hk.com.hsbc.hsbchkrewards", "HSBC Reward+", WhitelistGroup.BANK),
        WhitelistApp("com.bochk.app.aos", "BOCHK 中銀香港", WhitelistGroup.BANK),
        WhitelistApp("com.hangseng.rbmobile", "Hang Seng 恒生", WhitelistGroup.BANK),
        WhitelistApp("com.scb.breezebanking.hk", "SC Mobile 渣打", WhitelistGroup.BANK),
        WhitelistApp("hk.com.aeoncredit.mobile", "AEON HK", WhitelistGroup.BANK),
        WhitelistApp("com.citibank.mobile.hk", "Citi HK", WhitelistGroup.BANK),
        WhitelistApp("com.citic.inmotion", "信銀國際 inMotion", WhitelistGroup.BANK),
        WhitelistApp("com.zhongan.ibank", "ZA Bank", WhitelistGroup.BANK),
        WhitelistApp("com.mox.app", "Mox Bank", WhitelistGroup.BANK),
        WhitelistApp("com.primecredit.projectPCL", "安信 OmyCard", WhitelistGroup.BANK),
        WhitelistApp("com.compass.rewards", "DBS Card+ HK", WhitelistGroup.BANK)
    ) + EMAIL_SMS_APPS

    /**
     * 預設屏蔽的常見通訊／社交 App（避免朋友聊天、預約／夾錢訊息誤判為消費）。
     * 用戶仍可隨時喺「設定 → App 黑名單」移出。
     */
    val DEFAULT_CHAT_BLACKLIST_LABELS: Map<String, String> = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Business",
        "org.thoughtcrime.securesms" to "Signal",
        "org.telegram.messenger" to "Telegram",
        "com.instagram.android" to "Instagram",
        "com.facebook.orca" to "Messenger",
        "jp.naver.line.android" to "LINE"
    )

    val DEFAULT_BLACKLISTED_PACKAGES: Set<String> = DEFAULT_CHAT_BLACKLIST_LABELS.keys

    /**
     * 舊版錯誤套件名自動遷移對應表，確保升級後舊用戶無需手動「重設預設」。
     */
    val LEGACY_PACKAGE_MIGRATIONS: Map<String, String> = mapOf(
        "hk.com.hsbc.hsbchk" to "hk.com.hsbc.hsbchkmobilebanking",
        "hk.com.hsbc.hsbchkrewardplus" to "hk.com.hsbc.hsbchkrewards",
        "com.bochk.com" to "com.bochk.app.aos",
        "com.bochk.app.bocpay" to "com.bochk.bocpay",
        "com.sc.mobile.hk" to "com.scb.breezebanking.hk",
        "hk.com.aeon.app" to "hk.com.aeoncredit.mobile",
        "com.citi.citimobile" to "com.citibank.mobile.hk",
        "com.cncbinternational.inmotion" to "com.citic.inmotion",
        "com.zhongan.bank" to "com.zhongan.ibank",
        "com.primecredit.wewa" to "com.primecredit.projectPCL",
        "com.dbs.hk.dbsdigibank" to "com.compass.rewards"
    )

    val DEFAULT_ENABLED_PACKAGES: Set<String> = ALL.map { it.packageName }.toSet()

    private val PACKAGE_NAME_MAP: Map<String, String> =
        DEFAULT_CHAT_BLACKLIST_LABELS + ALL.associate { it.packageName to it.displayName }

    fun migratePackages(saved: Set<String>): Set<String> {
        return saved.map { pkg -> LEGACY_PACKAGE_MIGRATIONS[pkg] ?: pkg }.toSet()
    }

    fun displayNameFor(packageName: String): String {
        val migrated = LEGACY_PACKAGE_MIGRATIONS[packageName] ?: packageName
        return PACKAGE_NAME_MAP[migrated] ?: packageName
    }
}

class UserPreferences(private val context: Context) {

    private object Keys {
        val LISTENING_ENABLED = booleanPreferencesKey("listening_enabled")
        val KEEP_ALIVE_ENABLED = booleanPreferencesKey("keep_alive_enabled")
        val ALLOW_ALL_APPS = booleanPreferencesKey("allow_all_apps")
        val ENABLED_PACKAGES = stringSetPreferencesKey("enabled_whitelist_packages")
        val AUTO_UPDATE_FX_RATES = booleanPreferencesKey("auto_update_fx_rates")
        val CACHED_FX_RATES = stringPreferencesKey("cached_fx_rates")
        val LAST_FX_UPDATE_MS = longPreferencesKey("last_fx_update_ms")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val AVAILABLE_UPDATE_TAG = stringPreferencesKey("available_update_tag")
        val AVAILABLE_UPDATE_URL = stringPreferencesKey("available_update_url")
        val AVAILABLE_UPDATE_APK_URL = stringPreferencesKey("available_update_apk_url")
        val NOTIFY_APP_UPDATES = booleanPreferencesKey("notify_app_updates")
        val LAST_NOTIFIED_UPDATE_TAG = stringPreferencesKey("last_notified_update_tag")
        val KEEP_ALIVE_RESTORE_HOURS = intPreferencesKey("keep_alive_restore_hours")
        val TREAT_TOPUP_AS_TRANSFER = booleanPreferencesKey("treat_topup_as_transfer")
        val BLACKLISTED_PACKAGES = stringSetPreferencesKey("blacklisted_packages")
        val CUSTOM_EXCLUSION_KEYWORDS = stringSetPreferencesKey("custom_exclusion_keywords")
        val TRANSACTION_RETENTION_YEARS = intPreferencesKey("transaction_retention_years")
        val LOG_ONLY_TRANSACTION_LIKE = booleanPreferencesKey("log_only_transaction_like")
        val APPLIED_V114_DEFAULTS = booleanPreferencesKey("applied_v114_defaults")
    }

    val isListeningEnabled: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.LISTENING_ENABLED] ?: true }

    val isKeepAliveEnabled: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.KEEP_ALIVE_ENABLED] ?: false }

    val isAllowAllApps: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.ALLOW_ALL_APPS] ?: false }

    val keepAliveRestoreHours: Flow<Int> = context.dataStore.data
        .map { prefs -> prefs[Keys.KEEP_ALIVE_RESTORE_HOURS] ?: 12 }

    val treatTopUpAsTransfer: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.TREAT_TOPUP_AS_TRANSFER] ?: true }

    val blacklistedPackages: Flow<Set<String>> = context.dataStore.data
        .map { prefs -> prefs[Keys.BLACKLISTED_PACKAGES] ?: DefaultWhitelistApps.DEFAULT_BLACKLISTED_PACKAGES }

    val customExclusionKeywords: Flow<List<String>> = context.dataStore.data
        .map { prefs ->
            (prefs[Keys.CUSTOM_EXCLUSION_KEYWORDS] ?: emptySet())
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .sorted()
        }

    val transactionRetentionYears: Flow<Int> = context.dataStore.data
        .map { prefs -> prefs[Keys.TRANSACTION_RETENTION_YEARS] ?: 3 }

    val isLogOnlyTransactionLike: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.LOG_ONLY_TRANSACTION_LIKE] ?: true }

    val isNotifyAppUpdates: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.NOTIFY_APP_UPDATES] ?: true }

    val isAutoUpdateFxRates: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.AUTO_UPDATE_FX_RATES] ?: true }

    val cachedFxRates: Flow<Map<String, Double>> = context.dataStore.data
        .map { prefs ->
            ExchangeRateManager.deserializeRates(prefs[Keys.CACHED_FX_RATES].orEmpty())
        }

    val lastFxUpdateMs: Flow<Long> = context.dataStore.data
        .map { prefs -> prefs[Keys.LAST_FX_UPDATE_MS] ?: 0L }

    val lastUpdateCheckMs: Flow<Long> = context.dataStore.data
        .map { prefs -> prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L }

    val availableUpdateTag: Flow<String?> = context.dataStore.data
        .map { prefs -> prefs[Keys.AVAILABLE_UPDATE_TAG]?.takeIf { it.isNotBlank() } }

    val availableUpdateUrl: Flow<String?> = context.dataStore.data
        .map { prefs -> prefs[Keys.AVAILABLE_UPDATE_URL]?.takeIf { it.isNotBlank() } }

    val availableUpdateApkUrl: Flow<String?> = context.dataStore.data
        .map { prefs -> prefs[Keys.AVAILABLE_UPDATE_APK_URL]?.takeIf { it.isNotBlank() } }

    val lastNotifiedUpdateTag: Flow<String?> = context.dataStore.data
        .map { prefs -> prefs[Keys.LAST_NOTIFIED_UPDATE_TAG]?.takeIf { it.isNotBlank() } }

    val enabledPackages: Flow<Set<String>> = context.dataStore.data
        .map { prefs ->
            val saved = prefs[Keys.ENABLED_PACKAGES] ?: return@map DefaultWhitelistApps.DEFAULT_ENABLED_PACKAGES
            DefaultWhitelistApps.migratePackages(saved)
        }

    suspend fun setListeningEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LISTENING_ENABLED] = enabled
        }
    }

    suspend fun setKeepAliveEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.KEEP_ALIVE_ENABLED] = enabled
        }
    }

    suspend fun setAllowAllApps(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ALLOW_ALL_APPS] = enabled
        }
    }

    suspend fun setKeepAliveRestoreHours(hours: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.KEEP_ALIVE_RESTORE_HOURS] = hours
        }
    }

    suspend fun setTreatTopUpAsTransfer(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TREAT_TOPUP_AS_TRANSFER] = enabled
        }
    }

    suspend fun setAutoUpdateFxRates(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_UPDATE_FX_RATES] = enabled
        }
    }

    suspend fun saveCachedFxRates(rates: Map<String, Double>, updatedAtMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CACHED_FX_RATES] = ExchangeRateManager.serializeRates(rates)
            prefs[Keys.LAST_FX_UPDATE_MS] = updatedAtMs
        }
    }

    suspend fun saveUpdateCheckResult(
        checkedAtMs: Long,
        tagName: String?,
        releaseUrl: String?,
        apkDownloadUrl: String?
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_MS] = checkedAtMs
            if (!tagName.isNullOrBlank() && !releaseUrl.isNullOrBlank()) {
                prefs[Keys.AVAILABLE_UPDATE_TAG] = tagName
                prefs[Keys.AVAILABLE_UPDATE_URL] = releaseUrl
                if (!apkDownloadUrl.isNullOrBlank()) {
                    prefs[Keys.AVAILABLE_UPDATE_APK_URL] = apkDownloadUrl
                } else {
                    prefs.remove(Keys.AVAILABLE_UPDATE_APK_URL)
                }
            } else {
                prefs.remove(Keys.AVAILABLE_UPDATE_TAG)
                prefs.remove(Keys.AVAILABLE_UPDATE_URL)
                prefs.remove(Keys.AVAILABLE_UPDATE_APK_URL)
            }
        }
    }

    suspend fun clearAvailableUpdate() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.AVAILABLE_UPDATE_TAG)
            prefs.remove(Keys.AVAILABLE_UPDATE_URL)
            prefs.remove(Keys.AVAILABLE_UPDATE_APK_URL)
        }
    }

    suspend fun setNotifyAppUpdates(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFY_APP_UPDATES] = enabled
        }
    }

    suspend fun setLastNotifiedUpdateTag(tagName: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_NOTIFIED_UPDATE_TAG] = tagName
        }
    }

    suspend fun setPackageEnabled(packageName: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val base = prefs[Keys.ENABLED_PACKAGES]?.let { DefaultWhitelistApps.migratePackages(it) }
                ?: DefaultWhitelistApps.DEFAULT_ENABLED_PACKAGES
            val current = base.toMutableSet()
            if (enabled) {
                current.add(packageName)
            } else {
                current.remove(packageName)
            }
            prefs[Keys.ENABLED_PACKAGES] = current
        }
    }

    suspend fun resetWhitelistToDefault() {
        context.dataStore.edit { prefs ->
            prefs[Keys.ENABLED_PACKAGES] = DefaultWhitelistApps.DEFAULT_ENABLED_PACKAGES
        }
    }

    suspend fun setPackageBlacklisted(packageName: String, blacklisted: Boolean) {
        val clean = packageName.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.BLACKLISTED_PACKAGES] ?: DefaultWhitelistApps.DEFAULT_BLACKLISTED_PACKAGES).toMutableSet()
            if (blacklisted) current.add(clean) else current.remove(clean)
            prefs[Keys.BLACKLISTED_PACKAGES] = current
        }
    }

    /**
     * 升級至 v1.1.4 時一次性將「Email / SMS」補入白名單及常見通訊 App 補入黑名單，
     * 保留用戶原有設定；之後若用戶手動移除或關閉，唔會重複覆寫。
     */
    suspend fun applyV114DefaultsIfNeeded() {
        context.dataStore.edit { prefs ->
            if (prefs[Keys.APPLIED_V114_DEFAULTS] == true) return@edit
            val currentWhitelist = (prefs[Keys.ENABLED_PACKAGES]?.let { DefaultWhitelistApps.migratePackages(it) }
                ?: DefaultWhitelistApps.DEFAULT_ENABLED_PACKAGES).toMutableSet()
            currentWhitelist.addAll(DefaultWhitelistApps.DEFAULT_EMAIL_SMS_PACKAGES)
            prefs[Keys.ENABLED_PACKAGES] = currentWhitelist

            val currentBlacklist = (prefs[Keys.BLACKLISTED_PACKAGES] ?: emptySet()).toMutableSet()
            currentBlacklist.addAll(DefaultWhitelistApps.DEFAULT_BLACKLISTED_PACKAGES)
            prefs[Keys.BLACKLISTED_PACKAGES] = currentBlacklist

            prefs[Keys.APPLIED_V114_DEFAULTS] = true
        }
    }

    suspend fun addCustomExclusionKeywords(rawInput: String): Int {
        val additions = rawInput
            .split(',', '，', '\n', '、', ';', '；')
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (additions.isEmpty()) return 0
        var addedCount = 0
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.CUSTOM_EXCLUSION_KEYWORDS] ?: emptySet()).toMutableSet()
            val lowerExisting = current.map { it.lowercase() }.toMutableSet()
            for (kw in additions) {
                if (lowerExisting.add(kw.lowercase())) {
                    current.add(kw)
                    addedCount++
                }
            }
            prefs[Keys.CUSTOM_EXCLUSION_KEYWORDS] = current
        }
        return addedCount
    }

    suspend fun removeCustomExclusionKeyword(keyword: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.CUSTOM_EXCLUSION_KEYWORDS] ?: emptySet()).toMutableSet()
            current.removeAll { it.equals(keyword, ignoreCase = true) }
            prefs[Keys.CUSTOM_EXCLUSION_KEYWORDS] = current
        }
    }

    suspend fun setTransactionRetentionYears(years: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TRANSACTION_RETENTION_YEARS] = years.coerceAtLeast(0)
        }
    }

    suspend fun setLogOnlyTransactionLike(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LOG_ONLY_TRANSACTION_LIKE] = enabled
        }
    }

    suspend fun isPackageEnabledNow(packageName: String): Boolean {
        val enabledSet = enabledPackages.first()
        return packageName in enabledSet
    }

    suspend fun isListeningEnabledNow(): Boolean = isListeningEnabled.first()

    suspend fun isKeepAliveEnabledNow(): Boolean = isKeepAliveEnabled.first()

    suspend fun isAllowAllAppsNow(): Boolean = isAllowAllApps.first()

    suspend fun getKeepAliveRestoreHoursNow(): Int = keepAliveRestoreHours.first()

    suspend fun isTreatTopUpAsTransferNow(): Boolean = treatTopUpAsTransfer.first()

    suspend fun getBlacklistedPackagesNow(): Set<String> = blacklistedPackages.first()

    suspend fun getCustomExclusionKeywordsNow(): List<String> = customExclusionKeywords.first()

    suspend fun getTransactionRetentionYearsNow(): Int = transactionRetentionYears.first()

    suspend fun isLogOnlyTransactionLikeNow(): Boolean = isLogOnlyTransactionLike.first()

    suspend fun isNotifyAppUpdatesNow(): Boolean = isNotifyAppUpdates.first()

    suspend fun isAutoUpdateFxRatesNow(): Boolean = isAutoUpdateFxRates.first()

    suspend fun getLastFxUpdateMsNow(): Long = lastFxUpdateMs.first()

    suspend fun getLastUpdateCheckMsNow(): Long = lastUpdateCheckMs.first()

    suspend fun getLastNotifiedUpdateTagNow(): String? = lastNotifiedUpdateTag.first()
}
