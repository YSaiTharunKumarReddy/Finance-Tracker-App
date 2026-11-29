package com.upitracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.upitracker.app.ui.theme.creditColor
import com.upitracker.parser.Direction
import java.util.Calendar

@Composable
fun SummaryScreen(vm: FinanceViewModel) {
    val transactions by vm.transactions.collectAsState()
    val now = Calendar.getInstance()
    // Months counted from year 0 so prev/next is simple arithmetic.
    var monthIndex by rememberSaveable { mutableIntStateOf(now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH)) }
    val year = monthIndex / 12
    val month = monthIndex % 12

    val monthTx = transactions.filter { t ->
        val c = Calendar.getInstance().apply { timeInMillis = t.timestamp }
        c.get(Calendar.YEAR) == year && c.get(Calendar.MONTH) == month
    }
    val income = monthTx.filter { it.direction == Direction.CREDIT.name }.sumOf { it.amountPaise }
    val spent = monthTx.filter { it.direction == Direction.DEBIT.name }
    val spentTotal = spent.sumOf { it.amountPaise }
    val byCategory = spent.groupBy { it.category }
        .mapValues { (_, list) -> list.sumOf { it.amountPaise } to list.size }
        .entries.sortedByDescending { it.value.first }
    val topPayees = spent.groupBy { it.counterparty ?: "Unknown" }
        .mapValues { (_, list) -> list.sumOf { it.amountPaise } }
        .entries.sortedByDescending { it.value }.take(5)

    ScreenScaffold(title = "Monthly summary") { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { monthIndex-- }) { Text("‹ Prev") }
                    Text(Format.month(year, month), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    TextButton(onClick = { monthIndex++ }) { Text("Next ›") }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        SummaryLine("Money in", Format.money(income), creditColor())
                        SummaryLine("Money out", Format.money(spentTotal), MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(4.dp))
                        SummaryLine("Net", (if (income >= spentTotal) "+ " else "− ") + Format.money(kotlin.math.abs(income - spentTotal)), MaterialTheme.colorScheme.onSurface)
                        Text("${monthTx.size} transactions", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (byCategory.isNotEmpty()) {
                item { Text("Spending by category", style = MaterialTheme.typography.titleMedium) }
                items(byCategory, key = { it.key }) { (category, value) ->
                    val (amount, count) = value
                    val fraction = if (spentTotal == 0L) 0f else amount.toFloat() / spentTotal
                    Column {
                        Row(Modifier.fillMaxWidth()) {
                            Text("$category ($count)", modifier = Modifier.weight(1f))
                            Text(Format.money(amount), fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            if (topPayees.isNotEmpty()) {
                item { Text("Top payees", style = MaterialTheme.typography.titleMedium) }
                items(topPayees, key = { "p-" + it.key }) { (payee, amount) ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(payee, modifier = Modifier.weight(1f))
                        Text(Format.money(amount))
                    }
                }
            }
            if (monthTx.isEmpty()) item { Text("No transactions in this month.") }
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f))
        Text(value, color = color, fontWeight = FontWeight.SemiBold)
    }
}
