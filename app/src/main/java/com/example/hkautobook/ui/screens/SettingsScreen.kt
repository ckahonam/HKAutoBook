package com.example.hkautobook.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hkautobook.data.preferences.DefaultWhitelistApps
import com.example.hkautobook.data.preferences.WhitelistGroup
import com.example.hkautobook.ui.PermissionStatus
import com.example.hkautobook.ui.theme.IncomeGreen
import com.example.hkautobook.ui.theme.IncomeGreenDark
import com.example.hkautobook.ui.theme.WarningAmber
import com.example.hkautobook.ui.theme.WarningAmberDark
import com.example.hkautobook.util.ExchangeRateManager
import com.example.hkautobook.util.PermissionUtils
import com.example.hkautobook.util.UpdateInfo
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val fxDateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")

@Composable
fun SettingsScreen(
    permissionStatus: PermissionStatus,
    isListeningEnabled: Boolean,
    isKeepAliveEnabled: Boolean,
    keepAliveRestoreHours: Int,
    treatTopUpAsTransfer: Boolean,
    isAllowAllApps: Boolean,
    blacklistedPackages: Set<String>,
    recentSeenApps: List<Pair<String, String>>,
    customExclusionKeywords: List<String>,
    transactionRetentionYears: Int,
    isLogOnlyTransactionLike: Boolean,
    isAutoUpdateFxRates: Boolean,
    cachedFxRates: Map<String, Double>,
    lastFxUpdateMs: Long,
    isRefreshingFx: Boolean,
    currentVersionName: String,
    availableUpdate: UpdateInfo?,
    updateDownloadProgress: Int?,
    isCheckingUpdate: Boolean,
    isNotifyAppUpdates: Boolean,
    lastUpdateCheckMs: Long,
    enabledPackages: Set<String>,
    onToggleListening: (Boolean) -> Unit,
    onToggleKeepAlive: (Boolean) -> Unit,
    onSelectKeepAliveRestoreHours: (Int) -> Unit,
    onToggleTreatTopUpAsTransfer: (Boolean) -> Unit,
    onToggleAllowAllApps: (Boolean) -> Unit,
    onTogglePackageBlacklisted: (String, Boolean, String) -> Unit,
    onAddCustomExclusionKeywords: (String) -> Unit,
    onRemoveCustomExclusionKeyword: (String) -> Unit,
    onSelectTransactionRetentionYears: (Int) -> Unit,
    onToggleLogOnlyTransactionLike: (Boolean) -> Unit,
    onToggleAutoUpdateFxRates: (Boolean) -> Unit,
    onRefreshFxRatesNow: () -> Unit,
    onCheckForUpdatesNow: () -> Unit,
    onToggleNotifyAppUpdates: (Boolean) -> Unit,
    onInstallUpdateClick: (UpdateInfo) -> Unit,
    onTogglePackage: (String, Boolean) -> Unit,
    onResetWhitelist: () -> Unit,
    onReopenOnboarding: () -> Unit,
    onExportCsvClick: () -> Unit,
    onClearAllData: () -> Unit,
    onRefreshPermissions: () -> Unit
) {
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }
    var pendingNotificationTarget by remember { mutableStateOf<String?>(null) }
    var manualBlacklistPkg by remember { mutableStateOf("") }
    var manualKeywordInput by remember { mutableStateOf("") }

    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        val target = pendingNotificationTarget
        pendingNotificationTarget = null
        if (granted) {
            when (target) {
                "keep_alive" -> onToggleKeepAlive(true)
                "update_notify" -> onToggleNotifyAppUpdates(true)
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("確定清空所有資料？") },
            text = { Text("此操作會永久刪除手機本地的所有記帳紀錄與原始通知日誌，無法復原。建議先匯出 CSV 備份。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAllData()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("確定清空")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "設定與保活",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        // 私隱承諾卡
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "本地優先 · 記帳資料全留本機",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "所有記帳資料與銀行通知 100% 留存本機，絕不上傳。網絡權限僅用於讀取公開匯率表 (open.er-api.com) 及檢查／下載 GitHub Releases 新版本。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // 權限與 Samsung 防殺檢查狀態
        item {
            SectionCard(title = "權限與保活檢查", icon = Icons.Rounded.Security) {
                PermissionCheckRow(
                    title = "通知讀取權限",
                    subtitle = "攔截已授權的銀行與支付通知",
                    granted = permissionStatus.notificationListenerGranted,
                    actionText = "前往開啟",
                    onAction = { PermissionUtils.openNotificationListenerSettings(context) }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                PermissionCheckRow(
                    title = "忽略電池最佳化",
                    subtitle = "建議設為「不受限制 (Unrestricted)」防殺後台",
                    granted = permissionStatus.batteryOptimizationIgnored,
                    actionText = "前往設定",
                    onAction = { PermissionUtils.requestIgnoreBatteryOptimizations(context) }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    PermissionCheckRow(
                        title = "顯示通知權限",
                        subtitle = "用於顯示低干擾的前台保活常駐通知",
                        granted = permissionStatus.postNotificationsGranted,
                        actionText = "立即授權",
                        onAction = {
                            pendingNotificationTarget = null
                            postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onReopenOnboarding,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("重新開啟設定引導頁（幫屋企人逐步設定）")
                }
            }
        }

        // 核心開關
        item {
            SectionCard(title = "服務開關", icon = Icons.Rounded.NotificationsActive) {
                SwitchRow(
                    title = "自動記帳監聽總開關",
                    subtitle = "關閉後暫停處理新通知（可隨時重新開啟）",
                    checked = isListeningEnabled,
                    onCheckedChange = onToggleListening
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SwitchRow(
                    title = "前景保活通知 (防殺後台)",
                    subtitle = "顯示低干擾「自動記帳執行中」常駐通知（含快速手動記帳按鈕），大幅降低 Samsung 殺後台機率",
                    checked = isKeepAliveEnabled,
                    onCheckedChange = { enable ->
                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionStatus.postNotificationsGranted) {
                            pendingNotificationTarget = "keep_alive"
                            postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onToggleKeepAlive(enable)
                        }
                    }
                )
                if (isKeepAliveEnabled) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "若通知被清除，定期偵測並靜默補回",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "關", 6 to "6 小時", 12 to "12 小時", 24 to "24 小時").forEach { (hours, label) ->
                            FilterChip(
                                selected = keepAliveRestoreHours == hours,
                                onClick = { onSelectKeepAliveRestoreHours(hours) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SwitchRow(
                    title = "增值／還款視為轉帳（不計入支出）",
                    subtitle = "如八達通自動增值、電子錢包增值及信用卡還款，會保留紀錄但唔會 double count 月度支出",
                    checked = treatTopUpAsTransfer,
                    onCheckedChange = onToggleTreatTopUpAsTransfer
                )
            }
        }

        // Samsung 防殺與 Samsung Wallet 指引
        item {
            SectionCard(title = "Samsung One UI 防殺與錢包設定指引", icon = Icons.Rounded.Smartphone) {
                GuideStep(
                    step = "1",
                    title = "鎖定「保持開啟 (Keep open)」",
                    desc = "打開「最近使用程式」→ 長按本 App 圖示 → 點選「保持開啟」。"
                )
                Spacer(modifier = Modifier.height(8.dp))
                GuideStep(
                    step = "2",
                    title = "加入「永不休眠的應用程式」",
                    desc = "系統「設定」→「裝置維護／電池」→「背景使用限制」→「永不休眠的應用程式」→ 加入本 App。"
                )
                Spacer(modifier = Modifier.height(8.dp))
                GuideStep(
                    step = "3",
                    title = "Samsung Wallet 通知檢查",
                    desc = "打開 Samsung Wallet →「全部」→「設定」→「通知」，確保「一般」及「付款」通知已開啟。"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { PermissionUtils.openAppDetailsSettings(context) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("本 App 電池")
                    }
                    OutlinedButton(
                        onClick = { PermissionUtils.openSamsungWalletOrSettings(context) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("開啟 Samsung Wallet")
                    }
                }
            }
        }

        // 白名單管理
        item {
            SectionCard(title = "銀行 / 支付 App 白名單", icon = Icons.Rounded.CheckCircle) {
                SwitchRow(
                    title = "所有 App 列入白名單",
                    subtitle = "開啟後會監聽所有非系統 App 通知，方便搵出未知銀行套件名或覆蓋冷門支付工具",
                    checked = isAllowAllApps,
                    onCheckedChange = onToggleAllowAllApps
                )
                if (isAllowAllApps) {
                    Spacer(modifier = Modifier.height(6.dp))
                    SwitchRow(
                        title = "日誌只記似交易通知（白名單 App 除外）",
                        subtitle = "預設開啟：白名單銀行／錢包 100% 全記；其他 App 只在含金額、幣別或交易字眼時才寫入日誌，並自動略過音樂／導航等常駐通知",
                        checked = isLogOnlyTransactionLike,
                        onCheckedChange = onToggleLogOnlyTransactionLike
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            text = "⚠️ 注意：聊天訊息（如 WhatsApp）或促銷通知如包含金額與交易字眼，仍有機會進入日誌供你檢查或加入黑名單；全部離線只存本機。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAllowAllApps) {
                            "目前已全開監聽所有 App，以下個別開關暫時唔生效。"
                        } else {
                            "只讀取下列已啟用 App 的通知，保障個人訊息私隱。"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onResetWhitelist,
                        enabled = !isAllowAllApps
                    ) {
                        Text("重設預設")
                    }
                }

                WhitelistGroup.entries.forEach { group ->
                    val apps = DefaultWhitelistApps.ALL.filter { it.group == group }
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                    )
                    apps.forEach { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.displayName,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isAllowAllApps || app.packageName in enabledPackages,
                                enabled = !isAllowAllApps,
                                onCheckedChange = { checked -> onTogglePackage(app.packageName, checked) }
                            )
                        }
                    }
                }
            }
        }

        // App 黑名單與自訂過濾關鍵字
        item {
            SectionCard(title = "App 黑名單與自訂過濾", icon = Icons.Rounded.Block) {
                Text(
                    text = "已預設將 WhatsApp、Signal、Telegram、Instagram、Messenger、LINE 加入黑名單（可隨時點按下方標籤移出）。開住「所有 App」時，黑名單仍會記於「日誌」但唔會自動記帳。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualBlacklistPkg,
                        onValueChange = { manualBlacklistPkg = it },
                        placeholder = { Text("輸入套件名，如 com.sankuai.sailor") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val pkg = manualBlacklistPkg.trim()
                            if (pkg.isNotBlank()) {
                                onTogglePackageBlacklisted(pkg, true, DefaultWhitelistApps.displayNameFor(pkg))
                                manualBlacklistPkg = ""
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("加入")
                    }
                }

                if (blacklistedPackages.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "目前黑名單 (${blacklistedPackages.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        blacklistedPackages.sorted().forEach { pkg ->
                            val label = recentSeenApps.firstOrNull { it.first == pkg }?.second
                                ?: DefaultWhitelistApps.displayNameFor(pkg)
                            InputChip(
                                selected = true,
                                onClick = { onTogglePackageBlacklisted(pkg, false, label) },
                                label = { Text(label) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "移除",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }

                val pickableApps = remember(recentSeenApps, blacklistedPackages) {
                    recentSeenApps.filter { (pkg, _) -> pkg !in blacklistedPackages }.take(12)
                }
                if (pickableApps.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "從最近見過嘅 App 快速加入黑名單",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pickableApps.forEach { (pkg, appName) ->
                            FilterChip(
                                selected = false,
                                onClick = { onTogglePackageBlacklisted(pkg, true, appName) },
                                label = { Text("+ $appName") }
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Text(
                    text = "自訂過濾關鍵字（普通字眼，唔分大細楷）",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "標題或內文包含以下字眼即略過記帳（仍會記於日誌並顯示命中字眼）。支援用逗號一次加多個。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualKeywordInput,
                        onValueChange = { manualKeywordInput = it },
                        placeholder = { Text("例：積分, 預約成功, 優惠") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            if (manualKeywordInput.isNotBlank()) {
                                onAddCustomExclusionKeywords(manualKeywordInput)
                                manualKeywordInput = ""
                            }
                        }
                    ) {
                        Text("新增")
                    }
                }
                if (customExclusionKeywords.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        customExclusionKeywords.forEach { kw ->
                            InputChip(
                                selected = true,
                                onClick = { onRemoveCustomExclusionKeyword(kw) },
                                label = { Text(kw) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "移除",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // 外幣匯率折算
        item {
            SectionCard(title = "外幣匯率折算 (HKD)", icon = Icons.Rounded.CurrencyExchange) {
                SwitchRow(
                    title = "每日自動聯網更新匯率",
                    subtitle = "預設開啟；關閉後沿用最後快取或內置參考匯率，零個人資料上傳",
                    checked = isAutoUpdateFxRates,
                    onCheckedChange = onToggleAutoUpdateFxRates
                )
                Spacer(modifier = Modifier.height(8.dp))
                val updatedLabel = if (lastFxUpdateMs > 0L) {
                    "上次更新：" + Instant.ofEpochMilli(lastFxUpdateMs)
                        .atZone(ZoneId.systemDefault())
                        .format(fxDateFormatter)
                } else {
                    "目前使用內置參考匯率"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = updatedLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onRefreshFxRatesNow,
                        enabled = !isRefreshingFx
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isRefreshingFx) "更新中..." else "立即更新")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val displayCodes = listOf("CNY", "JPY", "USD", "THB", "VND", "KRW", "SGD", "TWD", "MOP", "GBP", "EUR")
                        displayCodes.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                pair.forEach { code ->
                                    val rate = cachedFxRates[code] ?: ExchangeRateManager.DEFAULT_RATES_PER_HKD[code] ?: 0.0
                                    Text(
                                        text = ExchangeRateManager.formatRateLabelForDisplay(code, rate),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 資料匯出與清理
        item {
            SectionCard(title = "資料管理與更新", icon = Icons.Rounded.FileDownload) {
                Button(
                    onClick = onExportCsvClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("匯出 CSV 備份（Google Sheets 兼容）")
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                Text(
                    text = "記帳紀錄保留期限",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (transactionRetentionYears <= 0) {
                        "永久保存所有正式記帳紀錄（原始日誌仍自動只留 30 日）"
                    } else {
                        "自動只保留最近 $transactionRetentionYears 年記帳紀錄，過期會靜默清理（3 年紀錄一般 < 1 MB）"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1 to "1 年", 2 to "2 年", 3 to "3 年（預設）", 0 to "永久").forEach { (years, label) ->
                        FilterChip(
                            selected = transactionRetentionYears == years,
                            onClick = { onSelectTransactionRetentionYears(years) },
                            label = { Text(label) }
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                SwitchRow(
                    title = "背景檢查並通知新版本",
                    subtitle = "每 12 小時省電檢查 GitHub Releases；同一版本只發一次提醒通知",
                    checked = isNotifyAppUpdates,
                    onCheckedChange = { enable ->
                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionStatus.postNotificationsGranted) {
                            pendingNotificationTarget = "update_notify"
                            postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onToggleNotifyAppUpdates(enable)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                val checkLabel = if (lastUpdateCheckMs > 0L) {
                    "上次檢查：" + Instant.ofEpochMilli(lastUpdateCheckMs)
                        .atZone(ZoneId.systemDefault())
                        .format(fxDateFormatter)
                } else {
                    "尚未檢查更新（開啟 App 或每 12 小時自動檢查）"
                }
                Text(
                    text = "目前版本：v$currentVersionName",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = checkLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (availableUpdate != null) {
                    val isDownloading = updateDownloadProgress != null
                    Button(
                        onClick = { onInstallUpdateClick(availableUpdate) },
                        enabled = !isDownloading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (isDownloading) {
                                "正在下載更新 ${updateDownloadProgress}%..."
                            } else {
                                "立即下載並更新 ${availableUpdate.tagName}"
                            }
                        )
                    }
                    if (updateDownloadProgress != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (updateDownloadProgress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCheckForUpdatesNow,
                        enabled = !isCheckingUpdate,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isCheckingUpdate) "檢查中..." else "立即檢查更新")
                    }
                    OutlinedButton(
                        onClick = { PermissionUtils.openGitHubReleases(context) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Releases")
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                OutlinedButton(
                    onClick = { showClearDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("清空測試資料與日誌")
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            content()
        }
    }
}

@Composable
private fun PermissionCheckRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionText: String,
    onAction: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val statusColor = if (granted) {
        if (isDark) IncomeGreenDark else IncomeGreen
    } else {
        if (isDark) WarningAmberDark else WarningAmber
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = statusColor
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = if (granted) "已就緒 · $subtitle" else "尚未設定 · $subtitle",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            Text(
                text = "已開啟",
                style = MaterialTheme.typography.labelMedium,
                color = statusColor
            )
        } else {
            TextButton(onClick = onAction) {
                Text(actionText)
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GuideStep(
    step: String,
    title: String,
    desc: String
) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                text = step,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
