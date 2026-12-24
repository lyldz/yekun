package com.lyldz.yekun.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface YekunDao {

    @Query("SELECT * FROM transactions ORDER BY timestamp_millis DESC")
    fun observeAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE month_key = :monthKey ORDER BY timestamp_millis DESC")
    fun observeTransactionsByMonth(monthKey: String): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT
            month_key,
            SUM(CASE WHEN type = 'INCOME' THEN amount_kurus ELSE 0 END) AS total_income,
            SUM(CASE WHEN type = 'EXPENSE' THEN amount_kurus ELSE 0 END) AS total_expense,
            COUNT(*) AS tx_count
        FROM transactions
        WHERE month_key IN (:monthKeys)
        GROUP BY month_key
        """
    )
    fun observeMonthAggregates(monthKeys: List<String>): Flow<List<MonthAggregateRow>>

    @Query("SELECT * FROM transactions WHERE month_key IN (:monthKeys) ORDER BY timestamp_millis DESC")
    suspend fun getTransactionsForMonths(monthKeys: List<String>): List<TransactionEntity>

    @Query("SELECT * FROM transactions ORDER BY timestamp_millis DESC")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT uuid FROM transactions")
    suspend fun getAllUuids(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(entity: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(entities: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(entity: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()

    @Query("SELECT * FROM tags ORDER BY sort_order ASC, name ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY sort_order ASC, name ASC")
    suspend fun getAllTagsOnce(): List<TagEntity>

    @Query("SELECT COUNT(*) FROM tags")
    suspend fun countTags(): Int

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM tags")
    suspend fun nextTagSortOrder(): Int

    @Query("SELECT * FROM tags WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findTagByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(entity: TagEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTags(entities: List<TagEntity>)

    @Query("UPDATE tags SET name = :newName WHERE id = :tagId")
    suspend fun renameTag(tagId: Long, newName: String)

    @Query("UPDATE transactions SET tag_name = :newName WHERE tag_id = :tagId")
    suspend fun updateTransactionTagNames(tagId: Long, newName: String)

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTagById(tagId: Long)

    @Query("DELETE FROM tags")
    suspend fun clearAllTags()
}
