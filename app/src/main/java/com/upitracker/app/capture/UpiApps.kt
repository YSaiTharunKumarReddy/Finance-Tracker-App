package com.upitracker.app.capture

/** Payment apps whose notifications are read. Chat apps are left out to avoid false positives. */
object UpiApps {
    val PACKAGES: Map<String, String> = mapOf(
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
        "com.phonepe.app" to "PhonePe",
        "net.one97.paytm" to "Paytm",
        "in.org.npci.upiapp" to "BHIM",
        "com.dreamplug.androidapp" to "CRED",
        "com.mobikwik_new" to "MobiKwik",
        "com.naviapp" to "Navi",
        "money.super.payments" to "super.money",
    )
}
