package com.upitracker.parser

import kotlin.test.Test
import kotlin.test.assertEquals

class CategorizerTest {
    @Test fun knownMerchants() {
        assertEquals("Food & Dining", Categorizer.categorize(Direction.DEBIT, "ZOMATO LTD", ""))
        assertEquals("Transport", Categorizer.categorize(Direction.DEBIT, "Uber India", ""))
        assertEquals("Bills & Recharge", Categorizer.categorize(Direction.DEBIT, "Jio Prepaid", ""))
        assertEquals("Groceries", Categorizer.categorize(Direction.DEBIT, "blinkit", ""))
    }

    @Test fun fallbacks() {
        assertEquals(Categorizer.UNCATEGORIZED, Categorizer.categorize(Direction.DEBIT, "Ramesh Kumar", ""))
        assertEquals(Categorizer.INCOME, Categorizer.categorize(Direction.CREDIT, "Ramesh Kumar", ""))
        assertEquals("Salary", Categorizer.categorize(Direction.CREDIT, "ACME CORP", "NEFT credit SALARY NOV"))
    }
}
