package com.example.hkautobook.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 正式記帳紀錄表。
 * amount 永遠儲存正數，配合 type ("EXPENSE" / "INCOME") 判斷收支方向。
 */
@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["rawHash"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amount: Double,
    val currency: String = "HKD",
    val type: String = TYPE_EXPENSE,
    val merchant: String,
    val category: String = CATEGORY_OTHER,
    val sourceApp: String,
    val packageName: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val note: String = "",
    val rawHash: String? = null,
    val isAutoCaptured: Boolean = false
) {
    companion object {
        const val TYPE_EXPENSE = "EXPENSE"
        const val TYPE_INCOME = "INCOME"
        const val TYPE_TRANSFER = "TRANSFER"

        const val CATEGORY_DINING = "餐飲"
        const val CATEGORY_TRANSPORT = "交通"
        const val CATEGORY_SHOPPING = "購物"
        const val CATEGORY_DAILY = "日用品"
        const val CATEGORY_ENTERTAINMENT = "娛樂"
        const val CATEGORY_TRANSFER = "轉帳/增值"
        const val CATEGORY_OTHER = "其他"

        val DEFAULT_CATEGORIES = listOf(
            CATEGORY_DINING,
            CATEGORY_TRANSPORT,
            CATEGORY_SHOPPING,
            CATEGORY_DAILY,
            CATEGORY_ENTERTAINMENT,
            CATEGORY_TRANSFER,
            CATEGORY_OTHER
        )

        val SUPPORTED_CURRENCIES = listOf(
            "HKD", "CNY", "JPY", "USD", "MOP", "GBP", "EUR", "TWD",
            "THB", "VND", "KRW", "SGD"
        )
    }
}
