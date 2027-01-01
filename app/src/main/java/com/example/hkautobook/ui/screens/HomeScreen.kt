package com.example.hkautobook.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.ui.MonthlySummary
import com.example.hkautobook.ui.components.PermissionBanner
import com.example.hkautobook.ui.components.TransactionRow
import com.example.hkautobook.ui.components.formatCurrencyAmount
import com.example.hkautobook.ui.theme.HeroGradientEndDark
import com.example.hkautobook.ui.theme.HeroGradientEndLight
import com.example.hkautobook.ui.theme.HeroGradientStartDark
import com.example.hkautobook.ui.theme.HeroGradientStartLight
import com.example.hkautobook.util.UpdateInfo
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val dayHeaderFormatter = DateTimeFormatter.ofPattern("M月d日 (E)", Locale.TRADITIONAL_CHINESE)

private enum class HomeTypeFilter(val label: String, val rawType: String?) {
    ALL("全部", null),
    EXPENSE("支出", TransactionEntity.TYPE_EXPENSE),
    INCOME("收入", TransactionEntity.TYPE_INCOME),
    TRANSFER("轉帳", TransactionEntity.TYPE_TRANSFER)
}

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
    var selectedTypeFilter by remember { mutableStateOf(HomeTypeFilter.ALL) }

    val displayedTransactions = remember(transactions, selectedTypeFilter) {
        val target = selectedTypeFilter.rawType
        if (target == null) transactions else transactions.filter { it.type == target }
    }

    val grouped = remember(displayedTransactions) {
        val zone = ZoneId.systemDefault()
        displayedTransactions.groupBy { tx ->
            Instant.ofEpochMilli(tx.timestamp).atZone(zone).toLocalDate()
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddClick,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("手動記帳", fontWeight = FontWeight.SemiBold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Header with compact month switcher pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "自動記帳Assistant",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = "記帳資料 100% 留存本機",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                            ) {
                                IconButton(
                                    onClick = onPreviousMonth,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ChevronLeft,
                                        contentDescription = "上一個月",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${selectedMonth.monthValue}月",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                                IconButton(
                                    onClick = onNextMonth,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = "下一個月",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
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
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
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
                                            color = MaterialTheme.colorScheme.primary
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

                    HeroMonthlySummaryCard(
                        selectedMonth = selectedMonth,
                        summary = summary
                    )

                    // Search bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = "搜尋商戶、分類、來源或備註",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "清除")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Quick type filter pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HomeTypeFilter.entries.forEach { filter ->
                            val selected = selectedTypeFilter == filter
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = if (selected) null else BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable { selectedTypeFilter = filter }
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (displayedTransactions.isEmpty()) {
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
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                            Text(
                                text = when {
                                    searchQuery.isNotBlank() || selectedTypeFilter != HomeTypeFilter.ALL ->
                                        "找不到符合篩選條件的紀錄"
                                    else -> "本月暫無記帳紀錄"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "按右下角「手動記帳」補記，或到「日誌」試玩模擬通知",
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
                    item(key = "day_group_$date") {
                        val dateLabel = when (date) {
                            today -> "今天 · ${date.format(dayHeaderFormatter)}"
                            yesterday -> "昨天 · ${date.format(dayHeaderFormatter)}"
                            else -> date.format(dayHeaderFormatter)
                        }
                        val dayHkdExpense = dayList
                            .filter { it.currency.equals("HKD", true) && it.type == TransactionEntity.TYPE_EXPENSE }
                            .sumOf { it.amount }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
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
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column {
                                    dayList.forEachIndexed { index, tx ->
                                        TransactionRow(
                                            transaction = tx,
                                            onClick = { onEditTransaction(tx) },
                                            onDelete = { onDeleteTransaction(tx) }
                                        )
                                        if (index < dayList.lastIndex) {
                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                                modifier = Modifier.padding(start = 66.dp, end = 14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMonthlySummaryCard(
    selectedMonth: YearMonth,
    summary: MonthlySummary
) {
    val isDark = isSystemInDarkTheme()
    val gradientColors = if (isDark) {
        listOf(HeroGradientStartDark, HeroGradientEndDark)
    } else {
        listOf(HeroGradientStartLight, HeroGradientEndLight)
    }
    val heroText = Color(0xFFFFFFFF)
    val heroMuted = Color(0xCCFFFFFF)

    val net = summary.hkdNet
    val netText = when {
        net > 0.0 -> "+${formatCurrencyAmount(net, "HKD")}"
        net < 0.0 -> "-${formatCurrencyAmount(abs(net), "HKD")}"
        else -> formatCurrencyAmount(0.0, "HKD")
    }
    val totalFlow = summary.convertedHkdExpense + summary.convertedHkdIncome
    val expenseRatio = if (totalFlow > 0.0) {
        (summary.convertedHkdExpense / totalFlow).toFloat().coerceIn(0f, 1f)
    } else {
        0.5f
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(colors = gradientColors))
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = if (summary.hasForeignCurrency) "本月淨收支 (≈HKD)" else "本月淨收支 (HKD)",
                        style = MaterialTheme.typography.labelMedium,
                        color = heroMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = netText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            letterSpacing = (-0.5).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = heroText
                    )
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${selectedMonth.year}年${selectedMonth.monthValue}月",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = heroText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Expense / Income ratio bar
            if (totalFlow > 0.0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                ) {
                    if (expenseRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(expenseRatio.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .background(Color(0xFFFCA5A5))
                        )
                    }
                    val incomeRatio = 1f - expenseRatio
                    if (incomeRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(incomeRatio.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .background(Color(0xFF6EE7B7))
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroStatColumn(
                    label = "支出",
                    value = formatCurrencyAmount(summary.convertedHkdExpense, "HKD"),
                    mutedColor = heroMuted,
                    valueColor = heroText,
                    modifier = Modifier.weight(1f)
                )
                HeroStatColumn(
                    label = "收入",
                    value = formatCurrencyAmount(summary.convertedHkdIncome, "HKD"),
                    mutedColor = heroMuted,
                    valueColor = heroText,
                    modifier = Modifier.weight(1f)
                )
                HeroStatColumn(
                    label = "已排除轉帳",
                    value = formatCurrencyAmount(summary.transferHkdTotal, "HKD"),
                    mutedColor = heroMuted,
                    valueColor = heroText,
                    alignment = Alignment.End,
                    modifier = Modifier.weight(1f)
                )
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
                Text(
                    text = "已按參考匯率折算｜${foreignParts.joinToString(" · ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = heroMuted
                )
            }
        }
    }
}

@Composable
private fun HeroStatColumn(
    label: String,
    value: String,
    mutedColor: Color,
    valueColor: Color,
    alignment: Alignment.Horizontal = Alignment.Start,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            maxLines = 1
        )
    }
}
