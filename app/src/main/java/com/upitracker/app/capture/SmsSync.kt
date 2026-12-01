package com.upitracker.app.capture

import android.content.Context
import android.util.Log
import com.upitracker.app.data.Prefs
import com.upitracker.app.ui.Permissions
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Brings the app up to date with the SMS inbox without the user tapping anything.
 *
 * Runs from several places so a missed trigger is caught by the next one:
 *  - when the app opens or comes back to the foreground,
 *  - when the SMS inbox changes while the notification listener is running (SmsInboxObserver),
 *  - every ~15 minutes in the background (SmsSyncWorker, survives reboots),
 *  - when an SMS broadcast arrives (SmsReceiver).
 *
 * Each scan re-reads a small overlap window; already-seen messages are skipped by the repository,
 * so balances are never counted twice.
 */
object SmsSync {

    private const val TAG = "UpiSmsSync"
    private const val FIRST_SCAN_DAYS = 90L
    private const val OVERLAP_MS = 6L * 60 * 60 * 1000 // re-check the last 6 hours each time

    private val mutex = Mutex()

    suspend fun syncNew(context: Context, reason: String = "app"): SmsCapture.ImportSummary? {
        val app = context.applicationContext
        val prefs = Prefs(app)
        if (!prefs.captureSms || !Permissions.smsGranted(app)) return null
        return mutex.withLock {
            val startedAt = System.currentTimeMillis()
            val last = prefs.lastSmsSyncAt
            val since = if (last == 0L) startedAt - FIRST_SCAN_DAYS * 24 * 60 * 60 * 1000 else last - OVERLAP_MS
            try {
                SmsCapture.importSince(app, since).also {
                    prefs.lastSmsSyncAt = startedAt
                    Log.i(TAG, "Sync ($reason): scanned ${it.scanned}, added ${it.added}, merged ${it.merged}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "SMS sync failed", e)
                null
            }
        }
    }
}
