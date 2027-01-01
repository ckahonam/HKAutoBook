package com.example.hkautobook.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.LocalMall
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.ui.theme.CatDailyBgDark
import com.example.hkautobook.ui.theme.CatDailyBgLight
import com.example.hkautobook.ui.theme.CatDailyFgDark
import com.example.hkautobook.ui.theme.CatDailyFgLight
import com.example.hkautobook.ui.theme.CatDiningBgDark
import com.example.hkautobook.ui.theme.CatDiningBgLight
import com.example.hkautobook.ui.theme.CatDiningFgDark
import com.example.hkautobook.ui.theme.CatDiningFgLight
import com.example.hkautobook.ui.theme.CatEntertainmentBgDark
import com.example.hkautobook.ui.theme.CatEntertainmentBgLight
import com.example.hkautobook.ui.theme.CatEntertainmentFgDark
import com.example.hkautobook.ui.theme.CatEntertainmentFgLight
import com.example.hkautobook.ui.theme.CatOtherBgDark
import com.example.hkautobook.ui.theme.CatOtherBgLight
import com.example.hkautobook.ui.theme.CatOtherFgDark
import com.example.hkautobook.ui.theme.CatOtherFgLight
import com.example.hkautobook.ui.theme.CatShoppingBgDark
import com.example.hkautobook.ui.theme.CatShoppingBgLight
import com.example.hkautobook.ui.theme.CatShoppingFgDark
import com.example.hkautobook.ui.theme.CatShoppingFgLight
import com.example.hkautobook.ui.theme.CatTransferBgDark
import com.example.hkautobook.ui.theme.CatTransferBgLight
import com.example.hkautobook.ui.theme.CatTransferFgDark
import com.example.hkautobook.ui.theme.CatTransferFgLight
import com.example.hkautobook.ui.theme.CatTransportBgDark
import com.example.hkautobook.ui.theme.CatTransportBgLight
import com.example.hkautobook.ui.theme.CatTransportFgDark
import com.example.hkautobook.ui.theme.CatTransportFgLight
import com.example.hkautobook.ui.theme.ExpenseRed
import com.example.hkautobook.ui.theme.ExpenseRedDark
import com.example.hkautobook.ui.theme.IncomeGreen
import com.example.hkautobook.ui.theme.IncomeGreenDark
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun categoryIcon(category: String): ImageVector = when (category) {
    TransactionEntity.CATEGORY_DINING -> Icons.Rounded.Restaurant
    TransactionEntity.CATEGORY_TRANSPORT -> Icons.Rounded.DirectionsBus
    TransactionEntity.CATEGORY_SHOPPING -> Icons.Rounded.LocalMall
    TransactionEntity.CATEGORY_DAILY -> Icons.Rounded.ShoppingCart
    TransactionEntity.CATEGORY_ENTERTAINMENT -> Icons.Rounded.Movie
    TransactionEntity.CATEGORY_TRANSFER -> Icons.Rounded.SwapHoriz
    else -> Icons.Rounded.Category
}

fun categoryColors(category: String, isDark: Boolean): Pair<Color, Color> = when (category) {
    TransactionEntity.CATEGORY_DINING ->
        if (isDark) CatDiningBgDark to CatDiningFgDark else CatDiningBgLight to CatDiningFgLight
    TransactionEntity.CATEGORY_TRANSPORT ->
        if (isDark) CatTransportBgDark to CatTransportFgDark else CatTransportBgLight to CatTransportFgLight
    TransactionEntity.CATEGORY_SHOPPING ->
        if (isDark) CatShoppingBgDark to CatShoppingFgDark else CatShoppingBgLight to CatShoppingFgLight
    TransactionEntity.CATEGORY_DAILY ->
        if (isDark) CatDailyBgDark to CatDailyFgDark else CatDailyBgLight to CatDailyFgLight
    TransactionEntity.CATEGORY_ENTERTAINMENT ->
        if (isDark) CatEntertainmentBgDark to CatEntertainmentFgDark else CatEntertainmentBgLight to CatEntertainmentFgLight
    TransactionEntity.CATEGORY_TRANSFER ->
        if (isDark) CatTransferBgDark to CatTransferFgDark else CatTransferBgLight to CatTransferFgLight
    else ->
        if (isDark) CatOtherBgDark to CatOtherFgDark else CatOtherBgLight to CatOtherFgLight
}

fun formatCurrencyAmount(amount: Double, currency: String): String {
    val code = currency.uppercase(Locale.ENGLISH)
    val prefix = when (code) {
        "HKD" -> "HK$"
        "CNY" -> "CNY "
        "JPY" -> "¥"
        "USD" -> "US$"
        "MOP" -> "MOP "
        "SGD" -> "S$"
        "THB" -> "฿"
        "VND" -> "₫"
        "KRW" -> "₩"
        else -> "$code "
    }
    return if (code in setOf("JPY", "KRW", "VND") && amount % 1.0 == 0.0) {
        "$prefix${String.format(Locale.US, "%,.0f", amount)}"
    } else {
        "$prefix${String.format(Locale.US, "%,.2f", amount)}"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionRow(
    transaction: TransactionEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            value == SwipeToDismissBoxValue.EndToStart
        }
    )

    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete()
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "刪除",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    ) {
        val (badgeBg, badgeFg) = categoryColors(transaction.category, isDark)
        val amountColor: Color = when (transaction.type) {
            TransactionEntity.TYPE_EXPENSE -> if (isDark) ExpenseRedDark else ExpenseRed
            TransactionEntity.TYPE_INCOME -> if (isDark) IncomeGreenDark else IncomeGreen
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        val sign = when (transaction.type) {
            TransactionEntity.TYPE_EXPENSE -> "-"
            TransactionEntity.TYPE_INCOME -> "+"
            else -> "⇄ "
        }
        val timeText = Instant.ofEpochMilli(transaction.timestamp)
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(transaction.category),
                    contentDescription = transaction.category,
                    tint = badgeFg,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = transaction.merchant,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (transaction.isAutoCaptured) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Text(
                                text = "自動",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "${transaction.category} · ${transaction.sourceApp} · $timeText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (transaction.note.isNotBlank()) {
                    Text(
                        text = transaction.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = "$sign${formatCurrencyAmount(transaction.amount, transaction.currency)}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = amountColor
            )
        }
    }
}

@Composable
fun TransactionCard(
    transaction: TransactionEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        TransactionRow(
            transaction = transaction,
            onClick = onClick,
            onDelete = onDelete
        )
    }
}
