package com.example.hkautobook.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 原始通知日誌表（僅紀錄白名單 App 通知，方便除錯與新增 Regex 規則）。
 */
@Entity(
    tableName = "raw_notifications",
    indices = [
        Index(value = ["timestamp"])
    ]
)
data class RawNotificationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isParsed: Boolean = false,
    val statusReason: String = ""
) {
    fun displayReason(): String {
        if (statusReason.isNotBlank()) return statusReason
        return if (isParsed) REASON_SAVED else REASON_LEGACY_UNPARSED
    }

    companion object {
        const val REASON_SAVED = "已記帳"
        const val REASON_DUPLICATE_EXACT = "已略過（完全重複）"
        const val REASON_DUPLICATE_CROSS = "已略過（跨 App 重複）"
        const val REASON_BLACKLISTED = "已黑名單忽略"
        const val REASON_CUSTOM_KEYWORD_PREFIX = "命中自訂過濾字："
        const val REASON_FAILED_TX = "交易失敗或已取消"
        const val REASON_SCHEDULED_NOTICE = "預約／設定提醒（未扣帳）"
        const val REASON_EXCLUDED_BUILTIN = "命中內置過濾規則"
        const val REASON_NO_TX_HINT = "缺少交易關鍵字"
        const val REASON_NO_AMOUNT = "無有效金額"
        const val REASON_LEGACY_UNPARSED = "未辨識"
    }
}
