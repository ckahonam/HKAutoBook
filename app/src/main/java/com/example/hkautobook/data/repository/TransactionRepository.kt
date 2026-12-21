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

    suspend fun updateRawNotificationParsedStatus(id: Long, isParsed: Boolean) =
        dao.updateRawNotificationParsedStatus(id, isParsed)

    suspend fun deleteRawNotificationById(id: Long) =
        dao.deleteRawNotificationById(id)

    suspend fun deleteAllRawNotifications() =
        dao.deleteAllRawNotifications()

    suspend fun clearAllData() {
        dao.deleteAllTransactions()
        dao.deleteAllRawNotifications()
    }
}
