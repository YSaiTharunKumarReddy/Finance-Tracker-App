package com.upitracker.app.ui

import java.math.BigDecimal
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Format {
    private val inr: NumberFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))

    fun money(paise: Long): String = inr.format(BigDecimal.valueOf(paise, 2))

    /** "1,234.50" -> 123450 paise. Returns null for invalid input. */
    fun parseMoney(input: String): Long? = try {
        val clean = input.replace(",", "").replace("₹", "").trim()
        if (clean.isEmpty()) null else BigDecimal(clean).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
    } catch (e: Exception) {
        null
    }

    fun moneyInput(paise: Long): String = BigDecimal.valueOf(paise, 2).stripTrailingZeros().toPlainString()

    fun date(ts: Long): String = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(ts))
    fun time(ts: Long): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ts))
    fun dateTime(ts: Long): String = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(ts))
    fun month(year: Int, month: Int): String {
        val cal = java.util.Calendar.getInstance().apply { clear(); set(year, month, 1) }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }
}
