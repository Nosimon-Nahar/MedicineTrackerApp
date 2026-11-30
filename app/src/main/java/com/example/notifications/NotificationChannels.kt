package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.R

object NotificationChannels {
    const val CHANNEL_DOSE_REMINDERS = "dose_reminders"
    const val CHANNEL_CAREGIVER_ALERTS = "caregiver_alerts"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val doseChannel = NotificationChannel(
            CHANNEL_DOSE_REMINDERS,
            context.getString(R.string.channel_dose_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_dose_desc)
            enableVibration(true)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_CAREGIVER_ALERTS,
            context.getString(R.string.channel_alert_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_alert_desc)
            enableVibration(true)
        }

        manager.createNotificationChannels(listOf(doseChannel, alertChannel))
    }
}
