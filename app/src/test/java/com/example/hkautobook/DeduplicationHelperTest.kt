package com.example.hkautobook

import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.util.DeduplicationHelper
import com.example.hkautobook.util.DuplicateReason
import org.junit.Assert.assertEquals
import org.junit.Test

class DeduplicationHelperTest {

    private val baseTime = 1_766_328_000_000L

    private fun existingTx(
        packageName: String,
        amount: Double,
        currency: String = "HKD",
        type: String = TransactionEntity.TYPE_EXPENSE,
        title: String = "付款通知",
        text: String = "HK$45.00 - 麥當勞",
        timestamp: Long = baseTime
    ) = TransactionEntity(
        id = 1L,
        amount = amount,
        currency = currency,
        type = type,
        merchant = "麥當勞",
        category = TransactionEntity.CATEGORY_DINING,
        sourceApp = packageName,
        packageName = packageName,
        timestamp = timestamp,
        rawHash = DeduplicationHelper.computeRawHash(title, text),
        isAutoCaptured = true
    )

    @Test
    fun `exact same rawHash within 10 minutes is skipped`() {
        val title = "付款通知"
        val text = "HK$45.00 - 麥當勞"
        val hash = DeduplicationHelper.computeRawHash(title, text)
        val reason = DeduplicationHelper.checkDuplicate(
            candidatePackageName = "com.samsung.android.spay",
            candidateAmount = 45.0,
            candidateCurrency = "HKD",
            candidateType = TransactionEntity.TYPE_EXPENSE,
            candidateRawHash = hash,
            candidateTimestamp = baseTime + 2 * 60_000L,
            recentTransactions = listOf(existingTx("com.samsung.android.spay", 45.0, title = title, text = text))
        )
        assertEquals(DuplicateReason.EXACT_HASH, reason)
    }

    @Test
    fun `cross app same currency and amount within 10 minutes is skipped`() {
        val candidateHash = DeduplicationHelper.computeRawHash("HSBC 信用卡", "您已於 麥當勞 消費 HK$45.00")
        val reason = DeduplicationHelper.checkDuplicate(
            candidatePackageName = "hk.com.hsbc.hsbchk",
            candidateAmount = 45.0,
            candidateCurrency = "HKD",
            candidateType = TransactionEntity.TYPE_EXPENSE,
            candidateRawHash = candidateHash,
            candidateTimestamp = baseTime + 3 * 60_000L,
            recentTransactions = listOf(existingTx("com.samsung.android.spay", 45.0))
        )
        assertEquals(DuplicateReason.CROSS_APP_MATCH, reason)
    }

    @Test
    fun `cross app amount diff under 1 percent is treated as duplicate`() {
        val candidateHash = DeduplicationHelper.computeRawHash("HSBC", "HKD 100.50")
        val reason = DeduplicationHelper.checkDuplicate(
            candidatePackageName = "hk.com.hsbc.hsbchk",
            candidateAmount = 100.50,
            candidateCurrency = "HKD",
            candidateType = TransactionEntity.TYPE_EXPENSE,
            candidateRawHash = candidateHash,
            candidateTimestamp = baseTime + 60_000L,
            recentTransactions = listOf(existingTx("com.unionpay", 100.00))
        )
        assertEquals(DuplicateReason.CROSS_APP_MATCH, reason)
    }

    @Test
    fun `cross app amount diff 1 percent or more is allowed`() {
        val candidateHash = DeduplicationHelper.computeRawHash("HSBC", "HKD 102.00")
        val reason = DeduplicationHelper.checkDuplicate(
            candidatePackageName = "hk.com.hsbc.hsbchk",
            candidateAmount = 102.00,
            candidateCurrency = "HKD",
            candidateType = TransactionEntity.TYPE_EXPENSE,
            candidateRawHash = candidateHash,
            candidateTimestamp = baseTime + 60_000L,
            recentTransactions = listOf(existingTx("com.unionpay", 100.00))
        )
        assertEquals(DuplicateReason.NONE, reason)
    }

    @Test
    fun `same app consecutive purchases with different rawHash MUST be allowed`() {
        val first = existingTx(
            packageName = "com.samsung.android.spay",
            amount = 15.0,
            title = "付款通知",
            text = "HK$15.00 - 7-Eleven (單號 A01)"
        )
        val secondHash = DeduplicationHelper.computeRawHash("付款通知", "HK$15.00 - 7-Eleven (單號 A02)")
        val reason = DeduplicationHelper.checkDuplicate(
            candidatePackageName = "com.samsung.android.spay",
            candidateAmount = 15.0,
            candidateCurrency = "HKD",
            candidateType = TransactionEntity.TYPE_EXPENSE,
            candidateRawHash = secondHash,
            candidateTimestamp = baseTime + 60_000L,
            recentTransactions = listOf(first)
        )
        assertEquals(DuplicateReason.NONE, reason)
    }

    @Test
    fun `cross app outside 10 minute window is allowed`() {
        val candidateHash = DeduplicationHelper.computeRawHash("HSBC", "HK$45.00")
        val reason = DeduplicationHelper.checkDuplicate(
            candidatePackageName = "hk.com.hsbc.hsbchk",
            candidateAmount = 45.0,
            candidateCurrency = "HKD",
            candidateType = TransactionEntity.TYPE_EXPENSE,
            candidateRawHash = candidateHash,
            candidateTimestamp = baseTime + 11 * 60_000L,
            recentTransactions = listOf(existingTx("com.samsung.android.spay", 45.0))
        )
        assertEquals(DuplicateReason.NONE, reason)
    }

    @Test
    fun `different currency or different type is allowed`() {
        val hash = DeduplicationHelper.computeRawHash("HSBC", "Refund HK$45.00")
        val diffType = DeduplicationHelper.checkDuplicate(
            candidatePackageName = "hk.com.hsbc.hsbchk",
            candidateAmount = 45.0,
            candidateCurrency = "HKD",
            candidateType = TransactionEntity.TYPE_INCOME,
            candidateRawHash = hash,
            candidateTimestamp = baseTime + 30_000L,
            recentTransactions = listOf(existingTx("com.samsung.android.spay", 45.0))
        )
        assertEquals(DuplicateReason.NONE, diffType)

        val diffCurrency = DeduplicationHelper.checkDuplicate(
            candidatePackageName = "hk.com.hsbc.hsbchk",
            candidateAmount = 45.0,
            candidateCurrency = "CNY",
            candidateType = TransactionEntity.TYPE_EXPENSE,
            candidateRawHash = hash,
            candidateTimestamp = baseTime + 30_000L,
            recentTransactions = listOf(existingTx("com.samsung.android.spay", 45.0, currency = "HKD"))
        )
        assertEquals(DuplicateReason.NONE, diffCurrency)
    }
}
