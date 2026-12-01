package com.upitracker.app.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bank: String? = null,
    /** Last digits of the account number, used to match bank SMS ("A/c XX1234"). */
    val last4: String? = null,
    /**
     * Balance before the first recorded transaction. The current balance is always
     * openingBalance + credits - debits, so editing or deleting a transaction fixes the balance too.
     */
    val openingBalancePaise: Long = 0,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

data class AccountWithBalance(
    @Embedded val account: AccountEntity,
    val balancePaise: Long,
)

@Entity(
    tableName = "transactions",
    indices = [Index("accountId"), Index("timestamp"), Index("reference")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val amountPaise: Long,
    /** "DEBIT" or "CREDIT" (see com.upitracker.parser.Direction). */
    val direction: String,
    val timestamp: Long,
    val counterparty: String? = null,
    val category: String,
    val note: String? = null,
    /** "SMS", "NOTIFICATION" or "MANUAL": where it was first captured. */
    val source: String,
    /** Display name of the UPI app or SMS sender. */
    val sourceApp: String? = null,
    val reference: String? = null,
    /** Original message text(s), kept so the user can check what was parsed. */
    val rawText: String? = null,
    val hasSms: Boolean = false,
    val hasNotification: Boolean = false,
    /** False until the user opens and saves an auto-captured entry. */
    val reviewed: Boolean = true,
)

/** Keys of SMS/notifications already processed, so re-importing never double counts. */
@Entity(tableName = "seen_messages")
data class SeenMessageEntity(
    @PrimaryKey val key: String,
    val seenAt: Long = System.currentTimeMillis(),
)

/** Category the user chose for a payee; applied to that payee's future transactions. */
@Entity(tableName = "category_rules")
data class CategoryRuleEntity(
    @PrimaryKey val payeeKey: String,
    val category: String,
)
