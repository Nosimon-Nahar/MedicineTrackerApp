package com.example.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import com.example.R

object NotificationChannels {
    const val CHANNEL_DOSE_REMINDERS = "dose_reminders"
    const val CHANNEL_CAREGIVER_ALERTS = "caregiver_alerts"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val alarmAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val doseChannel = NotificationChannel(
            CHANNEL_DOSE_REMINDERS,
            context.getString(R.string.channel_dose_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_dose_desc)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val ringtoneChannels = AlarmRingtone.entries.map { ringtone ->
            val soundUri = Uri.parse("android.resource://${context.packageName}/${ringtone.rawResId}")
            NotificationChannel(
                ringtone.channelId,
                "${context.getString(R.string.channel_dose_name)} (${ringtone.title})",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.channel_dose_desc)
                setSound(soundUri, alarmAudioAttrs)
                enableVibration(true)
                vibrationPattern = if (ringtone.loopOnAlarm) {
                    longArrayOf(0L, 450L, 350L, 450L)
                } else {
                    longArrayOf(0L, 350L)
                }
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        }

        val alertChannel = NotificationChannel(
            CHANNEL_CAREGIVER_ALERTS,
            context.getString(R.string.channel_alert_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_alert_desc)
            enableVibration(true)
        }

        manager.createNotificationChannels(listOf(doseChannel, alertChannel) + ringtoneChannels)
    }
}
