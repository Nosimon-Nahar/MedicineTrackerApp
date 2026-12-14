package com.example.notifications

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.DoseKeeperApp
import com.example.R
import com.example.domain.DoseScheduleEngine
import com.example.domain.DoseStatus
import com.example.domain.LocalDay
import com.example.domain.StockState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DoseActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val notifId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, -1)

        AlarmSoundPlayer.stop()
        if (notifId != -1) {
            NotificationManagerCompat.from(context).cancel(notifId)
        }

        if (action == ACTION_STOP_ALARM) {
            return
        }

        val newStatus = when (action) {
            ACTION_MARK_TAKEN -> DoseStatus.TAKEN
            ACTION_SKIP_DOSE -> DoseStatus.SKIPPED
            else -> return
        }

        val profileId = intent.getStringExtra(ReminderScheduler.EXTRA_PROFILE_ID) ?: return
        val profileName = intent.getStringExtra(ReminderScheduler.EXTRA_PROFILE_NAME) ?: "Family member"
        val medicineId = intent.getStringExtra(ReminderScheduler.EXTRA_MEDICINE_ID) ?: return
        val timeStr = intent.getStringExtra(ReminderScheduler.EXTRA_TIME_STR) ?: return
        val dayEpoch = intent.getLongExtra(ReminderScheduler.EXTRA_DAY_EPOCH, LocalDay.today().toEpochDay())

        val pendingResult = goAsync()
        val app = context.applicationContext as? DoseKeeperApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app != null) {
                    val day = LocalDay.fromEpochDay(dayEpoch)
                    app.repository.setDoseStatus(
                        day = day,
                        profileId = profileId,
                        medicineId = medicineId,
                        scheduledTime = timeStr,
                        newStatus = newStatus,
                    )

                    // Check if marking taken caused low/out of stock
                    val med = app.repository.getMedicineById(medicineId)
                    if (med != null && DoseScheduleEngine.computeStockState(med) != StockState.AVAILABLE) {
                        val canPost = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                            PackageManager.PERMISSION_GRANTED
                        if (canPost) {
                            NotificationChannels.ensureCreated(context)
                            val alertNotif = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_CAREGIVER_ALERTS)
                                .setSmallIcon(R.drawable.ic_launcher_foreground)
                                .setContentTitle("Low Stock Warning: ${med.name}")
                                .setContentText("$profileName · Only ${med.stock} of ${med.total} remaining. Plan a refill.")
                                .setAutoCancel(true)
                                .build()
                            NotificationManagerCompat.from(context)
                                .notify(("lowstock_${med.id}".hashCode() and 0x7FFFFFFF), alertNotif)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_TAKEN = "com.example.dosekeeper.ACTION_MARK_TAKEN"
        const val ACTION_SKIP_DOSE = "com.example.dosekeeper.ACTION_SKIP_DOSE"
        const val ACTION_STOP_ALARM = "com.example.dosekeeper.ACTION_STOP_ALARM"
    }
}
