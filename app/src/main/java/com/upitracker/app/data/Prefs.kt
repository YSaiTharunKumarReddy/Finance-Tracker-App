package com.upitracker.app.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var captureNotifications: Boolean
        get() = sp.getBoolean("capture_notifications", true)
        set(value) = sp.edit().putBoolean("capture_notifications", value).apply()

    var captureSms: Boolean
        get() = sp.getBoolean("capture_sms", true)
        set(value) = sp.edit().putBoolean("capture_sms", value).apply()

    /** When a bank SMS reports "Avl Bal", set the account balance to match it. */
    var syncBalanceFromSms: Boolean
        get() = sp.getBoolean("sync_balance_from_sms", true)
        set(value) = sp.edit().putBoolean("sync_balance_from_sms", value).apply()
}
