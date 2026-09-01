package com.example.scheduledsms

import android.app.Application
import android.util.Log
import com.example.scheduledsms.data.db.AppDatabase
import com.example.scheduledsms.data.repository.ScheduledMessageRepository

/**
 * Application class. Provides access to shared singletons.
 *
 * We use a simple manual DI approach (no Hilt/Dagger) to keep
 * the project straightforward and reduce dependencies.
 */
class ScheduledSmsApp : Application() {

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(this)
    }

    val repository: ScheduledMessageRepository by lazy {
        ScheduledMessageRepository(database)
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("ScheduledSmsApp", "Application started")
    }
}
