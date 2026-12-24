package com.example.hkautobook.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hkautobook.data.local.RawNotificationEntity
import com.example.hkautobook.ui.MainViewModel
import com.example.hkautobook.ui.SimulatedSample
import com.example.hkautobook.ui.theme.ExpenseContainerDark
import com.example.hkautobook.ui.theme.ExpenseContainerLight
import com.example.hkautobook.ui.theme.ExpenseRed
import com.example.hkautobook.ui.theme.ExpenseRedDark
import com.example.hkautobook.ui.theme.IncomeContainerDark
import com.example.hkautobook.ui.theme.IncomeContainerLight
import com.example.hkautobook.ui.theme.IncomeGreen
import com.example.hkautobook.ui.theme.IncomeGreenDark
import com.example.hkautobook.ui.theme.WarningAmber
import com.example.hkautobook.ui.theme.WarningAmberDark
import com.example.hkautobook.ui.theme.WarningContainerDark
import com.example.hkautobook.ui.theme.WarningContainerLight
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val logTimeFormatter = DateTimeFormatter.ofPattern("MM/dd HH:mm:ss")

private enum class LogFilter(val label: String) {
    ALL("全部"),
    SAVED("已記帳"),
    UNPARSED("未解析"),
    DUPLICATE("重複"),
    BLACKLISTED("黑名單")
}

private fun RawNotificationEntity.matchesFilter(filter: LogFilter): Boolean {
    val reason = displayReason()
    return when (filter) {
        LogFilter.ALL -> true
        LogFilter.SAVED -> reason == RawNotificationEntity.REASON_SAVED
        LogFilter.DUPLICATE -> reason == RawNotificationEntity.REASON_DUPLICATE_EXACT ||
            reason == RawNotificationEntity.REASON_DUPLICATE_CROSS
        LogFilter.BLACKLISTED -> reason == RawNotificationEntity.REASON_BLACKLISTED
        LogFilter.UNPARSED -> !isParsed && reason != RawNotificationEntity.REASON_BLACKLISTED
    }
}

@Composable
fun DebugLogScreen(
    rawNotifications: List<RawNotificationEntity>,
    blacklistedPackages: Set<String> = emptySet(),
    onSimulateSample: (SimulatedSample) -> Unit,
    onConvertToTransaction: (RawNotificationEntity) -> Unit,
    onToggleBlacklist: (packageName: String, blacklisted: Boolean, appName: String) -> Unit = { _, _, _ -> },
    onCopiedNotice: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var selectedFilter by remember { mutableStateOf(LogFilter.ALL) }

    val filteredLogs = remember(rawNotifications, selectedFilter) {
        rawNotifications.filter { it.matchesFilter(selectedFilter) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "通知日誌",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "僅自動保留最近 30 日原始通知，畫面顯示最新 200 筆，清楚列出解析／過濾原因，方便除錯與管理黑名單。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 模擬測試通知區
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "模擬測試通知（點按即時跑真實解析與去重流程）",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MainViewModel.SIMULATED_SAMPLES.forEach { sample ->
                                AssistChip(
                                    onClick = { onSimulateSample(sample) },
                                    label = { Text(sample.label) }
                                )
                            }
                        }
                    }
                }

                // 狀態篩選列
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LogFilter.entries.forEach { filter ->
                        val count = remember(rawNotifications, filter) {
                            rawNotifications.count { it.matchesFilter(filter) }
                        }
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text("${filter.label} ($count)") }
                        )
                    }
                }

                Text(
                    text = "攔截紀錄 (${filteredLogs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BugReport,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                        Text(
                            text = if (rawNotifications.isEmpty()) "尚未有通知紀錄" else "此篩選下暫無紀錄",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (rawNotifications.isEmpty()) {
                                "可點上方「模擬測試通知」立即測試解析引擎"
                            } else {
                                "試下切換上方其他篩選條件"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        } else {
            items(
                items = filteredLogs,
                key = { log -> "raw_${log.id}" }
            ) { log ->
                val isBlacklisted = log.packageName in blacklistedPackages
                RawNotificationCard(
                    log = log,
                    isBlacklisted = isBlacklisted,
                    onCopy = {
                        val copyText = "[${log.packageName}] ${log.title} | ${log.text} (原因: ${log.displayReason()})"
                        clipboardManager.setText(AnnotatedString(copyText))
                        onCopiedNotice()
                    },
                    onToggleBlacklist = {
                        onToggleBlacklist(log.packageName, !isBlacklisted, log.appName)
                    },
                    onConvert = { onConvertToTransaction(log) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun RawNotificationCard(
    log: RawNotificationEntity,
    isBlacklisted: Boolean,
    onCopy: () -> Unit,
    onToggleBlacklist: () -> Unit,
    onConvert: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val reason = log.displayReason()
    val isSaved = reason == RawNotificationEntity.REASON_SAVED
    val isDuplicate = reason == RawNotificationEntity.REASON_DUPLICATE_EXACT ||
        reason == RawNotificationEntity.REASON_DUPLICATE_CROSS
    val isBlacklistReason = reason == RawNotificationEntity.REASON_BLACKLISTED

    val badgeBg = when {
        isSaved -> if (isDark) IncomeContainerDark else IncomeContainerLight
        isBlacklistReason -> if (isDark) ExpenseContainerDark else ExpenseContainerLight
        isDuplicate -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> if (isDark) WarningContainerDark else WarningContainerLight
    }
    val badgeFg = when {
        isSaved -> if (isDark) IncomeGreenDark else IncomeGreen
        isBlacklistReason -> if (isDark) ExpenseRedDark else ExpenseRed
        isDuplicate -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> if (isDark) WarningAmberDark else WarningAmber
    }
    val badgeIcon = when {
        isSaved -> Icons.Rounded.CheckCircle
        isBlacklistReason -> Icons.Rounded.Block
        isDuplicate -> Icons.Rounded.FilterNone
        else -> Icons.AutoMirrored.Rounded.HelpOutline
    }
    val timeText = Instant.ofEpochMilli(log.timestamp)
        .atZone(ZoneId.systemDefault())
        .format(logTimeFormatter)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = log.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${log.packageName} · $timeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = badgeFg
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg
                        )
                    }
                }
            }

            if (log.title.isNotBlank()) {
                Text(
                    text = log.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
            }
            if (log.text.isNotBlank()) {
                Text(
                    text = log.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onToggleBlacklist) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (isBlacklisted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isBlacklisted) "移出黑名單" else "加入黑名單",
                        color = if (isBlacklisted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
                TextButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("複製")
                }
                Spacer(modifier = Modifier.width(4.dp))
                OutlinedButton(onClick = onConvert) {
                    Icon(
                        imageVector = Icons.Rounded.AddCard,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("轉為記帳")
                }
            }
        }
    }
}
