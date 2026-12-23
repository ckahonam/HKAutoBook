package com.example.hkautobook

import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.util.CsvExporter
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class CsvExporterTest {

    @Test
    fun `buildCsvContent writes utf8 bom header and escapes fields properly`() {
        val tx = TransactionEntity(
            id = 1L,
            amount = 108.5,
            currency = "HKD",
            type = TransactionEntity.TYPE_EXPENSE,
            merchant = "喜茶, \"深圳灣\"",
            category = TransactionEntity.CATEGORY_DINING,
            sourceApp = "雲閃付 UnionPay",
            packageName = "com.unionpay",
            timestamp = 1_766_328_000_000L,
            note = "原幣：CNY 100.00",
            isAutoCaptured = true
        )

        val csv = CsvExporter.buildCsvContent(listOf(tx), zoneId = ZoneId.of("Asia/Hong_Kong"))
        assertTrue("Expected UTF-8 BOM prefix", csv.startsWith("\uFEFF"))
        assertTrue("Expected Chinese header", csv.contains("日期時間,收支方向,金額,幣別,商戶,分類,來源,是否自動記帳,備註,套件名稱"))
        assertTrue("Expected escaped merchant", csv.contains("\"喜茶, \"\"深圳灣\"\"\""))
        assertTrue("Expected formatted amount", csv.contains("108.50"))
        assertTrue("Expected original currency note", csv.contains("原幣：CNY 100.00"))
        assertTrue("Expected auto-captured flag", csv.contains(",是,"))

        val transfer = tx.copy(id = 2L, type = TransactionEntity.TYPE_TRANSFER, merchant = "八達通自動增值", amount = 500.0)
        val transferCsv = CsvExporter.buildCsvContent(listOf(transfer), zoneId = ZoneId.of("Asia/Hong_Kong"))
        assertTrue("Expected transfer label", transferCsv.contains(",轉帳/增值,"))
    }
}
