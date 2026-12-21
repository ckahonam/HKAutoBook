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
    val isParsed: Boolean = false
)
