package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.DoseKeeperApp
import com.example.MainActivity
import com.example.R
import com.example.data.local.DoseLogEntity
import com.example.domain.DoseScheduleEngine
import com.example.domain.LocalDay
import com.example.domain.TimeOfDay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DoseAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotificationChannels.ensureCreated(context)
        val profileId = intent.getStringExtra(ReminderScheduler.EXTRA_PROFILE_ID) ?: return
        val profileName = intent.getStringExtra(ReminderScheduler.EXTRA_PROFILE_NAME) ?: "Family member"
        val medicineId = intent.getStringExtra(ReminderScheduler.EXTRA_MEDICINE_ID) ?: return
        val medicineName = intent.getStringExtra(ReminderScheduler.EXTRA_MEDICINE_NAME) ?: "Medicine"
        val doseText = intent.getStringExtra(ReminderScheduler.EXTRA_DOSE_TEXT) ?: ""
        val timeStr = intent.getStringExtra(ReminderScheduler.EXTRA_TIME_STR) ?: "08:00"
        val dayEpoch = intent.getLongExtra(ReminderScheduler.EXTRA_DAY_EPOCH, LocalDay.today().toEpochDay())
        val notifId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, 1001)

        val pendingResult = goAsync()
        val app = context.applicationContext as? DoseKeeperApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app != null) {
                    val repo = app.repository
                    val med = repo.getMedicineById(medicineId)
                    val targetDay = LocalDay.fromEpochDay(dayEpoch)
                    val stillValid = med != null &&
                        med.remindersEnabled &&
                        DoseScheduleEngine.isActiveOn(med, targetDay)

                    if (stillValid) {
                        val logId = DoseLogEntity.buildId(dayEpoch, profileId, medicineId, timeStr)
                        val existingStatus = repo.getDoseLogsForDay(targetDay)[logId]

                        if (intent.action == ReminderScheduler.ACTION_MISSED_CHECK) {
                            if (existingStatus == null) {
                                showMissedAlertNotification(
                                    context = context,
                                    notifId = notifId,
                                    profileName = profileName,
                                    medicineName = medicineName,
                                    doseText = doseText,
                                    timeStr = timeStr,
                                )
                            }
                        } else if (existingStatus == null) {
                            val selectedRingtone = AlarmRingtoneStore.getSelected(context)
                            AlarmSoundPlayer.startAlarm(context, selectedRingtone)
                            val alarmPlaying = AlarmSoundPlayer.isAlarmRinging.value
                            showDoseNotification(
                                context = context,
                                notifId = notifId,
                                profileId = profileId,
                                profileName = profileName,
                                medicineId = medicineId,
                                medicineName = medicineName,
                                doseText = doseText,
                                timeStr = timeStr,
                                dayEpoch = dayEpoch,
                                ringtone = selectedRingtone,
                                silenceChannelAudio = alarmPlaying,
                            )
                        }
                    }

                    // Reschedule upcoming reminders for the next day
                    val profiles = repo.getAllProfilesOnce().associate { it.id to it.shortName }
                    val medicines = repo.getAllMedicinesOnce()
                    ReminderScheduler.rescheduleAll(context, medicines, profiles)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun showDoseNotification(
        context: Context,
        notifId: Int,
        profileId: String,
        profileName: String,
        medicineId: String,
        medicineName: String,
        doseText: String,
        timeStr: String,
        dayEpoch: Long,
        ringtone: AlarmRingtone,
        silenceChannelAudio: Boolean,
    ) {
        if (!hasNotificationPermission(context)) return

        val openIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(ReminderScheduler.EXTRA_OPEN_ALARM_POPUP, true)
                putExtra(ReminderScheduler.EXTRA_PROFILE_ID, profileId)
                putExtra(ReminderScheduler.EXTRA_MEDICINE_ID, medicineId)
                putExtra(ReminderScheduler.EXTRA_TIME_STR, timeStr)
                putExtra(ReminderScheduler.EXTRA_DAY_EPOCH, dayEpoch)
                putExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, notifId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val takenPending = buildActionPendingIntent(
            context = context,
            action = DoseActionReceiver.ACTION_MARK_TAKEN,
            requestCode = notifId + 100_000,
            profileId = profileId,
            profileName = profileName,
            medicineId = medicineId,
            medicineName = medicineName,
            timeStr = timeStr,
            dayEpoch = dayEpoch,
            notifId = notifId,
        )

        val skipPending = buildActionPendingIntent(
            context = context,
            action = DoseActionReceiver.ACTION_SKIP_DOSE,
            requestCode = notifId + 200_000,
            profileId = profileId,
            profileName = profileName,
            medicineId = medicineId,
            medicineName = medicineName,
            timeStr = timeStr,
            dayEpoch = dayEpoch,
            notifId = notifId,
        )

        val silencePending = buildActionPendingIntent(
            context = context,
            action = DoseActionReceiver.ACTION_STOP_ALARM,
            requestCode = notifId + 300_000,
            profileId = profileId,
            profileName = profileName,
            medicineId = medicineId,
            medicineName = medicineName,
            timeStr = timeStr,
            dayEpoch = dayEpoch,
            notifId = notifId,
        )

        val formattedTime = TimeOfDay.fromHhMm(timeStr).format12h()
        val soundUri = Uri.parse("android.resource://${context.packageName}/${ringtone.rawResId}")

        val builder = NotificationCompat.Builder(context, ringtone.channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Medicine Alarm: $medicineName ($formattedTime)")
            .setContentText("$profileName · $doseText · Tap to open alarm")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .setDeleteIntent(silencePending)
            .addAction(0, context.getString(R.string.mark_taken), takenPending)
            .addAction(0, context.getString(R.string.skip_dose), skipPending)
            .addAction(0, context.getString(R.string.alarm_silence), silencePending)

        if (silenceChannelAudio) {
            builder.setSilent(true)
        } else {
            builder.setSound(soundUri, AudioManager.STREAM_ALARM)
        }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }

    private fun showMissedAlertNotification(
        context: Context,
        notifId: Int,
        profileName: String,
        medicineName: String,
        doseText: String,
        timeStr: String,
    ) {
        if (!hasNotificationPermission(context)) return

        val openIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val formattedTime = TimeOfDay.fromHhMm(timeStr).format12h()
        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_CAREGIVER_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Caregiver Alert: Missed dose for $profileName")
            .setContentText("$medicineName ($doseText) scheduled at $formattedTime has not been marked taken.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "$profileName’s $medicineName ($doseText) scheduled for $formattedTime is over 60 minutes past due. Check in with them and never double a dose."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    private fun buildActionPendingIntent(
        context: Context,
        action: String,
        requestCode: Int,
        profileId: String,
        profileName: String,
        medicineId: String,
        medicineName: String,
        timeStr: String,
        dayEpoch: Long,
        notifId: Int,
    ): PendingIntent {
        val intent = Intent(context, DoseActionReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderScheduler.EXTRA_PROFILE_ID, profileId)
            putExtra(ReminderScheduler.EXTRA_PROFILE_NAME, profileName)
            putExtra(ReminderScheduler.EXTRA_MEDICINE_ID, medicineId)
            putExtra(ReminderScheduler.EXTRA_MEDICINE_NAME, medicineName)
            putExtra(ReminderScheduler.EXTRA_TIME_STR, timeStr)
            putExtra(ReminderScheduler.EXTRA_DAY_EPOCH, dayEpoch)
            putExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, notifId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
