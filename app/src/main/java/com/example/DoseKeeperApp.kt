package com.example

import android.app.Application
import android.content.Context
import com.example.data.DoseKeeperRepository
import com.example.data.local.AppDatabase
import com.example.notifications.NotificationChannels

class DoseKeeperApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: DoseKeeperRepository by lazy {
        val prefs = getSharedPreferences("dosekeeper_auth", Context.MODE_PRIVATE)
        DoseKeeperRepository(database, filesDir, prefs)
    }

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureCreated(this)
    }
}
