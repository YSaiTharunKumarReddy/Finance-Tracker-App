@file:OptIn(ExperimentalMaterial3Api::class)

package com.upitracker.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.upitracker.app.data.TransactionEntity

@Composable
fun TransactionsScreen(vm: FinanceViewModel, onOpen: (Long) -> Unit, onAdd: () -> Unit) {
    val transactions by vm.transactions.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val accountNames = accounts.associate { it.account.id to it.account.name }
    var onlyReview by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val shown = transactions
        .filter { !onlyReview || !it.reviewed }
        .filter { t ->
            query.isBlank() || listOfNotNull(t.counterparty, t.category, t.note).any { it.contains(query, ignoreCase = true) }
        }
    val grouped = shown.groupBy { Format.date(it.timestamp) }
    val reviewCount = transactions.count { !it.reviewed }

    ScreenScaffold(
        title = "Transactions",
        actions = {
            if (reviewCount > 0) TextButton(onClick = { vm.markAllReviewed() }) { Text("Mark all OK") }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) { Icon(Icons.Filled.Add, contentDescription = "Add transaction") }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            androidx.compose.material3.OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search payee, category or note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !onlyReview, onClick = { onlyReview = false }, label = { Text("All") })
                FilterChip(selected = onlyReview, onClick = { onlyReview = true }, label = { Text("To check ($reviewCount)") })
            }
            if (shown.isEmpty()) {
                Text(
                    if (transactions.isEmpty()) "No transactions yet. Payments appear here once SMS or notification access is on, or add one with +."
                    else "Nothing matches.",
                    modifier = Modifier.padding(16.dp),
                )
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                grouped.forEach { (day, list) ->
                    item(key = "h-$day") {
                        Text(
                            day,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(list, key = { it.id }) { t ->
                        TransactionRow(t, accountNames[t.accountId], onClick = { onOpen(t.id) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionRow(t: TransactionEntity, accountName: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(14.dp)) {
            if (!t.reviewed) {
                Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                t.counterparty ?: if (t.direction == "CREDIT") "Money received" else "Payment",
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                listOfNotNull(t.category, accountName, Format.time(t.timestamp), t.sourceApp).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(signedMoney(t.direction, t.amountPaise), color = amountColor(t.direction), fontWeight = FontWeight.SemiBold)
    }
}
