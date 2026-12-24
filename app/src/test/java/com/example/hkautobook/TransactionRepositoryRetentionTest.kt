package com.example.hkautobook

import com.example.hkautobook.data.local.RawNotificationEntity
import com.example.hkautobook.data.local.TransactionDao
import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.data.repository.TransactionRepository
import com.example.hkautobook.service.BookkeepingNotificationService
import com.example.hkautobook.service.NotificationProcessResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionRepositoryRetentionTest {

    @Test
    fun `pruneOldRawNotifications deletes strictly older than 30 days and never touches transactions`() = runTest {
        val nowMs = 1_766_368_000_000L
        val fakeDao = FakeTransactionDao()
        val repo = TransactionRepository(fakeDao)

        val deletedCount = repo.pruneOldRawNotifications(nowMs = nowMs)

        val expectedCutoff = nowMs - 30L * 24L * 60L * 60L * 1000L
        assertEquals(expectedCutoff, fakeDao.lastRawPruneCutoffMs)
        assertEquals(3, deletedCount)
        assertNull(fakeDao.lastTxPruneCutoffMs)
        assertFalse(fakeDao.transactionsDeleted)
    }

    @Test
    fun `pruneOldTransactions enforces 3-year retention and skips pruning when set to 0 (forever)`() = runTest {
        val nowMs = 1_766_368_000_000L
        val fakeDao = FakeTransactionDao()
        val repo = TransactionRepository(fakeDao)

        val keptForever = repo.pruneOldTransactions(retentionYears = 0, nowMs = nowMs)
        assertEquals(0, keptForever)
        assertNull(fakeDao.lastTxPruneCutoffMs)

        val pruned = repo.pruneOldTransactions(retentionYears = 3, nowMs = nowMs)
        val expectedCutoff = nowMs - 3L * 365L * 24L * 60L * 60L * 1000L
        assertEquals(expectedCutoff, fakeDao.lastTxPruneCutoffMs)
        assertEquals(5, pruned)
    }

    @Test
    fun `blacklisted app is still logged in raw_notifications with blacklisted reason and never saved as transaction`() = runTest {
        val fakeDao = FakeTransactionDao()
        val repo = TransactionRepository(fakeDao)

        val result = BookkeepingNotificationService.processNotification(
            repository = repo,
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            title = "阿明",
            text = "已付款 HK$80.00",
            blacklistedPackages = setOf("com.whatsapp")
        )

        assertTrue(result is NotificationProcessResult.IgnoredBlacklisted)
        assertEquals(0, fakeDao.insertedTransactions.size)
        assertEquals(false, fakeDao.lastUpdatedIsParsed)
        assertEquals(RawNotificationEntity.REASON_BLACKLISTED, fakeDao.lastUpdatedReason)
    }

    @Test
    fun `custom exclusion keyword logs exact matched keyword reason`() = runTest {
        val fakeDao = FakeTransactionDao()
        val repo = TransactionRepository(fakeDao)

        val result = BookkeepingNotificationService.processNotification(
            repository = repo,
            packageName = "hk.com.hsbc.hsbchkmobilebanking",
            appName = "HSBC HK",
            title = "積分獎賞",
            text = "您已使用積分消費 HK$50.00",
            customExclusionKeywords = listOf("積分")
        )

        assertTrue(result is NotificationProcessResult.NotParsed)
        assertEquals(0, fakeDao.insertedTransactions.size)
        assertEquals("命中自訂過濾字：積分", fakeDao.lastUpdatedReason)
    }

    private class FakeTransactionDao : TransactionDao {
        var lastRawPruneCutoffMs: Long? = null
        var lastTxPruneCutoffMs: Long? = null
        var transactionsDeleted: Boolean = false
        var lastUpdatedIsParsed: Boolean? = null
        var lastUpdatedReason: String? = null
        val insertedTransactions = mutableListOf<TransactionEntity>()

        override fun observeTransactionsBetween(startMs: Long, endMs: Long): Flow<List<TransactionEntity>> = flowOf(emptyList())
        override fun observeAllTransactions(): Flow<List<TransactionEntity>> = flowOf(emptyList())
        override suspend fun getAllTransactionsOnce(): List<TransactionEntity> = emptyList()
        override suspend fun getTransactionById(id: Long): TransactionEntity? = null
        override suspend fun getRecentAutoTransactionsSince(sinceMs: Long): List<TransactionEntity> = emptyList()
        override suspend fun findByRawHashSince(hash: String, sinceMs: Long): TransactionEntity? = null
        override suspend fun insertTransaction(transaction: TransactionEntity): Long {
            insertedTransactions.add(transaction)
            return insertedTransactions.size.toLong()
        }
        override suspend fun updateTransaction(transaction: TransactionEntity) = Unit
        override suspend fun deleteTransaction(transaction: TransactionEntity) {
            transactionsDeleted = true
        }
        override suspend fun deleteTransactionsOlderThan(cutoffMs: Long): Int {
            lastTxPruneCutoffMs = cutoffMs
            return 5
        }
        override suspend fun deleteAllTransactions() {
            transactionsDeleted = true
        }
        override fun observeRawNotifications(limit: Int): Flow<List<RawNotificationEntity>> = flowOf(emptyList())
        override suspend fun insertRawNotification(rawNotification: RawNotificationEntity): Long = 1L
        override suspend fun updateRawNotificationStatus(id: Long, isParsed: Boolean, statusReason: String) {
            lastUpdatedIsParsed = isParsed
            lastUpdatedReason = statusReason
        }
        override suspend fun deleteRawNotificationById(id: Long) = Unit
        override suspend fun deleteRawNotificationsOlderThan(cutoffMs: Long): Int {
            lastRawPruneCutoffMs = cutoffMs
            return 3
        }
        override suspend fun deleteAllRawNotifications() = Unit
    }
}
