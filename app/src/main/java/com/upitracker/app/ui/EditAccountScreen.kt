package com.upitracker.app.ui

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.upitracker.app.data.AccountEntity

@Composable
fun EditAccountScreen(vm: FinanceViewModel, id: Long, onDone: () -> Unit) {
    val accounts by vm.accounts.collectAsState()
    var loaded by remember { mutableStateOf(id == 0L) }
    var original by remember { mutableStateOf<AccountEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var bank by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    var balance by remember { mutableStateOf("") }
    var isDefault by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(id) {
        if (id != 0L) {
            vm.loadAccount(id)?.let { a ->
                original = a
                name = a.name
                bank = a.bank.orEmpty()
                last4 = a.last4.orEmpty()
                isDefault = a.isDefault
            }
            loaded = true
        }
    }
    // Fill in the current balance once the balance list has it.
    LaunchedEffect(accounts, original) {
        val current = accounts.firstOrNull { it.account.id == id }
        if (current != null && balance.isEmpty()) balance = Format.moneyInput(current.balancePaise)
    }

    ScreenScaffold(
        title = if (id == 0L) "Add account" else "Edit account",
        onBack = onDone,
        actions = {
            if (original != null) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete account") }
            }
        },
    ) { padding ->
        if (!loaded) return@ScreenScaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(name, { name = it }, label = { Text("Name (e.g. SBI Savings)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(bank, { bank = it }, label = { Text("Bank") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = last4,
                onValueChange = { v -> last4 = v.filter { it.isDigit() }.take(6) },
                label = { Text("Last 4 digits of account number") },
                supportingText = { Text("Used to match bank SMS like \"A/c XX1234\" to this account.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = balance,
                onValueChange = { balance = it },
                label = { Text("Current balance (₹)") },
                supportingText = { Text("Check your bank app and enter today's balance. Future payments adjust it automatically.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Default account for UPI app payments", modifier = Modifier.weight(1f))
                Switch(checked = isDefault, onCheckedChange = { isDefault = it })
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            BouncyButton(
                onClick = {
                    val paise = Format.parseMoney(balance.ifBlank { "0" })
                    when {
                        name.isBlank() -> error = "Give the account a name."
                        paise == null -> error = "Enter the balance as a number."
                        else -> {
                            val base = original ?: AccountEntity(name = name.trim())
                            vm.saveAccount(
                                base.copy(
                                    name = name.trim(),
                                    bank = bank.trim().ifBlank { null },
                                    last4 = last4.ifBlank { null }?.takeLast(4),
                                    isDefault = isDefault,
                                ),
                                currentBalancePaise = paise,
                            )
                            onDone()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this account?") },
            text = { Text("All of its transactions will be deleted too. This can't be undone.") },
            confirmButton = {
                BouncyTextButton(onClick = {
                    vm.deleteAccount(id)
                    confirmDelete = false
                    onDone()
                }) { Text("Delete") }
            },
            dismissButton = { BouncyTextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
