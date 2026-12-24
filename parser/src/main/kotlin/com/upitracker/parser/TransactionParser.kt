package com.upitracker.parser

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Turns the text of a bank SMS or a UPI app notification into a [ParsedTransaction].
 *
 * Returns null for anything that is not a completed money movement: OTPs, payment requests,
 * reminders, failed payments, promotions and balance-only messages.
 *
 * The parser is heuristic. Formats differ by bank and change over time, so the app always lets
 * the user correct an entry, and new formats should be added as test cases in TransactionParserTest.
 */
object TransactionParser {

    private val OPT = setOf(RegexOption.IGNORE_CASE)

    private const val NUM = """([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""

    private val CURRENCY_AMOUNT = Regex("""(?:₹|\brs\.?|\binr)\s*$NUM""", OPT)

    /** SBI and a few others write "debited by 100.0" with no currency sign. */
    private val BARE_AMOUNT = Regex("""\b(?:debited|credited)\s+(?:by|for|with)\s+$NUM""", OPT)

    private val BALANCE = Regex(
        """(?:avl\.?\s*bal(?:ance)?|avail(?:able)?\.?\s*bal(?:ance)?|a/c\s*bal(?:ance)?|\bbal(?:ance)?)\s*(?:is|:|-)?\s*(?:₹|rs\.?|inr)\s*$NUM""",
        OPT,
    )

    private val ACCOUNT = Regex(
        """(?:\ba/c|\bacct\.?|\baccount|\bac\b|\bcard)\s*(?:no\.?|number)?\s*[:\-]?\s*(?:ending\s*(?:with|in)?\s*)?[xX*.]*\s*([0-9]{3,6})\b""",
        OPT,
    )

    private val REFERENCE = Regex(
        """(?:upi\s*ref(?:erence)?\.?\s*(?:no|number)?\.?|\bref(?:erence)?\.?\s*(?:no|number|id)?\.?|\brefno|\butr(?:\s*no)?\.?|\brrn|\bupi)[\s:.#\-/]*([0-9]{10,12})\b""",
        OPT,
    )
    private val TWELVE_DIGITS = Regex("""(?<![0-9])([0-9]{12})(?![0-9])""")

    /**
     * Messages containing these are never recorded. Checked before anything else.
     * "will be debited" style text describes a future event, so it is skipped too.
     */
    private val IGNORE = Regex(
        listOf(
            """\botp\b""", "one[ -]time password", "verification code", """\bcode is\b""",
            """\brequest(?:ed|ing)?\b""", "collect request",
            """\bis due\b""", """\bdue (?:on|date|by)\b""", "minimum amount due", "total amount due",
            "will be (?:debited|credited|deducted|charged)", "to be debited", "scheduled",
            """\bfailed\b""", """\bdeclined\b""", """\bunsuccessful\b""", """\bcould not be\b""", """\bpending\b""",
            "pre-?approved", "credit limit", """\beligible\b""", """\bloan of\b""",
            "mandate (?:created|registered|set ?up|request)", "autopay (?:set ?up|registered|activated)",
        ).joinToString("|"),
        OPT,
    )

    private val CREDIT_WORDS = listOf(
        """\bpaid you\b""", """\bsent you\b""", """\breceived\b""", """\bcredited\b""", """\bdeposited\b""",
        """\brefund(?:ed)?\b""", """\bcashback of\b""", """\badded to\b""",
    ).map { Regex(it, OPT) }

    private val DEBIT_WORDS = listOf(
        """\bdebited\b""", """\bpaid\b""", """\bsent\b""", """\bspent\b""", """\bwithdrawn\b""",
        """\btransferred\b""", """\bpayment of\b""", """\bpurchase\b""", """\bdeducted\b""", """\btxn of\b""",
    ).map { Regex(it, OPT) }

    // Words that end a payee name in "to <name> on 29-11-26 ..." style sentences.
    private const val STOP =
        """(?=\s*[(;\n]|\.\s|\.$|,|\s+(?:on|ref\w*|upi\w*|via|using|from|is|was|at|dated|not|for|avl|bal|txn|thru|through|in)\b|\s*$)"""
    private const val NAME = """([A-Za-z0-9][A-Za-z0-9 .@_&'\-]{1,60}?)"""

    private val PAID_YOU = Regex("""^\s*$NAME\s+(?:has\s+)?(?:paid|sent)\s+you\b""", OPT)
    private val TO_NAME = Regex("""\b(?:to|towards)\s+(?:vpa\s+|upi\s+id\s+)?$NAME$STOP""", OPT)
    private val FROM_NAME = Regex("""\b(?:from|by)\s+(?:vpa\s+|upi\s+id\s+)?$NAME$STOP""", OPT)
    private val ICICI_PAYEE = Regex(""";\s*([^;.\n]{2,60}?)\s+credited\b""", OPT)
    private val UPI_PATH = Regex("""\bupi/(?:p2[ampv]/)?[0-9]{6,}/([^/\n]{2,60})""", OPT)

    private val BAD_NAME = Regex(
        """^(?:rs|inr|your|you|a/?c|ac|acct|account|the|bank|upi|vpa|card|ur|us|me|xx+|\*+)\b|a/c|\baccount\b|\bbank a/?c\b""",
        OPT,
    )

