package com.upitracker.parser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Sample texts follow the common public formats of Indian bank SMS and UPI app notifications.
 * Names, numbers and references are made up. Add a case here whenever a real message is mis-parsed.
 */
class TransactionParserTest {

    private fun parse(text: String, sender: String? = null) =
        assertNotNull(TransactionParser.parse(text, sender), "expected a transaction from: $text")

    @Test fun sbiUpiDebitWithoutCurrencySign() {
        val t = parse(
            "Dear UPI user A/C X1234 debited by 250.0 on date 29Nov26 trf to RAMESH KUMAR Refno 432112345678. If not u? call 1800111109. -SBI",
            "VM-SBIUPI",
        )
        assertEquals(25000, t.amountPaise)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("1234", t.accountLast4)
        assertEquals("RAMESH KUMAR", t.counterparty)
        assertEquals("432112345678", t.reference)
        assertEquals("SBI", t.bank)
    }

    @Test fun sbiUpiCredit() {
        val t = parse("Dear SBI UPI User, ur A/cX1234 credited by Rs500 on 29Nov26 by  (Ref no 432112345679)")
        assertEquals(50000, t.amountPaise)
        assertEquals(Direction.CREDIT, t.direction)
        assertEquals("1234", t.accountLast4)
        assertEquals("432112345679", t.reference)
    }

    @Test fun hdfcSentMultiline() {
        val t = parse(
            "Sent Rs.1,250.50\nFrom HDFC Bank A/C *5678\nTo Swiggy\nOn 29/11/26\nRef 432112345670\nNot You?\nCall 18002586161/SMS BLOCK UPI to 7308080808",
            "AD-HDFCBK",
        )
        assertEquals(125050, t.amountPaise)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("5678", t.accountLast4)
        assertEquals("Swiggy", t.counterparty)
        assertEquals("HDFC Bank", t.bank)
        assertEquals("432112345670", t.reference)
    }

    @Test fun hdfcMoneyReceivedWithBalance() {
        val t = parse(
            "Money Received - INR 500.00 in your A/c XX5678 on 29-11-26 from VPA suresh.k@okaxis (UPI Ref No 432112345671). Avl bal: INR 10,500.25",
        )
        assertEquals(50000, t.amountPaise)
        assertEquals(Direction.CREDIT, t.direction)
        assertEquals("suresh.k@okaxis", t.counterparty)
        assertEquals(1050025, t.balanceAfterPaise)
        assertEquals("432112345671", t.reference)
    }

    @Test fun iciciDebitMentionsCreditedPayee() {
        val t = parse("ICICI Bank Acct XX123 debited for Rs 100.00 on 29-Nov-26; Ramesh K credited. UPI:432112345672. Call 18002662 for dispute. SMS BLOCK 123 to 9215676766.")
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals(10000, t.amountPaise)
        assertEquals("123", t.accountLast4)
        assertEquals("Ramesh K", t.counterparty)
        assertEquals("432112345672", t.reference)
    }

    @Test fun iciciCredit() {
        val t = parse("Dear Customer, Acct XX123 is credited with Rs 2000.00 on 29-Nov-26 from Anil Sharma. UPI:432112345673-ICICI Bank.")
        assertEquals(Direction.CREDIT, t.direction)
        assertEquals(200000, t.amountPaise)
        assertEquals("Anil Sharma", t.counterparty)
    }

    @Test fun axisDebitWithUpiPath() {
        val t = parse("INR 349.00 debited\nA/c no. XX4321\n29-11-26, 10:15:12\nUPI/P2M/432112345674/ZOMATO LTD\nNot you? SMS BLOCKUPI Cust ID to 919951860002\nAxis Bank")
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals(34900, t.amountPaise)
        assertEquals("4321", t.accountLast4)
        assertEquals("ZOMATO LTD", t.counterparty)
        assertEquals("Axis Bank", t.bank)
    }

    @Test fun kotakSent() {
        val t = parse("Sent Rs.75.00 from Kotak Bank AC X9876 to chaiwala@ybl on 29-11-26.UPI Ref 432112345675. Not you, kotak.com/fraud")
        assertEquals(7500, t.amountPaise)
        assertEquals("9876", t.accountLast4)
        assertEquals("chaiwala@ybl", t.counterparty)
    }

    @Test fun balanceIsNotMistakenForAmount() {
        val t = parse("Rs.200.00 debited from a/c **1234 on 29-11-26 to VPA shop@paytm (UPI Ref No 432112345676). Avl Bal Rs.4,800.00")
        assertEquals(20000, t.amountPaise)
        assertEquals(480000, t.balanceAfterPaise)
        assertEquals("shop@paytm", t.counterparty)
    }

    @Test fun gpayPaidNotification() {
        val t = parse("₹250 paid to Ramesh Kumar")
        assertEquals(25000, t.amountPaise)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("Ramesh Kumar", t.counterparty)
        assertNull(t.accountLast4)
    }

    @Test fun gpayPaidYouNotification() {
        val t = parse("Suresh Reddy paid you ₹1,000\nTap to view details")
        assertEquals(100000, t.amountPaise)
        assertEquals(Direction.CREDIT, t.direction)
        assertEquals("Suresh Reddy", t.counterparty)
    }

    @Test fun phonePeReceived() {
        val t = parse("Received ₹500 from Anil\nMoney credited to your bank account")
        assertEquals(Direction.CREDIT, t.direction)
        assertEquals("Anil", t.counterparty)
    }

    @Test fun paytmPaid() {
        val t = parse("Paid Rs.60 to Sri Sai Tiffins\nPayment successful")
        assertEquals(6000, t.amountPaise)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("Sri Sai Tiffins", t.counterparty)
    }

    @Test fun ignoresNonTransactions() {
        listOf(
            "123456 is your OTP for UPI transaction of Rs 500. Do not share.",
            "Ramesh has requested ₹200 from you on Google Pay",
            "Your credit card bill of Rs 5,000 is due on 05-Dec",
            "Rs 499 will be debited from your account on 01-Dec for Netflix autopay",
            "Payment of Rs 300 to Swiggy failed. Any amount debited will be refunded",
            "Your UPI transaction of Rs 100 is declined due to incorrect PIN",
            "Get flat ₹100 cashback on your first bill payment!",
            "Avl bal in A/c XX1234 is Rs 10,000.00 as on 29-11-26",
            "Congratulations! You are eligible for a pre-approved loan of Rs 2,00,000",
        ).forEach { assertNull(TransactionParser.parse(it), "should ignore: $it") }
    }

    @Test fun toPaiseHandlesIndianGrouping() {
        assertEquals(12345678, TransactionParser.toPaise("1,23,456.78"))
        assertEquals(5000, TransactionParser.toPaise("50"))
        assertEquals(5050, TransactionParser.toPaise("50.5"))
    }
}
