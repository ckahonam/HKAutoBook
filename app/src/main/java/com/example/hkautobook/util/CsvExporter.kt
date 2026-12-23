package com.example.hkautobook.util

import android.content.Context
import android.net.Uri
import com.example.hkautobook.data.local.TransactionEntity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 透過 Android Storage Access Framework (SAF) 匯出 Google Sheets / Excel 兼容的 UTF-8 CSV 檔案。
 */
object CsvExporter {

    private const val UTF8_BOM = "\uFEFF"
    private val csvDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val fileNameDateFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")

    private val HEADER = listOf(
        "日期時間",
        "收支方向",
        "金額",
        "幣別",
        "商戶",
        "分類",
        "來源",
        "是否自動記帳",
        "備註",
        "套件名稱"
    )

    fun suggestFileName(nowMs: Long = System.currentTimeMillis()): String {
        val stamp = Instant.ofEpochMilli(nowMs)
            .atZone(ZoneId.systemDefault())
            .format(fileNameDateFormatter)
        return "hk_autobook_$stamp.csv"
    }

    fun buildCsvContent(
        transactions: List<TransactionEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append(HEADER.joinToString(",") { escapeCsvField(it) })
        sb.append('\n')

        for (tx in transactions) {
            val dateTime = Instant.ofEpochMilli(tx.timestamp)
                .atZone(zoneId)
                .format(csvDateFormatter)
            val directionLabel = when (tx.type) {
                TransactionEntity.TYPE_EXPENSE -> "支出"
                TransactionEntity.TYPE_INCOME -> "收入"
                TransactionEntity.TYPE_TRANSFER -> "轉帳/增值"
                else -> tx.type
            }
            val amountStr = String.format(Locale.US, "%.2f", tx.amount)
            val autoLabel = if (tx.isAutoCaptured) "是" else "否"

            val row = listOf(
                escapeCsvField(dateTime),
                escapeCsvField(directionLabel),
                amountStr,
                escapeCsvField(tx.currency),
                escapeCsvField(tx.merchant),
                escapeCsvField(tx.category),
                escapeCsvField(tx.sourceApp),
                escapeCsvField(autoLabel),
                escapeCsvField(tx.note),
                escapeCsvField(tx.packageName.orEmpty())
            )
            sb.append(row.joinToString(","))
            sb.append('\n')
        }
        return sb.toString()
    }

    fun escapeCsvField(raw: String): String {
        val sanitized = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        val needsQuote = sanitized.contains(',') || sanitized.contains('"')
        val escaped = sanitized.replace("\"", "\"\"")
        return if (needsQuote) "\"$escaped\"" else escaped
    }

    fun exportToUri(
        context: Context,
        uri: Uri,
        transactions: List<TransactionEntity>
    ): Result<Int> = runCatching {
        val content = buildCsvContent(transactions)
        val outputStream = context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("無法開啟目標檔案進行寫入")
        outputStream.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        }
        transactions.size
    }
}
