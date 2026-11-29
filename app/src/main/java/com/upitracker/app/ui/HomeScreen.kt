package com.upitracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upitracker.app.data.TransactionEntity
import com.upitracker.app.ui.theme.creditColor
import com.upitracker.parser.Direction
import java.util.Calendar

@Composable
fun HomeScreen(
    vm: FinanceViewModel,
    onOpenAccount: (Long) -> Unit,
    onAddTransaction: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTransaction: (Long) -> Unit = {},
    onOpenTransactions: () -> Unit = {},
    onOpenMonthly: () -> Unit = {},
) {
    val accounts by vm.accounts.collectAsState()
    val transactions by vm.transactions.collectAsState()
    val notificationAccess = rememberOnResume { Permissions.notificationAccessGranted(it) }
    val smsAccess = rememberOnResume { Permissions.smsGranted(it) }

    val now = Calendar.getInstance()
    val monthTx = transactions.filter { t ->
        val c = Calendar.getInstance().apply { timeInMillis = t.timestamp }
        c.get(Calendar.YEAR) == now.get(Calendar.YEAR) && c.get(Calendar.MONTH) == now.get(Calendar.MONTH)
    }
    val monthIn = monthTx.filter { it.direction == Direction.CREDIT.name }.sumOf { it.amountPaise }
    val monthSpent = monthTx.filter { it.direction == Direction.DEBIT.name }
    val monthOut = monthSpent.sumOf { it.amountPaise }
    val slices = monthSpent.groupBy { it.category }
        .map { (cat, list) -> Slice(cat, list.sumOf { it.amountPaise }, CategoryStyles.of(cat).color) }
        .sortedByDescending { it.value }
    val toReview = transactions.count { !it.reviewed }
    val accountNames = accounts.associate { it.account.id to it.account.name }

    ScreenScaffold(
        title = "UPI Tracker",
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddTransaction,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ---- Total balance hero ----
            item {
                Box(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF1B5E20), Color(0xFF00897B))))
                        .padding(20.dp),
                ) {
                    Column {
                        Text("Total balance", color = Color.White.copy(alpha = 0.85f))
                        Text(
                            Format.money(accounts.sumOf { it.balancePaise }),
                            color = Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HeroChip("⬇ In", Format.money(monthIn), Modifier.weight(1f))
                            HeroChip("⬆ Out", Format.money(monthOut), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (accounts.isEmpty()) "＋ Set your bank balance" else "✎ Update balance",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable { onOpenAccount(accounts.firstOrNull()?.account?.id ?: 0L) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // ---- Setup banner ----
            if (!notificationAccess || !smsAccess) {
                item {
                    Row(
                        Modifier
                            .padding(horizontal = 16.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                            .clickable(onClick = onOpenSettings)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("⚡", fontSize = 24.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Turn on auto-tracking", fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(if (!smsAccess) "SMS" else null, if (!notificationAccess) "UPI notifications" else null)
                                    .joinToString(" + ") + " access needed",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text("Open setup", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // ---- Accounts carousel ----
            item {
                SectionHeader("Accounts", action = "＋ Add") { onOpenAccount(0L) }
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(accounts, key = { it.account.id }) { item ->
                        AccountCard(
                            name = item.account.name,
                            subtitle = listOfNotNull(item.account.bank, item.account.last4?.let { "•• $it" }).joinToString("  ").ifBlank { null },
                            balancePaise = item.balancePaise,
                            brush = accountGradient(item.account.id),
                            badge = if (item.account.isDefault) "Default" else null,
                            modifier = Modifier.width(260.dp).height(140.dp).clickable { onOpenAccount(item.account.id) },
                        )
                    }
                    item(key = "add") {
                        Box(
                            Modifier
                                .width(if (accounts.isEmpty()) 260.dp else 120.dp)
                                .height(140.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                                .clickable { onOpenAccount(0L) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("＋", fontSize = 32.sp, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    if (accounts.isEmpty()) "Add your first account" else "Add account",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // ---- This month donut ----
            item {
                SectionHeader("This month", action = "Details ›", onAction = onOpenMonthly)
            }
            item {
                Card(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable(onClick = onOpenMonthly)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        DonutChart(
                            slices = slices,
                            centerTop = "Spent",
                            centerBottom = Format.money(monthOut),
                            modifier = Modifier.size(140.dp),
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (slices.isEmpty()) {
                                Text("No spending yet this month", style = MaterialTheme.typography.bodyMedium)
                            }
                            slices.take(5).forEach { s ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(CategoryStyles.of(s.label).emoji)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        s.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---- Recent transactions ----
            item {
                SectionHeader(
                    if (toReview > 0) "Recent · $toReview to check" else "Recent",
                    action = "See all ›",
                    onAction = onOpenTransactions,
                )
            }
            if (transactions.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("🧾", fontSize = 40.sp)
                        Text("Payments will appear here", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            items(transactions.take(6), key = { it.id }) { t ->
                TransactionTile(t, accountNames[t.accountId], onClick = { onOpenTransaction(t.id) })
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun HeroChip(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

/** One transaction as a row with a category badge and a coloured amount. */
@Composable
fun TransactionTile(t: TransactionEntity, accountName: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            CategoryAvatar(t.category, 44.dp)
            if (!t.reviewed) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(12.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.tertiary),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t.counterparty ?: if (t.direction == Direction.CREDIT.name) "Money received" else "Payment",
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(Format.time(t.timestamp), accountName).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        val credit = t.direction == Direction.CREDIT.name
        val color = if (credit) creditColor() else MaterialTheme.colorScheme.error
        Text(
            signedMoney(t.direction, t.amountPaise),
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(color.copy(alpha = 0.1f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
