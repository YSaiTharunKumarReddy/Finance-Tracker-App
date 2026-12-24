package com.upitracker.parser

import kotlin.math.abs

/**
 * One UPI payment usually produces both a bank SMS and a payment-app notification.
 * This decides whether a newly captured message is the same payment as an existing transaction.
 */
object DuplicateMatcher {

    const val WINDOW_MS: Long = 15 * 60 * 1000

    data class Candidate(
        val id: Long,
        val amountPaise: Long,
        val direction: Direction,
        val timestamp: Long,
        val hasSms: Boolean,
        val hasNotification: Boolean,
        val reference: String?,
    )

    /**
     * Rules:
     *  1. Same UPI reference number means same payment.
     *  2. Otherwise: same amount and direction, within [WINDOW_MS], and the existing transaction
     *     does not already have a message from this kind of source (so two genuine ₹10 payments
     *     a minute apart, each with its own SMS, stay separate).
     *  3. Two different reference numbers are never merged.
     */
    fun findMatch(
        parsed: ParsedTransaction,
        source: SourceType,
        timestamp: Long,
        candidates: List<Candidate>,
    ): Candidate? {
        if (source == SourceType.MANUAL) return null
        parsed.reference?.let { ref ->
            candidates.firstOrNull { it.reference == ref }?.let { return it }
        }
        return candidates
            .asSequence()
            .filter { it.amountPaise == parsed.amountPaise && it.direction == parsed.direction }
            .filter { abs(it.timestamp - timestamp) <= WINDOW_MS }
            .filter { if (source == SourceType.SMS) !it.hasSms else !it.hasNotification }
            .filter { it.reference == null || parsed.reference == null }
            .minByOrNull { abs(it.timestamp - timestamp) }
    }
}