    private val BANKS = linkedMapOf(
        "SBI" to listOf("SBI", "STATE BANK"),
        "HDFC Bank" to listOf("HDFC"),
        "ICICI Bank" to listOf("ICICI"),
        "Axis Bank" to listOf("AXIS"),
        "Kotak" to listOf("KOTAK"),
        "PNB" to listOf("PNB", "PUNJAB NATIONAL"),
        "Bank of Baroda" to listOf("BANK OF BARODA", "BOBTXN", "BOBSMS"),
        "Canara Bank" to listOf("CANARA", "CANBNK"),
        "Union Bank" to listOf("UNION BANK", "UNIONB"),
        "IDFC First" to listOf("IDFC"),
        "Yes Bank" to listOf("YES BANK", "YESBNK"),
        "IndusInd" to listOf("INDUSIND", "INDUSB"),
        "Federal Bank" to listOf("FEDERAL", "FEDBNK"),
        "IDBI" to listOf("IDBI"),
        "Bank of India" to listOf("BANK OF INDIA", "BOIIND"),
        "Indian Bank" to listOf("INDIAN BANK", "INDBNK"),
        "AU Bank" to listOf("AU BANK", "AUBANK"),
        "Paytm Payments Bank" to listOf("PAYTM PAYMENTS BANK", "PAYTMB"),
        "Airtel Payments Bank" to listOf("AIRTEL PAYMENTS BANK", "AIRBNK"),
    )

    /**
     * @param text full SMS body or notification title + text.
     * @param sender SMS sender id (e.g. "VM-SBIUPI"), used only to guess the bank name.
     */
    fun parse(text: String, sender: String? = null): ParsedTransaction? {
        val body = text.replace(' ', ' ').trim()
        if (body.isEmpty() || IGNORE.containsMatchIn(body)) return null

        val direction = detectDirection(body) ?: return null

        val balanceMatch = BALANCE.find(body)
        val amount = findAmount(body, balanceMatch?.range) ?: return null
        if (amount <= 0) return null

        return ParsedTransaction(
            amountPaise = amount,
            direction = direction,
            counterparty = findCounterparty(body, direction),
            accountLast4 = ACCOUNT.find(body)?.groupValues?.get(1)?.takeLast(4),
            bank = detectBank(body, sender),
            reference = REFERENCE.find(body)?.groupValues?.get(1) ?: TWELVE_DIGITS.find(body)?.groupValues?.get(1),
            balanceAfterPaise = balanceMatch?.groupValues?.get(1)?.let(::toPaise),
        )
    }

    /** Earliest direction keyword wins; on a tie the longer phrase wins ("paid you" beats "paid"). */
    internal fun detectDirection(body: String): Direction? {
        data class Hit(val pos: Int, val len: Int, val dir: Direction)
        val hits = CREDIT_WORDS.mapNotNull { r -> r.find(body)?.let { Hit(it.range.first, it.value.length, Direction.CREDIT) } } +
            DEBIT_WORDS.mapNotNull { r -> r.find(body)?.let { Hit(it.range.first, it.value.length, Direction.DEBIT) } }
        return hits.minWithOrNull(compareBy<Hit> { it.pos }.thenByDescending { it.len })?.dir
    }

    private fun findAmount(body: String, balanceRange: IntRange?): Long? {
        val candidates = (CURRENCY_AMOUNT.findAll(body) + BARE_AMOUNT.findAll(body))
            .filter { m -> balanceRange == null || m.range.last < balanceRange.first || m.range.first > balanceRange.last }
            .sortedBy { it.range.first }
        return candidates.firstNotNullOfOrNull { toPaise(it.groupValues[1]) }
    }

    fun toPaise(raw: String): Long? = try {
        BigDecimal(raw.replace(",", "").trimEnd('.'))
            .setScale(2, RoundingMode.HALF_UP)
            .movePointRight(2)
            .longValueExact()
    } catch (e: NumberFormatException) {
        null
    } catch (e: ArithmeticException) {
        null
    }

    private fun findCounterparty(body: String, direction: Direction): String? {
        val patterns = when (direction) {
            Direction.CREDIT -> listOf(PAID_YOU, FROM_NAME)
            Direction.DEBIT -> listOf(ICICI_PAYEE, UPI_PATH, TO_NAME)
        }
        for (pattern in patterns) {
            for (match in pattern.findAll(body)) {
                val name = clean(match.groupValues[1]) ?: continue
                return name
            }
        }
        return null
    }

    private fun clean(raw: String): String? {
        val name = raw.trim().trim('.', ',', '-', ':', ' ').replace(Regex("""\s+"""), " ")
        if (name.length < 2 || name.first().isDigit()) return null
        if (BAD_NAME.containsMatchIn(name)) return null
        if (CURRENCY_AMOUNT.containsMatchIn(name)) return null
        return name
    }

    private fun detectBank(body: String, sender: String?): String? {
        val haystack = ((sender ?: "") + " " + body).uppercase()
        return BANKS.entries.firstOrNull { (_, keys) -> keys.any { haystack.contains(it) } }?.key
    }
}
