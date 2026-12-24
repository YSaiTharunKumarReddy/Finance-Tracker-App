package com.upitracker.parser

/** Guesses a spending category from the payee name and message text. The user can override it. */
object Categorizer {

    const val UNCATEGORIZED = "Uncategorized"
    const val INCOME = "Income"

    val DEFAULT_CATEGORIES = listOf(
        "Food & Dining", "Groceries", "Transport", "Shopping", "Bills & Recharge", "Entertainment",
        "Health", "Rent", "Education", "Transfers", "Salary", "Refunds", INCOME, UNCATEGORIZED,
    )

    private val DEBIT_RULES: List<Pair<String, List<String>>> = listOf(
        "Food & Dining" to listOf(
            "swiggy", "zomato", "domino", "pizza", "restaurant", "cafe", "bakery", "kfc", "mcdonald",
            "starbucks", "burger", "biryani", "dhaba", "eatery", "food", "chai", "juice",
        ),
        "Groceries" to listOf(
            "bigbasket", "blinkit", "zepto", "dmart", "grofers", "jiomart", "kirana", "supermarket",
            "instamart", "more retail", "ratnadeep", "vegetable", "fruits", "provision", "general store",
        ),
        "Transport" to listOf(
            "uber", "ola", "rapido", "irctc", "metro", "petrol", "fuel", "hpcl", "bpcl", "iocl",
            "indianoil", "indian oil", "fastag", "redbus", "abhibus", "parking", "tsrtc", "apsrtc",
        ),
        "Shopping" to listOf("amazon", "flipkart", "myntra", "ajio", "meesho", "nykaa", "decathlon", "croma", "reliance digital"),
        "Bills & Recharge" to listOf(
            "jio", "airtel", "vodafone", "vi ", "bsnl", "electricity", "bescom", "tsspdcl", "apspdcl",
            "tgspdcl", "broadband", "fibernet", "act ", "recharge", "dth", "tata play", "tatasky", "gas",
            "water board", "bill", "insurance", "lic",
        ),
        "Entertainment" to listOf("netflix", "hotstar", "spotify", "bookmyshow", "prime video", "youtube", "pvr", "inox", "sonyliv", "zee5"),
        "Health" to listOf("pharmacy", "apollo", "medplus", "hospital", "clinic", "1mg", "pharmeasy", "netmeds", "diagnostic", "medical"),
        "Rent" to listOf("rent", "nobroker", "hostel", "pg "),
        "Education" to listOf("school", "college", "fees", "udemy", "coursera", "university", "tuition"),
    )

    private val CREDIT_RULES: List<Pair<String, List<String>>> = listOf(
        "Salary" to listOf("salary", " sal ", "payroll"),
        "Refunds" to listOf("refund", "cashback", "reversal", "reversed"),
    )

    fun categorize(direction: Direction, counterparty: String?, text: String): String {
        val haystack = " " + listOfNotNull(counterparty, text).joinToString(" ").lowercase() + " "
        val rules = if (direction == Direction.DEBIT) DEBIT_RULES else CREDIT_RULES
        for ((category, keywords) in rules) {
            if (keywords.any { haystack.contains(it) }) return category
        }
        return if (direction == Direction.CREDIT) INCOME else UNCATEGORIZED
    }

    /** Key used to remember a user's category choice for a payee. */
    fun payeeKey(counterparty: String?): String? =
        counterparty?.lowercase()?.replace(Regex("[^a-z0-9@.]"), "")?.takeIf { it.length >= 2 }
}
