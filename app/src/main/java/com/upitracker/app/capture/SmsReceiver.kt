package com.upitracker.app.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.upitracker.app.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Picks up new bank SMS as they arrive. Needs the RECEIVE_SMS permission. */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!Prefs(context).captureSms) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // A long SMS arrives as several parts from the same sender.
                messages.groupBy { it.originatingAddress }.forEach { (sender, parts) ->
                    val body = parts.joinToString("") { it.messageBody.orEmpty() }
                    // Use the time the phone received it, which is what the SMS inbox stores too.
                    SmsCapture.process(appContext, sender, body, System.currentTimeMillis())
                }
                // Pick up anything else that arrived while the app wasn't running.
                SmsSync.syncNew(appContext, "sms-broadcast")
            } catch (e: Exception) {
                Log.e("UpiSmsReceiver", "Could not record SMS", e)
            } finally {
                pending.finish()
            }
        }
    }
}
