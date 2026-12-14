package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.domain.DoseScheduleEngine
import com.example.domain.LocalDay
import com.example.domain.MedicineItem
import com.example.domain.TimeOfDay

object ReminderScheduler {
    const val ACTION_DOSE_REMINDER = "com.example.dosekeeper.ACTION_DOSE_REMINDER"
    const val ACTION_MISSED_CHECK = "com.example.dosekeeper.ACTION_MISSED_CHECK"

    const val EXTRA_PROFILE_ID = "extra_profile_id"
    const val EXTRA_PROFILE_NAME = "extra_profile_name"
    const val EXTRA_MEDICINE_ID = "extra_medicine_id"
    const val EXTRA_MEDICINE_NAME = "extra_medicine_name"
    const val EXTRA_DOSE_TEXT = "extra_dose_text"
    const val EXTRA_TIME_STR = "extra_time_str"
    const val EXTRA_DAY_EPOCH = "extra_day_epoch"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_OPEN_ALARM_POPUP = "extra_open_alarm_popup"

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun rescheduleAll(
        context: Context,
        medicines: List<MedicineItem>,
        profileNames: Map<String, String>,
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val today = LocalDay.today()
        val nowMillis = System.currentTimeMillis()

        for (med in medicines) {
            cancelAlarmsForMedicine(context, med)
            if (!med.remindersEnabled || med.paused || DoseScheduleEngine.isExpiredOn(med, today)) {
                continue
            }

            val profileName = profileNames[med.profileId] ?: "Family member"

            // Schedule next occurrence for each daily time (today if still in future, otherwise tomorrow)
            for (timeStr in med.times) {
                val timeOfDay = TimeOfDay.fromHhMm(timeStr)
                var targetDay = today
                var triggerAt = targetDay.toCalendarMillis(timeOfDay.hour, timeOfDay.minute)
                if (triggerAt <= nowMillis + 5_000L) {
                    targetDay = today.plusDays(1)
                    triggerAt = targetDay.toCalendarMillis(timeOfDay.hour, timeOfDay.minute)
                }
                if (!DoseScheduleEngine.isActiveOn(med, targetDay)) continue

                val notifId = requestCodeFor(med.id, timeStr, isMissedCheck = false)
                val doseIntent = Intent(context, DoseAlarmReceiver::class.java).apply {
                    action = ACTION_DOSE_REMINDER
                    putExtra(EXTRA_PROFILE_ID, med.profileId)
                    putExtra(EXTRA_PROFILE_NAME, profileName)
                    putExtra(EXTRA_MEDICINE_ID, med.id)
                    putExtra(EXTRA_MEDICINE_NAME, med.name)
                    putExtra(EXTRA_DOSE_TEXT, med.dose)
                    putExtra(EXTRA_TIME_STR, timeStr)
                    putExtra(EXTRA_DAY_EPOCH, targetDay.toEpochDay())
                    putExtra(EXTRA_NOTIFICATION_ID, notifId)
                }
                val dosePending = PendingIntent.getBroadcast(
                    context,
                    notifId,
                    doseIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                scheduleAlarm(context, alarmManager, triggerAt, dosePending)

                // Schedule caregiver missed-dose check 61 minutes after scheduled time
                val missedTriggerAt = triggerAt + (DoseScheduleEngine.GRACE_MINUTES + 1) * 60_000L
                val missedReqCode = requestCodeFor(med.id, timeStr, isMissedCheck = true)
                val missedIntent = Intent(context, DoseAlarmReceiver::class.java).apply {
                    action = ACTION_MISSED_CHECK
                    putExtra(EXTRA_PROFILE_ID, med.profileId)
                    putExtra(EXTRA_PROFILE_NAME, profileName)
                    putExtra(EXTRA_MEDICINE_ID, med.id)
                    putExtra(EXTRA_MEDICINE_NAME, med.name)
                    putExtra(EXTRA_DOSE_TEXT, med.dose)
                    putExtra(EXTRA_TIME_STR, timeStr)
                    putExtra(EXTRA_DAY_EPOCH, targetDay.toEpochDay())
                    putExtra(EXTRA_NOTIFICATION_ID, missedReqCode)
                }
                val missedPending = PendingIntent.getBroadcast(
                    context,
                    missedReqCode,
                    missedIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                scheduleAlarm(context, alarmManager, missedTriggerAt, missedPending)
            }
        }
    }

    fun cancelAlarmsForMedicine(context: Context, medicine: MedicineItem) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        for (timeStr in medicine.times) {
            listOf(false, true).forEach { isMissed ->
                val code = requestCodeFor(medicine.id, timeStr, isMissed)
                val intent = Intent(context, DoseAlarmReceiver::class.java).apply {
                    action = if (isMissed) ACTION_MISSED_CHECK else ACTION_DOSE_REMINDER
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    code,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                if (pending != null) {
                    alarmManager.cancel(pending)
                    pending.cancel()
                }
            }
        }
    }

    private fun scheduleAlarm(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
    ) {
        if (canScheduleExactAlarms(context)) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    fun requestCodeFor(medicineId: String, timeStr: String, isMissedCheck: Boolean): Int {
        val raw = "${medicineId}_${timeStr}_${if (isMissedCheck) "missed" else "dose"}".hashCode()
        return raw and 0x7FFFFFFF
    }
}
