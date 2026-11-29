package com.upitracker.app.data

import androidx.room.withTransaction
import com.upitracker.parser.Categorizer
import com.upitracker.parser.Direction
import com.upitracker.parser.DuplicateMatcher
import com.upitracker.parser.ParsedTransaction
import com.upitracker.parser.SourceType
import kotlinx.coroutines.flow.Flow

class FinanceRepository(private val db: AppDatabase, private val prefs: Prefs) {

    private val dao = db.dao()

    enum class CaptureResult { INSERTED, MERGED, SKIPPED }

    fun observeAccounts(): Flow<List<AccountWithBalance>> = dao.observeAccounts()
    fun observeTransactions(): Flow<List<TransactionEntity>> = dao.observeTransactions()

    suspend fun getTransaction(id: Long) = dao.getTransaction(id)
    suspend fun getAccount(id: Long) = dao.getAccount(id)

    /**
     * Records a transaction found in an SMS or notification.
     * The same message is never processed twice ([sourceKey]), and an SMS and a notification for the
     * same payment are merged into one transaction (see [DuplicateMatcher]).
     */
    suspend fun recordCaptured(
        parsed: ParsedTransaction,
        source: SourceType,
        sourceApp: String,
        timestamp: Long,
        rawText: String,
        sourceKey: String,
    ): CaptureResult = db.withTransaction {
        if (dao.insertSeen(SeenMessageEntity(sourceKey)) == -1L) return@withTransaction CaptureResult.SKIPPED

        val nearby = dao.capturedBetween(timestamp - DuplicateMatcher.WINDOW_MS, timestamp + DuplicateMatcher.WINDOW_MS)
        val byRef = parsed.reference?.let { dao.findByReference(it) }
        val candidates = (nearby + listOfNotNull(byRef)).distinctBy { it.id }.map {
            DuplicateMatcher.Candidate(
                id = it.id,
                amountPaise = it.amountPaise,
                direction = Direction.valueOf(it.direction),
                timestamp = it.timestamp,
                hasSms = it.hasSms,
                hasNotification = it.hasNotification,
                reference = it.reference,
            )
        }
        val match = DuplicateMatcher.findMatch(parsed, source, timestamp, candidates)

        val saved: TransactionEntity
        val result: CaptureResult
        if (match != null) {
            val existing = dao.getTransaction(match.id)!!
            val smsAccount = if (source == SourceType.SMS) resolveAccount(parsed, createIfMissing = true) else null
            // Notification names ("Ramesh Kumar") read better than SMS VPAs ("ramesh@okaxis").
            val name = if (source == SourceType.NOTIFICATION && parsed.counterparty != null) parsed.counterparty
            else existing.counterparty ?: parsed.counterparty
            saved = existing.copy(
                accountId = smsAccount?.id ?: existing.accountId,
                counterparty = name,
                reference = existing.reference ?: parsed.reference,
                hasSms = existing.hasSms || source == SourceType.SMS,
                hasNotification = existing.hasNotification || source == SourceType.NOTIFICATION,
                category = if (existing.category == Categorizer.UNCATEGORIZED) categoryFor(parsed, rawText) else existing.category,
                rawText = listOfNotNull(existing.rawText, rawText).joinToString("\n———\n"),
                sourceApp = listOfNotNull(existing.sourceApp, sourceApp).distinct().joinToString(" + "),
            )
            dao.updateTransaction(saved)
            result = CaptureResult.MERGED
        } else {
            val account = resolveAccount(parsed, createIfMissing = true)!!
            val entity = TransactionEntity(
                accountId = account.id,
                amountPaise = parsed.amountPaise,
                direction = parsed.direction.name,
                timestamp = timestamp,
                counterparty = parsed.counterparty,
                category = categoryFor(parsed, rawText),
                source = source.name,
                sourceApp = sourceApp,
                reference = parsed.reference,
                rawText = rawText,
                hasSms = source == SourceType.SMS,
                hasNotification = source == SourceType.NOTIFICATION,
                reviewed = false,
            )
            saved = entity.copy(id = dao.insertTransaction(entity))
            result = CaptureResult.INSERTED
        }

        val reported = parsed.balanceAfterPaise
        if (source == SourceType.SMS && reported != null && prefs.syncBalanceFromSms) {
            reconcile(saved.accountId, saved.timestamp, reported)
        }
        result
    }

