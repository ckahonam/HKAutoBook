package com.example.hkautobook.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hkautobook.ui.PermissionStatus
import com.example.hkautobook.ui.theme.IncomeGreen
import com.example.hkautobook.ui.theme.IncomeGreenDark
import com.example.hkautobook.ui.theme.WarningAmber
import com.example.hkautobook.ui.theme.WarningAmberDark
import com.example.hkautobook.util.PermissionUtils

/**
 * 權限與 Samsung One UI 防殺 4 步引導頁：
 * 每次開 App 如缺少「通知讀取權限」自動顯示，提供「略過這次」供緊急手動記帳或匯出 CSV；
 * 亦可在「設定」頁隨時重開，方便協助家人朋友首次安裝設定。
 */
@Composable
fun OnboardingScreen(
    permissionStatus: PermissionStatus,
    onRefreshPermissions: () -> Unit,
    onSkipThisTime: () -> Unit,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "設定自動記帳",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
                TextButton(onClick = onSkipThisTime) {
                    Text("略過這次")
                }
            }

            Text(
                text = "只需要 4 步就完成設定，之後銀行／八達通／Samsung Wallet 消費通知都會自動喺本機記帳。所有財務資料 100% 留存手機。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OnboardingStepCard(
                stepNumber = "1",
                icon = Icons.Rounded.NotificationsActive,
                title = "通知讀取權限（必要）",
                description = "讓「自動記帳Assistant」讀取已允許嘅銀行／支付通知，否則只能手動記帳。",
                statusReady = permissionStatus.notificationListenerGranted,
                readyLabel = "已開啟",
                pendingLabel = "必須開啟",
                actionLabel = "前往開啟通知讀取",
                onAction = { PermissionUtils.openNotificationListenerSettings(context) }
            )

            OnboardingStepCard(
                stepNumber = "2",
                icon = Icons.Rounded.NotificationsNone,
                title = "顯示通知權限（建議）",
                description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    "用於顯示「自動記帳執行中」低干擾保活通知（含快速手動記帳按鈕）及新版本更新提醒。"
                } else {
                    "此 Android 版本預設已允許顯示通知。"
                },
                statusReady = permissionStatus.postNotificationsGranted,
                readyLabel = "已允許",
                pendingLabel = "尚未允許",
                actionLabel = "立即授權顯示通知",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onRefreshPermissions()
                    }
                }
            )

            OnboardingStepCard(
                stepNumber = "3",
                icon = Icons.Rounded.BatteryChargingFull,
                title = "忽略電池最佳化（強烈建議）",
                description = "將電池用量設為「不受限制 (Unrestricted)」，大幅降低後台監聽被系統休眠或殺掉嘅機會。",
                statusReady = permissionStatus.batteryOptimizationIgnored,
                readyLabel = "不受限制",
                pendingLabel = "未豁免",
                actionLabel = "前往設定電池豁免",
                onAction = { PermissionUtils.requestIgnoreBatteryOptimizations(context) }
            )

            // 第 4 步：Samsung One UI 手動貼士
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "4",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Smartphone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Samsung One UI 防殺貼士",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "• 打開「最近使用程式」→ 長按本 App → 點「保持開啟 (Keep open)」",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• 系統「電池」→「背景使用限制」→ 加入「永不休眠的應用程式」",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• Samsung Wallet →「全部」→「設定」→「通知」→ 確保「一般」及「付款」已開",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { PermissionUtils.openAppDetailsSettings(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("本 App 電池")
                        }
                        OutlinedButton(
                            onClick = { PermissionUtils.openSamsungWalletOrSettings(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Samsung Wallet")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = if (permissionStatus.notificationListenerGranted) onFinish else onSkipThisTime,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (permissionStatus.notificationListenerGranted) {
                        "完成並開始使用"
                    } else {
                        "略過這次，先進入主畫面"
                    }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun OnboardingStepCard(
    stepNumber: String,
    icon: ImageVector,
    title: String,
    description: String,
    statusReady: Boolean,
    readyLabel: String,
    pendingLabel: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val statusColor = if (statusReady) {
        if (isDark) IncomeGreenDark else IncomeGreen
    } else {
        if (isDark) WarningAmberDark else WarningAmber
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = stepNumber,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (statusReady) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = if (statusReady) readyLabel else pendingLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor
                    )
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!statusReady) {
                Button(
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
