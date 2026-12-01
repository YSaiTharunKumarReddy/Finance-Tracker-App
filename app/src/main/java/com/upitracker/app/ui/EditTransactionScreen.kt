package com.upitracker.app.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.upitracker.app.data.TransactionEntity
import com.upitracker.parser.Categorizer
import com.upitracker.parser.Direction
import com.upitracker.parser.SourceType
import java.util.Calendar

@Composable
fun EditTransactionScreen(vm: FinanceViewModel, id: Long, onDone: () -> Unit) {
    val context = LocalContext.current
    val accounts by vm.accounts.collectAsState()

    var loaded by remember { mutableStateOf(id == 0L) }
    var original by remember { mutableStateOf<TransactionEntity?>(null) }
    var amount by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(Direction.DEBIT.name) }
    var accountId by remember { mutableLongStateOf(0L) }
    var category by remember { mutableStateOf(Categorizer.UNCATEGORIZED) }
    var counterparty by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var timestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var rememberCategory by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(id) {
        if (id != 0L) {
            vm.loadTransaction(id)?.let { t ->
                original = t
                amount = Format.moneyInput(t.amountPaise)
                direction = t.direction
                accountId = t.accountId
                category = t.category
                counterparty = t.counterparty.orEmpty()
                note = t.note.orEmpty()
                timestamp = t.timestamp
            }
            loaded = true
        }
    }
    LaunchedEffect(accounts) {
        if (accountId == 0L && id == 0L) accounts.firstOrNull()?.let { accountId = it.account.id }
    }

    ScreenScaffold(
        title = if (id == 0L) "Add transaction" else "Edit transaction",
        onBack = onDone,
        actions = {
            if (original != null) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
            }
        },
    ) { padding ->
        if (!loaded) return@ScreenScaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = direction == Direction.DEBIT.name, onClick = { direction = Direction.DEBIT.name }, label = { Text("Money out") })
                FilterChip(selected = direction == Direction.CREDIT.name, onClick = { direction = Direction.CREDIT.name }, label = { Text("Money in") })
            }
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount (₹)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = counterparty,
                onValueChange = { counterparty = it },
                label = { Text(if (direction == Direction.CREDIT.name) "From" else "Paid to") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (accounts.isEmpty()) {
                Text("Add an account on the Home screen first.", color = MaterialTheme.colorScheme.error)
            } else {
                Picker(
                    label = "Account",
                    selected = accounts.firstOrNull { it.account.id == accountId },
                    options = accounts,
                    optionLabel = { it.account.name },
                    onSelect = { accountId = it.account.id },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Picker(
                label = "Category",
                selected = category,
                options = Categorizer.DEFAULT_CATEGORIES,
                optionLabel = { "${CategoryStyles.of(it).emoji}  $it" },
                onSelect = { category = it },
                modifier = Modifier.fillMaxWidth(),
            )
            if (counterparty.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = rememberCategory, onCheckedChange = { rememberCategory = it })
                    Text("Use this category for future payments to/from this payee")
                }
            }
            BouncyOutlinedButton(onClick = {
                val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
                DatePickerDialog(context, { _, y, m, d ->
                    cal.set(y, m, d)
                    TimePickerDialog(context, { _, h, min ->
                        cal.set(Calendar.HOUR_OF_DAY, h)
                        cal.set(Calendar.MINUTE, min)
                        timestamp = cal.timeInMillis
                    }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
            }, modifier = Modifier.fillMaxWidth()) {
                Text("When: " + Format.dateTime(timestamp))
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note") },
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            BouncyButton(
                onClick = {
                    val paise = Format.parseMoney(amount)
                    when {
                        paise == null || paise <= 0 -> error = "Enter an amount above zero."
                        accountId == 0L -> error = "Choose an account."
                        else -> {
                            val base = original ?: TransactionEntity(
                                accountId = accountId,
                                amountPaise = paise,
                                direction = direction,
                                timestamp = timestamp,
                                category = category,
                                source = SourceType.MANUAL.name,
                                sourceApp = "Manual",
                            )
                            val changedCategory = original == null || original?.category != category
                            vm.saveTransaction(
                                base.copy(
                                    accountId = accountId,
                                    amountPaise = paise,
                                    direction = direction,
                                    timestamp = timestamp,
                                    category = category,
                                    counterparty = counterparty.trim().ifBlank { null },
                                    note = note.trim().ifBlank { null },
                                ),
                                rememberCategory = rememberCategory && changedCategory,
                            )
                            onDone()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (original?.reviewed == false) "Looks right, save" else "Save") }

            original?.let { t ->
                val raw = t.rawText
                if (raw != null) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Captured from ${t.sourceApp ?: t.source}", style = MaterialTheme.typography.labelLarge)
                            t.reference?.let { Text("UPI ref: $it", style = MaterialTheme.typography.bodySmall) }
                            Text(raw, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this transaction?") },
            text = { Text("The account balance will be recalculated without it.") },
            confirmButton = {
                BouncyTextButton(onClick = {
                    original?.let { vm.deleteTransaction(it) }
                    confirmDelete = false
                    onDone()
                }) { Text("Delete") }
            },
            dismissButton = { BouncyTextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
