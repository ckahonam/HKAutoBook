package com.example.hkautobook.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.hkautobook.data.local.TransactionEntity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val sheetDateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditSheet(
    initial: TransactionEntity?,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity) -> Unit,
    onDelete: ((TransactionEntity) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = initial != null && initial.id != 0L

    var type by remember(initial) { mutableStateOf(initial?.type ?: TransactionEntity.TYPE_EXPENSE) }
    var amountText by remember(initial) {
        mutableStateOf(
            if (initial != null && initial.amount > 0.0) {
                if (initial.amount % 1.0 == 0.0) String.format(Locale.US, "%.0f", initial.amount)
                else String.format(Locale.US, "%.2f", initial.amount)
            } else ""
        )
    }
    var currency by remember(initial) { mutableStateOf(initial?.currency ?: "HKD") }
    var merchant by remember(initial) { mutableStateOf(initial?.merchant ?: "") }
    var category by remember(initial) { mutableStateOf(initial?.category ?: TransactionEntity.CATEGORY_DINING) }
    var sourceApp by remember(initial) { mutableStateOf(initial?.sourceApp ?: "手動") }
    var note by remember(initial) { mutableStateOf(initial?.note ?: "") }
    var timestamp by remember(initial) { mutableLongStateOf(initial?.timestamp ?: System.currentTimeMillis()) }
    var amountError by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isEditing) "編輯記帳" else "快速手動記帳",
                style = MaterialTheme.typography.titleLarge
            )

            // 支出 / 收入 / 轉帳 切換
            val types = listOf(
                TransactionEntity.TYPE_EXPENSE to "支出",
                TransactionEntity.TYPE_INCOME to "收入",
                TransactionEntity.TYPE_TRANSFER to "轉帳/增值"
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                types.forEachIndexed { index, (value, label) ->
                    SegmentedButton(
                        selected = type == value,
                        onClick = {
                            type = value
                            if (value == TransactionEntity.TYPE_TRANSFER) {
                                category = TransactionEntity.CATEGORY_TRANSFER
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = types.size)
                    ) {
                        Text(label)
                    }
                }
            }

            // 金額
            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it.filter { ch -> ch.isDigit() || ch == '.' }
                    amountError = false
                },
                label = { Text("金額 ($currency)") },
                placeholder = { Text("0.00") },
                isError = amountError,
                supportingText = if (amountError) {
                    { Text("請輸入大於 0 的有效金額") }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 幣別
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransactionEntity.SUPPORTED_CURRENCIES.forEach { code ->
                    FilterChip(
                        selected = currency == code,
                        onClick = { currency = code },
                        label = { Text(code) }
                    )
                }
            }

            // 商戶 / 描述
            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text("商戶或描述") },
                placeholder = { Text("例如：大家樂、現金搭車") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 分類
            Text(
                text = "分類",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransactionEntity.DEFAULT_CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            // 來源與時間
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = sourceApp,
                    onValueChange = { sourceApp = it },
                    label = { Text("來源") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = Instant.ofEpochMilli(timestamp)
                        .atZone(ZoneId.systemDefault())
                        .format(sheetDateFormatter),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("時間") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
            }

            // 備註
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("備註（可選）") },
                placeholder = { Text("例如：原幣：CNY 100.00") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isEditing && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(initial!!) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        Text(" 刪除")
                    }
                }
                Button(
                    onClick = {
                        val parsedAmount = amountText.toDoubleOrNull()
                        if (parsedAmount == null || parsedAmount <= 0.0) {
                            amountError = true
                            return@Button
                        }
                        val finalMerchant = merchant.trim().ifBlank {
                            when (type) {
                                TransactionEntity.TYPE_EXPENSE -> "手動支出"
                                TransactionEntity.TYPE_INCOME -> "手動收入"
                                else -> "轉帳 / 增值"
                            }
                        }
                        onSave(
                            TransactionEntity(
                                id = initial?.id ?: 0L,
                                amount = parsedAmount,
                                currency = currency,
                                type = type,
                                merchant = finalMerchant,
                                category = category,
                                sourceApp = sourceApp.trim().ifBlank { "手動" },
                                packageName = initial?.packageName,
                                timestamp = timestamp,
                                note = note.trim(),
                                rawHash = initial?.rawHash,
                                isAutoCaptured = initial?.isAutoCaptured ?: false
                            )
                        )
                    },
                    modifier = Modifier.weight(1.6f)
                ) {
                    Text(if (isEditing) "儲存修改" else "立即記帳")
                }
            }
        }
    }
}