    /** Make the account's computed balance right after [timestamp] equal what the bank reported. */
    private suspend fun reconcile(accountId: Long, timestamp: Long, reportedPaise: Long) {
        val account = dao.getAccount(accountId) ?: return
        val net = dao.netUpTo(accountId, timestamp)
        dao.updateAccount(account.copy(openingBalancePaise = reportedPaise - net))
    }

    private suspend fun categoryFor(parsed: ParsedTransaction, rawText: String): String {
        Categorizer.payeeKey(parsed.counterparty)?.let { key -> dao.ruleFor(key)?.let { return it } }
        return Categorizer.categorize(parsed.direction, parsed.counterparty, rawText)
    }

    /**
     * Picks the account for a captured transaction:
     *  - SMS with "A/c XX1234": the account with last4 1234. If none exists, the default account claims
     *    those digits when it has none yet; otherwise a new account is created for that bank.
     *  - No account digits (most notifications): the default account.
     */
    private suspend fun resolveAccount(parsed: ParsedTransaction, createIfMissing: Boolean): AccountEntity? {
        val last4 = parsed.accountLast4
        if (last4 != null) {
            dao.findAccountByLast4(last4)?.let { return it }
            if (!createIfMissing) return null
            val default = dao.getDefaultAccount()
            if (default != null && default.last4 == null) {
                val claimed = default.copy(last4 = last4, bank = default.bank ?: parsed.bank)
                dao.updateAccount(claimed)
                return claimed
            }
            val isFirst = dao.accountCount() == 0
            val account = AccountEntity(
                name = "${parsed.bank ?: "Bank"} ••$last4",
                bank = parsed.bank,
                last4 = last4,
                isDefault = isFirst,
            )
            return account.copy(id = dao.insertAccount(account))
        }
        dao.getDefaultAccount()?.let { return it }
        if (!createIfMissing) return null
        val account = AccountEntity(name = "Main account", isDefault = true)
        return account.copy(id = dao.insertAccount(account))
    }

    // ---- Manual edits ----

    suspend fun saveTransaction(transaction: TransactionEntity, rememberCategory: Boolean) = db.withTransaction {
        val reviewed = transaction.copy(reviewed = true)
        if (reviewed.id == 0L) dao.insertTransaction(reviewed) else dao.updateTransaction(reviewed)
        if (rememberCategory) {
            Categorizer.payeeKey(reviewed.counterparty)?.let { dao.upsertRule(CategoryRuleEntity(it, reviewed.category)) }
        }
    }

    suspend fun deleteTransaction(transaction: TransactionEntity) = dao.deleteTransaction(transaction)

    suspend fun markAllReviewed() = dao.markAllReviewed()

    /**
     * Saves an account. [currentBalancePaise] is what the user says the balance is right now;
     * the opening balance is derived from it so existing transactions stay intact.
     */
    suspend fun saveAccount(account: AccountEntity, currentBalancePaise: Long) = db.withTransaction {
        if (account.isDefault) dao.clearDefaultAccount()
        if (account.id == 0L) {
            val makeDefault = account.isDefault || dao.accountCount() == 0
            dao.insertAccount(account.copy(openingBalancePaise = currentBalancePaise, isDefault = makeDefault))
        } else {
            val net = dao.netAll(account.id)
            dao.updateAccount(account.copy(openingBalancePaise = currentBalancePaise - net))
        }
    }

    suspend fun deleteAccount(accountId: Long) = db.withTransaction {
        dao.deleteTransactionsForAccount(accountId)
        dao.deleteAccount(accountId)
    }
}
