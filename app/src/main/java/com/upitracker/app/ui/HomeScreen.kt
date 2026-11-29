package com.upitracker.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.upitracker.app.ui.theme.creditColor
import com.upitracker.parser.Direction
import java.util.Calendar

@Composable
fun HomeScreen(
    vm: FinanceViewModel,
    onOpenAccount: (Long) -> Unit,
    onAddTransaction: () -> Unit,
    onOpenSettings: () -> Unit,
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
    val monthOut = monthTx.filter { it.direction == Direction.DEBIT.name }.sumOf { it.amountPaise }
    val toReview = transactions.count { !it.reviewed }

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
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!notificationAccess || !smsAccess) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Finish setup to capture payments automatically", fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            if (!smsAccess) Text("• Allow SMS so bank messages update your balances")
                            if (!notificationAccess) Text("• Turn on notification access for Google Pay, PhonePe, Paytm…")
                            TextButton(onClick = onOpenSettings) { Text("Open setup") }
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Total balance", style = MaterialTheme.typography.labelLarge)
                        Text(
                            Format.money(accounts.sumOf { it.balancePaise }),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("In this month", style = MaterialTheme.typography.labelMedium)
                                Text(Format.money(monthIn), color = creditColor(), fontWeight = FontWeight.SemiBold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Spent this month", style = MaterialTheme.typography.labelMedium)
                                Text(Format.money(monthOut), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        // Most direct route to setting a balance: default account, or a new one.
                        OutlinedButton(onClick = { onOpenAccount(accounts.firstOrNull()?.account?.id ?: 0L) }) {
                            Text(if (accounts.isEmpty()) "Set your bank balance" else "Update balance")
                        }
                        if (toReview > 0) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "$toReview auto-captured ${if (toReview == 1) "entry" else "entries"} to check in Transactions",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Accounts", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onOpenAccount(0L) }) { Text("Add account") }
                }
            }
            if (accounts.isEmpty()) {
                item {
                    Column {
                        Text("No accounts yet. Add your bank account with its current balance, or import bank SMS from Settings and accounts will be created for you.")
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { onOpenAccount(0L) }) { Text("Add your first account") }
                    }
                }
            }
            items(accounts, key = { it.account.id }) { item ->
                Card(Modifier.fillMaxWidth().clickable { onOpenAccount(item.account.id) }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.account.name, fontWeight = FontWeight.SemiBold)
                            val sub = listOfNotNull(
                                item.account.bank,
                                item.account.last4?.let { "A/c ••$it" },
                                if (item.account.isDefault) "Default" else null,
                            ).joinToString(" · ")
                            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Format.money(item.balancePaise), style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { onOpenAccount(item.account.id) }) { Text("Edit balance") }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}
