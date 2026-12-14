package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.DoseKeeperApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val pendingResult = goAsync()
        val app = context.applicationContext as? DoseKeeperApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app != null) {
                    app.repository.verifySavedSession()
                    val profiles = app.repository.getAllProfilesOnce().associate { it.id to it.shortName }
                    val medicines = app.repository.getAllMedicinesOnce()
                    if (medicines.isNotEmpty()) {
                        ReminderScheduler.rescheduleAll(context, medicines, profiles)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
