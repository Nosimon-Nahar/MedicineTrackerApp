package com.example.notifications

import androidx.annotation.RawRes
import com.example.R

enum class AlarmRingtone(
    val id: String,
    val title: String,
    val subtitle: String,
    @RawRes val rawResId: Int,
    val channelId: String,
    val loopOnAlarm: Boolean = true,
) {
    RINGTONE_1(
        id = "ringtone_1",
        title = "Ringtone 1",
        subtitle = "Warm chime tone",
        rawResId = R.raw.ringtone_1,
        channelId = "dose_alarm_ringtone_1",
        loopOnAlarm = true,
    ),
    RINGTONE_2(
        id = "ringtone_2",
        title = "Ringtone 2",
        subtitle = "Gentle marimba alert",
        rawResId = R.raw.ringtone_2,
        channelId = "dose_alarm_ringtone_2",
        loopOnAlarm = true,
    ),
    RINGTONE_3(
        id = "ringtone_3",
        title = "Ringtone 3",
        subtitle = "Soft bell cadence",
        rawResId = R.raw.ringtone_3,
        channelId = "dose_alarm_ringtone_3",
        loopOnAlarm = true,
    ),
    NOTIFICATION_1(
        id = "notification_1",
        title = "Notification 1",
        subtitle = "Single chime · Rings once",
        rawResId = R.raw.ringtone_4,
        channelId = "dose_alarm_notification_1",
        loopOnAlarm = false,
    );

    companion object {
        fun fromId(id: String?): AlarmRingtone = when (id) {
            "ringtone_4" -> NOTIFICATION_1
            else -> entries.firstOrNull { it.id == id } ?: RINGTONE_1
        }
    }
}
