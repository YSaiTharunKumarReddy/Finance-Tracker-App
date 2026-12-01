package com.upitracker.parser

/** Money moving out of (DEBIT) or into (CREDIT) one of the user's accounts. */
enum class Direction { DEBIT, CREDIT }

/** Where a transaction came from. */
enum class SourceType { SMS, NOTIFICATION, MANUAL }

/**
 * What the parser could pull out of one SMS or notification.
 * Amounts are stored in paise (1 rupee = 100 paise) so we never use floating point for money.
 */
data class ParsedTransaction(
    val amountPaise: Long,
    val direction: Direction,
    val counterparty: String? = null,
    /** Last digits of the bank account, e.g. "1234" from "A/c XX1234". */
    val accountLast4: String? = null,
    val bank: String? = null,
    /** UPI reference / RRN / UTR number, when present. */
    val reference: String? = null,
    /** "Avl Bal" reported by the bank after this transaction, if any. */
    val balanceAfterPaise: Long? = null,
)
