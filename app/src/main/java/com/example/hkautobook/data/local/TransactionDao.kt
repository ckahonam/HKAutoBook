package com.example.hkautobook.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    // region Transactions

    @Query(
        """
        SELECT * FROM transactions
        WHERE timestamp >= :startMs AND timestamp < :endMs
        ORDER BY timestamp DESC, id DESC
        """
    )
    fun observeTransactionsBetween(startMs: Long, endMs: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Query(
        """
        SELECT * FROM transactions
        WHERE isAutoCaptured = 1
          AND timestamp >= :sinceMs
        ORDER BY timestamp DESC
        """
    )
    suspend fun getRecentAutoTransactionsSince(sinceMs: Long): List<TransactionEntity>

    @Query(
        """
        SELECT * FROM transactions
        WHERE rawHash = :hash
          AND timestamp >= :sinceMs
        LIMIT 1
        """
    )
    suspend fun findByRawHashSince(hash: String, sinceMs: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE timestamp < :cutoffMs")
    suspend fun deleteTransactionsOlderThan(cutoffMs: Long): Int

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    // endregion

    // region Raw Notifications

    @Query("SELECT * FROM raw_notifications ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRawNotifications(limit: Int = 200): Flow<List<RawNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRawNotification(rawNotification: RawNotificationEntity): Long

    @Query("UPDATE raw_notifications SET isParsed = :isParsed, statusReason = :statusReason WHERE id = :id")
    suspend fun updateRawNotificationStatus(id: Long, isParsed: Boolean, statusReason: String)

    @Query("DELETE FROM raw_notifications WHERE id = :id")
    suspend fun deleteRawNotificationById(id: Long)

    @Query("DELETE FROM raw_notifications WHERE timestamp < :cutoffMs")
    suspend fun deleteRawNotificationsOlderThan(cutoffMs: Long): Int

    @Query("DELETE FROM raw_notifications")
    suspend fun deleteAllRawNotifications()

    // endregion
}
