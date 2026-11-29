package com.upitracker.app.data

import android.content.Context
import androidx.room.Room

/** Tiny manual dependency container; the app is small enough not to need Hilt. */
object ServiceLocator {
    @Volatile private var database: AppDatabase? = null

    fun database(context: Context): AppDatabase =
        database ?: synchronized(this) {
            database ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "finance.db")
                .build()
                .also { database = it }
        }

    fun repository(context: Context): FinanceRepository =
        FinanceRepository(database(context), Prefs(context))
}
