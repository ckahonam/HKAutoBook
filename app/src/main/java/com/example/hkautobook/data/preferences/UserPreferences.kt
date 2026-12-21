package com.example.hkautobook.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hk_autobook_prefs"
)

enum class WhitelistGroup(val title: String) {
    PAYMENT("感應與掃碼支付"),
    WALLET("電子錢包 / 轉帳"),
    BANK("銀行 / 信用卡")
}

data class WhitelistApp(
    val packageName: String,
    val displayName: String,
    val group: WhitelistGroup
)

/**
 * 預設香港銀行、電子錢包、感應與掃碼支付白名單。
 * 注意：不同地區或版本之 App packageName 可能略有差異，故支援統一在設定頁開關管理。
 */
object DefaultWhitelistApps {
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
        WhitelistApp("com.bochk.app.bocpay", "BoC Pay", WhitelistGroup.WALLET),

        // 銀行 / 信用卡
        WhitelistApp("hk.com.hsbc.hsbchk", "HSBC HK", WhitelistGroup.BANK),
        WhitelistApp("hk.com.hsbc.hsbchkrewardplus", "HSBC Reward+", WhitelistGroup.BANK),
        WhitelistApp("com.bochk.com", "BOCHK 中銀香港", WhitelistGroup.BANK),
        WhitelistApp("com.hangseng.rbmobile", "Hang Seng 恒生", WhitelistGroup.BANK),
        WhitelistApp("com.sc.mobile.hk", "SC Mobile 渣打", WhitelistGroup.BANK),
        WhitelistApp("hk.com.aeon.app", "AEON HK", WhitelistGroup.BANK),
        WhitelistApp("com.citi.citimobile", "Citi HK", WhitelistGroup.BANK),
        WhitelistApp("com.cncbinternational.inmotion", "信銀國際 inMotion", WhitelistGroup.BANK),
        WhitelistApp("com.zhongan.bank", "ZA Bank", WhitelistGroup.BANK),
        WhitelistApp("com.mox.app", "Mox Bank", WhitelistGroup.BANK),
        WhitelistApp("com.primecredit.wewa", "安信 WeWa / EarnMORE", WhitelistGroup.BANK),
        WhitelistApp("com.dbs.hk.dbsdigibank", "DBS digibank HK", WhitelistGroup.BANK)
    )

    val DEFAULT_ENABLED_PACKAGES: Set<String> = ALL.map { it.packageName }.toSet()

    private val PACKAGE_NAME_MAP: Map<String, String> = ALL.associate {
        it.packageName to it.displayName
    }

    fun displayNameFor(packageName: String): String {
        return PACKAGE_NAME_MAP[packageName] ?: packageName
    }
}

class UserPreferences(private val context: Context) {

    private object Keys {
        val LISTENING_ENABLED = booleanPreferencesKey("listening_enabled")
        val KEEP_ALIVE_ENABLED = booleanPreferencesKey("keep_alive_enabled")
        val ENABLED_PACKAGES = stringSetPreferencesKey("enabled_whitelist_packages")
    }

    val isListeningEnabled: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.LISTENING_ENABLED] ?: true }

    val isKeepAliveEnabled: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[Keys.KEEP_ALIVE_ENABLED] ?: false }

    val enabledPackages: Flow<Set<String>> = context.dataStore.data
        .map { prefs -> prefs[Keys.ENABLED_PACKAGES] ?: DefaultWhitelistApps.DEFAULT_ENABLED_PACKAGES }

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

    suspend fun setPackageEnabled(packageName: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.ENABLED_PACKAGES] ?: DefaultWhitelistApps.DEFAULT_ENABLED_PACKAGES)
                .toMutableSet()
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

    suspend fun isPackageEnabledNow(packageName: String): Boolean {
        val enabledSet = enabledPackages.first()
        return packageName in enabledSet
    }

    suspend fun isListeningEnabledNow(): Boolean = isListeningEnabled.first()

    suspend fun isKeepAliveEnabledNow(): Boolean = isKeepAliveEnabled.first()
}
