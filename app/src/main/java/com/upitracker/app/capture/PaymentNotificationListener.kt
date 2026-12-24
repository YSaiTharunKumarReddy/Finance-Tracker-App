package com.upitracker.app.capture

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.upitracker.app.data.Prefs
import com.upitracker.app.data.ServiceLocator
import com.upitracker.parser.SourceType
import com.upitracker.parser.TransactionParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Reads payment notifications posted by UPI apps. Android only delivers notifications to this
 * service after the user turns on "Notification access" for the app in system settings.
 */
class PaymentNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var inboxObserver: SmsInboxObserver? = null

    /**
     * Android keeps this service running while notification access is on, so it is also where the
     * app watches the SMS inbox for new bank messages.
     */
    override fun onListenerConnected() {
        super.onListenerConnected()
        if (inboxObserver == null) {
            inboxObserver = SmsInboxObserver(applicationContext, scope).also { it.register() }
        }
        scope.launch { SmsSync.syncNew(applicationContext, "listener-start") }
        SmsSyncWorker.schedule(applicationContext)
    }

    override fun onListenerDisconnected() {
        inboxObserver?.unregister()
        inboxObserver = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val appName = UpiApps.PACKAGES[sbn.packageName] ?: return
        if (!Prefs(this).captureNotifications) return
        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val body = listOf(title, if (bigText.length > text.length) bigText else text)
            .filter { it.isNotBlank() }
            .joinToString("\n")
        if (body.isBlank()) return

        val parsed = TransactionParser.parse(body) ?: return
        // Apps re-post the same notification when it updates; one key per notification + text + hour.
        val key = "N|${sbn.key}|${body.hashCode()}|${sbn.postTime / 3_600_000}"
        val context = applicationContext
        scope.launch {
            try {
                ServiceLocator.repository(context).recordCaptured(
                    parsed = parsed,
                    source = SourceType.NOTIFICATION,
                    sourceApp = appName,
                    timestamp = sbn.postTime,
                    rawText = body,
                    sourceKey = key,
                )
            } catch (e: Exception) {
                Log.e(TAG, "Could not record notification from $appName", e)
            }
        }
    }

    override fun onDestroy() {
        inboxObserver?.unregister()
        inboxObserver = null
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "UpiNotifListener"
    }
}
