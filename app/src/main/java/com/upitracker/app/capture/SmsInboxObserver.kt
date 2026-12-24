package com.upitracker.app.capture

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Watches the SMS inbox and imports new bank messages within seconds of arrival.
 * This also catches SMS that MIUI doesn't broadcast to apps ("notification SMS").
 */
class SmsInboxObserver(
    private val context: Context,
    private val scope: CoroutineScope,
) : ContentObserver(Handler(Looper.getMainLooper())) {

    private var pending: Job? = null

    override fun onChange(selfChange: Boolean) {
        // Several change events fire per SMS; wait briefly and sync once.
        pending?.cancel()
        pending = scope.launch {
            delay(2_000)
            SmsSync.syncNew(context, "inbox-change")
        }
    }

    fun register() {
        try {
            context.contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, this)
        } catch (e: SecurityException) {
            // SMS permission not granted yet; the next app start will try again.
        }
    }

    fun unregister() {
        context.contentResolver.unregisterContentObserver(this)
    }
}
