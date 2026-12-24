package com.upitracker.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upitracker.app.data.TransactionEntity
import com.upitracker.app.ui.theme.creditColor
import com.upitracker.parser.Direction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private fun monthIndexOf(ts: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = ts }
    return c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH)
}

private fun shortMonth(index: Int): String {
    val cal = Calendar.getInstance().apply { clear(); set(index / 12, index % 12, 1) }
    return SimpleDateFormat("MMM", Locale.getDefault()).format(cal.time)
}

@Composable
fun SummaryScreen(vm: FinanceViewModel) {
    val transactions by vm.transactions.collectAsState()
    val now = Calendar.getInstance()
    val currentIndex = now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH)
    var monthIndex by rememberSaveable { mutableIntStateOf(currentIndex) }

    val byMonth: Map<Int, List<TransactionEntity>> = transactions.groupBy { monthIndexOf(it.timestamp) }
    val monthTx = byMonth[monthIndex].orEmpty()
    val income = monthTx.filter { it.direction == Direction.CREDIT.name }.sumOf { it.amountPaise }
    val spent = monthTx.filter { it.direction == Direction.DEBIT.name }
    val spentTotal = spent.sumOf { it.amountPaise }
    val byCategory = spent.groupBy { it.category }
        .map { (cat, list) -> Triple(cat, list.sumOf { it.amountPaise }, list.size) }
        .sortedByDescending { it.second }
    val slices = byCategory.map { Slice(it.first, it.second, CategoryStyles.of(it.first).color) }
    val topPayees = spent.groupBy { it.counterparty ?: "Unknown" }
        .map { (payee, list) -> Triple(payee, list.sumOf { it.amountPaise }, list.first().category) }
        .sortedByDescending { it.second }.take(5)

    val bars = (monthIndex - 5..monthIndex).map { idx ->
        val list = byMonth[idx].orEmpty()
        BarGroup(
            label = shortMonth(idx),
            income = list.filter { it.direction == Direction.CREDIT.name }.sumOf { it.amountPaise },
            spent = list.filter { it.direction == Direction.DEBIT.name }.sumOf { it.amountPaise },
            highlighted = idx == monthIndex,
        )
    }
    val incomeColor = creditColor()
    val spentColor = MaterialTheme.colorScheme.error
    val haptic = rememberHaptic()
    var forward by remember { mutableStateOf(true) }
    val entrance = rememberAppearTracker()

    ScreenScaffold(title = "Monthly") { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Month switcher
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val prevSource = remember { MutableInteractionSource() }
                    val nextSource = remember { MutableInteractionSource() }
                    FilledTonalIconButton(
                        onClick = { haptic(); forward = false; monthIndex-- },
                        interactionSource = prevSource,
                        modifier = Modifier.pressScale(prevSource, 0.85f),
                    ) { Text("‹", fontSize = 22.sp) }
                    // The month name slides in from the side you moved towards.
                    AnimatedContent(
                        targetState = monthIndex,
                        transitionSpec = {
                            val d = if (forward) 1 else -1
                            (slideInHorizontally(tween(280)) { d * it / 2 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(280)) { -d * it / 2 } + fadeOut(tween(180)))
                        },
                        modifier = Modifier.weight(1f),
                        label = "month",
                    ) { idx ->
                        Text(
                            Format.month(idx / 12, idx % 12),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                    FilledTonalIconButton(
                        onClick = { haptic(); forward = true; monthIndex++ },
                        enabled = monthIndex < currentIndex,
                        interactionSource = nextSource,
                        modifier = Modifier.pressScale(nextSource, 0.85f),
                    ) { Text("›", fontSize = 22.sp) }
                }
            }
            // In / out / net tiles
            item {
                Row(Modifier.appear(entrance, "tiles", 0), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("⬇", "Money in", Format.money(animatedPaise(income)), incomeColor, Modifier.weight(1f))
                    StatTile("⬆", "Money out", Format.money(animatedPaise(spentTotal)), spentColor, Modifier.weight(1f))
                }
            }
            item {
                val net = income - spentTotal
                StatTile(
                    if (net >= 0) "🟢" else "🔴",
                    "Net this month · ${monthTx.size} transactions",
                    (if (net >= 0) "+ " else "− ") + Format.money(animatedPaise(kotlin.math.abs(net))),
                    if (net >= 0) incomeColor else spentColor,
                    Modifier.appear(entrance, "net", 1).fillMaxWidth(),
                )
            }
            // Donut by category
            item {
                Card(Modifier.appear(entrance, "donut", 2).fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Where the money went", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        DonutChart(
                            slices = slices,
                            centerTop = if (slices.isEmpty()) "No spending" else "Spent",
                            centerBottom = Format.money(animatedPaise(spentTotal)),
                            modifier = Modifier.size(200.dp),
                            thickness = 28.dp,
                            animationKey = monthIndex,
                        )
                    }
                }
            }
            // Category rows
            items(byCategory, key = { "c-" + it.first }) { (category, amount, count) ->
                val style = CategoryStyles.of(category)
                val fraction = if (spentTotal == 0L) 0f else amount.toFloat() / spentTotal
                Row(Modifier.appear(entrance, "c-$monthIndex-$category", 3), verticalAlignment = Alignment.CenterVertically) {
                    CategoryAvatar(category, 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Text(category, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Text(Format.money(amount), fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(4.dp))
                        ColorBar(fraction, style.color, Modifier.fillMaxWidth(), animationKey = monthIndex)
                        Text(
                            "${(fraction * 100).toInt()}% · $count ${if (count == 1) "payment" else "payments"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // Six-month trend
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Last 6 months", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            LegendDot(incomeColor, "In")
                            LegendDot(spentColor, "Out")
                        }
                        Spacer(Modifier.height(12.dp))
                        MonthBars(bars, incomeColor, spentColor, Modifier.fillMaxWidth().height(160.dp), animationKey = monthIndex)
                    }
                }
            }
            // Top payees
            if (topPayees.isNotEmpty()) {
                item { Text("Top payees", style = MaterialTheme.typography.titleMedium) }
                items(topPayees, key = { "p-" + it.first }) { (payee, amount, category) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryAvatar(category, 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(payee, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Format.money(amount), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
