package com.example.hkautobook.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.ui.MonthlySummary
import com.example.hkautobook.ui.components.PermissionBanner
import com.example.hkautobook.ui.components.TransactionCard
import com.example.hkautobook.ui.components.formatCurrencyAmount
import com.example.hkautobook.ui.theme.ExpenseRed
import com.example.hkautobook.ui.theme.ExpenseRedDark
import com.example.hkautobook.ui.theme.IncomeGreen
import com.example.hkautobook.ui.theme.IncomeGreenDark
import com.example.hkautobook.util.UpdateInfo
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayHeaderFormatter = DateTimeFormatter.ofPattern("M月d日 (E)", Locale.TRADITIONAL_CHINESE)

@Composable
fun HomeScreen(
    selectedMonth: YearMonth,
    summary: MonthlySummary,
    transactions: List<TransactionEntity>,
    searchQuery: String,
    isNotificationListenerEnabled: Boolean,
    availableUpdate: UpdateInfo? = null,
    updateDownloadProgress: Int? = null,
    onInstallUpdateClick: (UpdateInfo) -> Unit = {},
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSettingsForPermission: () -> Unit,
    onAddClick: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit
) {
    val grouped = remember(transactions) {
        val zone = ZoneId.systemDefault()
        transactions.groupBy { tx ->
            Instant.ofEpochMilli(tx.timestamp).atZone(zone).toLocalDate()
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "手動記帳")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "自動記帳Assistant",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = "本地優先 · 記帳資料全存本機",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (!isNotificationListenerEnabled) {
                        PermissionBanner(onClick = onOpenSettingsForPermission)
                    }

                    if (availableUpdate != null) {
                        val isDownloading = updateDownloadProgress != null
                        Surface(
                            onClick = { onInstallUpdateClick(availableUpdate) },
                            enabled = !isDownloading,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "發現新版本 ${availableUpdate.tagName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = if (isDownloading) {
                                                "正在下載更新 ${updateDownloadProgress}%..."
                                            } else {
                                                "點此直接下載並覆蓋更新，保留所有資料"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    if (!isDownloading) {
                                        Text(
                                            text = "下載並更新 ›",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                if (updateDownloadProgress != null) {
                                    LinearProgressIndicator(
                                        progress = { (updateDownloadProgress / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    MonthlySummaryCard(
                        selectedMonth = selectedMonth,
                        summary = summary,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("搜尋商戶、分類、來源或備註") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "清除")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (transactions.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                            Text(
                                text = if (searchQuery.isBlank()) "本月暫無記帳紀錄" else "找不到符合條件的紀錄",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "按右下角「+」快速手動記帳，或到「日誌」試玩模擬通知",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            } else {
                val today = LocalDate.now()
                val yesterday = today.minusDays(1)
                grouped.forEach { (date, dayList) ->
                    item(key = "header_$date") {
                        val dateLabel = when (date) {
                            today -> "今天 · ${date.format(dayHeaderFormatter)}"
                            yesterday -> "昨天 · ${date.format(dayHeaderFormatter)}"
                            else -> date.format(dayHeaderFormatter)
                        }
                        val dayHkdExpense = dayList
                            .filter { it.currency.equals("HKD", true) && it.type == TransactionEntity.TYPE_EXPENSE }
                            .sumOf { it.amount }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (dayHkdExpense > 0.0) {
                                Text(
                                    text = "支出 ${formatCurrencyAmount(dayHkdExpense, "HKD")}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(
                        items = dayList,
                        key = { tx -> "tx_${tx.id}" }
                    ) { tx ->
                        TransactionCard(
                            transaction = tx,
                            onClick = { onEditTransaction(tx) },
                            onDelete = { onDeleteTransaction(tx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlySummaryCard(
    selectedMonth: YearMonth,
    summary: MonthlySummary,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val expenseColor = if (isDark) ExpenseRedDark else ExpenseRed
    val incomeColor = if (isDark) IncomeGreenDark else IncomeGreen

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一個月")
                }
                Text(
                    text = "${selectedMonth.year}年 ${selectedMonth.monthValue}月",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "下一個月")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (summary.hasForeignCurrency) "本月總支出 (≈HKD)" else "本月支出 (HKD)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatCurrencyAmount(summary.convertedHkdExpense, "HKD"),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = expenseColor
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (summary.hasForeignCurrency) "本月總收入 (≈HKD)" else "本月收入 / 退款",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatCurrencyAmount(summary.convertedHkdIncome, "HKD"),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = incomeColor
                    )
                }
            }

            if (summary.hasForeignCurrency) {
                val foreignParts = buildList {
                    if (summary.hkdExpense > 0.0) {
                        add("支出 ${formatCurrencyAmount(summary.hkdExpense, "HKD")}")
                    }
                    summary.foreignExpenseByCurrency.forEach { (cur, amt) ->
                        add("支出 ${formatCurrencyAmount(amt, cur)}")
                    }
                    summary.foreignIncomeByCurrency.forEach { (cur, amt) ->
                        add("收入 ${formatCurrencyAmount(amt, cur)}")
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Text(
                        text = "已按參考匯率折算｜${foreignParts.joinToString(" · ")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (summary.transferHkdTotal > 0.0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Text(
                        text = "已排除轉帳 / 增值：≈${formatCurrencyAmount(summary.transferHkdTotal, "HKD")}（不計入收支）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
