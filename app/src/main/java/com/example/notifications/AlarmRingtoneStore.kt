package com.example.notifications

import android.content.Context

object AlarmRingtoneStore {
    private const val PREFS_NAME = "dosekeeper_alarm_prefs"
    private const val KEY_SELECTED_RINGTONE = "selected_ringtone_id"

    fun getSelected(context: Context): AlarmRingtone {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedId = prefs.getString(KEY_SELECTED_RINGTONE, AlarmRingtone.RINGTONE_1.id)
        return AlarmRingtone.fromId(storedId)
    }

    fun setSelected(context: Context, ringtone: AlarmRingtone) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SELECTED_RINGTONE, ringtone.id).apply()
    }
}
