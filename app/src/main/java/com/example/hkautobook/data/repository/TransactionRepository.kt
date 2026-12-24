package com.example.hkautobook.data.repository

import com.example.hkautobook.data.local.RawNotificationEntity
import com.example.hkautobook.data.local.TransactionDao
import com.example.hkautobook.data.local.TransactionEntity
import kotlinx.coroutines.flow.Flow

class TransactionRepository(
    private val dao: TransactionDao
) {
    fun observeTransactionsBetween(startMs: Long, endMs: Long): Flow<List<TransactionEntity>> =
        dao.observeTransactionsBetween(startMs, endMs)

    fun observeAllTransactions(): Flow<List<TransactionEntity>> =
        dao.observeAllTransactions()

    suspend fun getAllTransactionsOnce(): List<TransactionEntity> =
        dao.getAllTransactionsOnce()

    suspend fun getTransactionById(id: Long): TransactionEntity? =
        dao.getTransactionById(id)

    suspend fun getRecentAutoTransactionsSince(sinceMs: Long): List<TransactionEntity> =
        dao.getRecentAutoTransactionsSince(sinceMs)

    suspend fun findByRawHashSince(hash: String, sinceMs: Long): TransactionEntity? =
        dao.findByRawHashSince(hash, sinceMs)

    suspend fun insertTransaction(transaction: TransactionEntity): Long =
        dao.insertTransaction(transaction)

    suspend fun updateTransaction(transaction: TransactionEntity) =
        dao.updateTransaction(transaction)

    suspend fun deleteTransaction(transaction: TransactionEntity) =
        dao.deleteTransaction(transaction)

    suspend fun deleteAllTransactions() =
        dao.deleteAllTransactions()

    fun observeRawNotifications(limit: Int = 200): Flow<List<RawNotificationEntity>> =
        dao.observeRawNotifications(limit)

    suspend fun insertRawNotification(rawNotification: RawNotificationEntity): Long =
        dao.insertRawNotification(rawNotification)

    suspend fun updateRawNotificationStatus(id: Long, isParsed: Boolean, statusReason: String) =
        dao.updateRawNotificationStatus(id, isParsed, statusReason)

    suspend fun deleteRawNotificationById(id: Long) =
        dao.deleteRawNotificationById(id)

    suspend fun pruneOldRawNotifications(
        nowMs: Long = System.currentTimeMillis(),
        retentionDays: Long = RAW_LOG_RETENTION_DAYS
    ): Int {
        val cutoffMs = nowMs - retentionDays * MILLIS_PER_DAY
        return dao.deleteRawNotificationsOlderThan(cutoffMs)
    }

    suspend fun pruneOldTransactions(
        retentionYears: Int = DEFAULT_TRANSACTION_RETENTION_YEARS,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        if (retentionYears <= 0) return 0
        val cutoffMs = nowMs - retentionYears.toLong() * DAYS_PER_YEAR * MILLIS_PER_DAY
        return dao.deleteTransactionsOlderThan(cutoffMs)
    }

    suspend fun deleteAllRawNotifications() =
        dao.deleteAllRawNotifications()

    suspend fun clearAllData() {
        dao.deleteAllTransactions()
        dao.deleteAllRawNotifications()
    }

    companion object {
        const val RAW_LOG_RETENTION_DAYS = 30L
        const val DAYS_PER_YEAR = 365L
        const val DEFAULT_TRANSACTION_RETENTION_YEARS = 3
        const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
        const val RAW_LOG_RETENTION_MS = RAW_LOG_RETENTION_DAYS * MILLIS_PER_DAY
    }
}
