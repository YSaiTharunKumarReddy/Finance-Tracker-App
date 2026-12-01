package com.upitracker.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(vm: FinanceViewModel) {
    val context = LocalContext.current
    val notificationAccess = rememberOnResume { Permissions.notificationAccessGranted(it) }
    var smsAccess by remember { mutableStateOf(Permissions.smsGranted(context)) }
    val smsResumed = rememberOnResume { Permissions.smsGranted(it) }
    val importing by vm.importing.collectAsState()
    val message by vm.message.collectAsState()

    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        smsAccess = Permissions.smsGranted(context)
    }
    val hasSms = smsAccess || smsResumed

    var captureNotifications by remember { mutableStateOf(vm.prefs.captureNotifications) }
    var captureSms by remember { mutableStateOf(vm.prefs.captureSms) }
    var syncBalance by remember { mutableStateOf(vm.prefs.syncBalanceFromSms) }

    ScreenScaffold(title = "Settings & setup") { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SetupCard(
                title = "💬  Bank SMS",
                done = hasSms,
                body = "Your bank sends an SMS for every UPI payment, with the account number and usually the balance. " +
                    "This is the most reliable source. Messages are read on this phone only. " +
                    "New bank SMS are imported automatically whenever you open the app, and in the background every few minutes.",
            ) {
                if (!hasSms) {
                    BouncyButton(onClick = {
                        smsLauncher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS))
                    }) { Text("Allow SMS") }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BouncyButton(onClick = { vm.importSms(90) }, enabled = !importing) { Text("Re-scan last 90 days") }
                        if (importing) {
                            Spacer(Modifier.padding(start = 12.dp))
                            CircularProgressIndicator()
                        }
                    }
                }
            }
            message?.let {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(it)
                        BouncyOutlinedButton(onClick = { vm.clearMessage() }) { Text("OK") }
                    }
                }
            }
            SetupCard(
                title = "🔔  UPI app notifications",
                done = notificationAccess,
                body = "Reads payment notifications from Google Pay, PhonePe, Paytm, BHIM, CRED and MobiKwik to get payee names. " +
                    "Turn on \"UPI Tracker\" on the next screen.",
            ) {
                BouncyButton(onClick = { Permissions.openNotificationAccess(context) }) {
                    Text(if (notificationAccess) "Notification access settings" else "Turn on notification access")
                }
            }
            if (Permissions.isXiaomi()) {
                SetupCard(
                    title = "🛡️  Keep running on MIUI",
                    done = null,
                    body = "Xiaomi, Redmi and Poco phones block bank SMS and background apps by default. In App info › Other permissions, " +
                        "set \"Notification SMS\" (or \"Read notification SMS\") to Allow, otherwise bank SMS are hidden from the app. " +
                        "Then allow Autostart, and in App info › Battery saver choose \"No restrictions\".",
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BouncyOutlinedButton(onClick = { Permissions.openMiuiAutostart(context) }) { Text("Autostart") }
                        BouncyOutlinedButton(onClick = { Permissions.openAppDetails(context) }) { Text("App info") }
                    }
                }
            }

            Text("Options", style = MaterialTheme.typography.titleMedium)
            ToggleRow("Capture from SMS", captureSms) { captureSms = it; vm.prefs.captureSms = it }
            ToggleRow("Capture from notifications", captureNotifications) { captureNotifications = it; vm.prefs.captureNotifications = it }
            ToggleRow("Set balance from \"Avl Bal\" in bank SMS", syncBalance) { syncBalance = it; vm.prefs.syncBalanceFromSms = it }

            Spacer(Modifier.height(8.dp))
            Text(
                "All data stays in this app on your phone. Nothing is uploaded. Uninstalling the app deletes it.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun SetupCard(title: String, done: Boolean?, body: String, actions: @Composable () -> Unit) {
    Card(Modifier.appear().fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                when (done) {
                    true -> Text("On", color = MaterialTheme.colorScheme.primary)
                    false -> Text("Off", color = MaterialTheme.colorScheme.error)
                    null -> Unit
                }
            }
            Text(body, style = MaterialTheme.typography.bodyMedium)
            actions()
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
