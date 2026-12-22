package com.example.hkautobook

import com.example.hkautobook.data.local.RawNotificationEntity
import com.example.hkautobook.data.local.TransactionDao
import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.data.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TransactionRepositoryRetentionTest {

    @Test
    fun `pruneOldRawNotifications deletes strictly older than 30 days and never touches transactions`() = runTest {
        val nowMs = 1_766_368_000_000L
        val fakeDao = FakeTransactionDao()
        val repo = TransactionRepository(fakeDao)

        val deletedCount = repo.pruneOldRawNotifications(nowMs = nowMs)

        val expectedCutoff = nowMs - 30L * 24L * 60L * 60L * 1000L
        assertEquals(expectedCutoff, fakeDao.lastPruneCutoffMs)
        assertEquals(3, deletedCount)
        assertFalse(fakeDao.transactionsDeleted)
    }

    private class FakeTransactionDao : TransactionDao {
        var lastPruneCutoffMs: Long? = null
        var transactionsDeleted: Boolean = false

        override fun observeTransactionsBetween(startMs: Long, endMs: Long): Flow<List<TransactionEntity>> = flowOf(emptyList())
        override fun observeAllTransactions(): Flow<List<TransactionEntity>> = flowOf(emptyList())
        override suspend fun getAllTransactionsOnce(): List<TransactionEntity> = emptyList()
        override suspend fun getTransactionById(id: Long): TransactionEntity? = null
        override suspend fun getRecentAutoTransactionsSince(sinceMs: Long): List<TransactionEntity> = emptyList()
        override suspend fun findByRawHashSince(hash: String, sinceMs: Long): TransactionEntity? = null
        override suspend fun insertTransaction(transaction: TransactionEntity): Long = 1L
        override suspend fun updateTransaction(transaction: TransactionEntity) = Unit
        override suspend fun deleteTransaction(transaction: TransactionEntity) {
            transactionsDeleted = true
        }
        override suspend fun deleteAllTransactions() {
            transactionsDeleted = true
        }
        override fun observeRawNotifications(limit: Int): Flow<List<RawNotificationEntity>> = flowOf(emptyList())
        override suspend fun insertRawNotification(rawNotification: RawNotificationEntity): Long = 1L
        override suspend fun updateRawNotificationParsedStatus(id: Long, isParsed: Boolean) = Unit
        override suspend fun deleteRawNotificationById(id: Long) = Unit
        override suspend fun deleteRawNotificationsOlderThan(cutoffMs: Long): Int {
            lastPruneCutoffMs = cutoffMs
            return 3
        }
        override suspend fun deleteAllRawNotifications() = Unit
    }
}
