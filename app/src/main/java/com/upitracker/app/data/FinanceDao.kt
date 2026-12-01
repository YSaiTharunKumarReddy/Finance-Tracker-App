package com.upitracker.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {

    // ---- Accounts ----

    @Query(
        """
        SELECT a.*, a.openingBalancePaise + COALESCE((
            SELECT SUM(CASE WHEN t.direction = 'CREDIT' THEN t.amountPaise ELSE -t.amountPaise END)
            FROM transactions t WHERE t.accountId = a.id
        ), 0) AS balancePaise
        FROM accounts a
        ORDER BY a.isDefault DESC, a.name COLLATE NOCASE
        """
    )
    fun observeAccounts(): Flow<List<AccountWithBalance>>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getAccount(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE last4 = :last4 LIMIT 1")
    suspend fun findAccountByLast4(last4: String): AccountEntity?

    @Query("SELECT * FROM accounts ORDER BY isDefault DESC, id LIMIT 1")
    suspend fun getDefaultAccount(): AccountEntity?

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun accountCount(): Int

    @Query("UPDATE accounts SET isDefault = 0")
    suspend fun clearDefaultAccount()

    @Insert
    suspend fun insertAccount(account: AccountEntity): Long

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteAccount(id: Long)

    // ---- Transactions ----

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransaction(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE timestamp BETWEEN :from AND :to AND source != 'MANUAL'")
    suspend fun capturedBetween(from: Long, to: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE reference = :reference LIMIT 1")
    suspend fun findByReference(reference: String): TransactionEntity?

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN direction = 'CREDIT' THEN amountPaise ELSE -amountPaise END), 0)
        FROM transactions WHERE accountId = :accountId AND timestamp <= :upTo
        """
    )
    suspend fun netUpTo(accountId: Long, upTo: Long): Long

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN direction = 'CREDIT' THEN amountPaise ELSE -amountPaise END), 0)
        FROM transactions WHERE accountId = :accountId
        """
    )
    suspend fun netAll(accountId: Long): Long

    @Insert
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE accountId = :accountId")
    suspend fun deleteTransactionsForAccount(accountId: Long)

    @Query("UPDATE transactions SET reviewed = 1 WHERE reviewed = 0")
    suspend fun markAllReviewed()

    // ---- Dedupe + rules ----

    /** Returns -1 when the key was already present. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeen(seen: SeenMessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: CategoryRuleEntity)

    @Query("SELECT category FROM category_rules WHERE payeeKey = :payeeKey")
    suspend fun ruleFor(payeeKey: String): String?
}
