package com.upitracker.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DuplicateMatcherTest {
    private val t0 = 1_700_000_000_000L
    private val minute = 60_000L

    private fun cand(id: Long, amount: Long = 25000, ts: Long = t0, sms: Boolean = false, notif: Boolean = false, ref: String? = null) =
        DuplicateMatcher.Candidate(id, amount, Direction.DEBIT, ts, sms, notif, ref)

    private fun parsed(amount: Long = 25000, ref: String? = null) = ParsedTransaction(amount, Direction.DEBIT, reference = ref)

    @Test fun smsMergesIntoNotificationOfSamePayment() {
        val match = DuplicateMatcher.findMatch(parsed(), SourceType.SMS, t0 + 2 * minute, listOf(cand(1, notif = true)))
        assertEquals(1L, match?.id)
    }

    @Test fun twoSmsForTwoPaymentsStaySeparate() {
        assertNull(DuplicateMatcher.findMatch(parsed(), SourceType.SMS, t0 + minute, listOf(cand(1, sms = true))))
    }

    @Test fun outsideWindowIsNotMerged() {
        assertNull(DuplicateMatcher.findMatch(parsed(), SourceType.SMS, t0 + 20 * minute, listOf(cand(1, notif = true))))
    }

    @Test fun differentAmountIsNotMerged() {
        assertNull(DuplicateMatcher.findMatch(parsed(amount = 25100), SourceType.SMS, t0, listOf(cand(1, notif = true))))
    }

    @Test fun sameReferenceAlwaysMerges() {
        val match = DuplicateMatcher.findMatch(parsed(ref = "432112345678"), SourceType.SMS, t0 + 60 * minute, listOf(cand(7, sms = true, ref = "432112345678")))
        assertEquals(7L, match?.id)
    }

    @Test fun differentReferencesNeverMerge() {
        assertNull(DuplicateMatcher.findMatch(parsed(ref = "111111111111"), SourceType.NOTIFICATION, t0, listOf(cand(1, sms = true, ref = "222222222222"))))
    }

    @Test fun picksClosestInTime() {
        val match = DuplicateMatcher.findMatch(parsed(), SourceType.SMS, t0 + 10 * minute, listOf(cand(1, notif = true), cand(2, ts = t0 + 9 * minute, notif = true)))
        assertEquals(2L, match?.id)
    }
}
