package com.example.domain

import androidx.compose.runtime.Immutable
import java.util.Calendar
import java.util.Locale

@Immutable
data class LocalDay(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..31
) : Comparable<LocalDay> {

    fun toEpochDay(): Long {
        // Howard Hinnant civil-from-days / days-from-civil algorithm
        var y = year.toLong()
        val m = month.toLong()
        val d = day.toLong()
        if (m <= 2L) y -= 1L
        val era = (if (y >= 0L) y else y - 399L) / 400L
        val yoe = y - era * 400L
        val doy = (153L * (m + (if (m > 2L) -3L else 9L)) + 2L) / 5L + d - 1L
        val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
        return era * 146097L + doe - 719468L
    }

    fun plusDays(days: Int): LocalDay = fromEpochDay(toEpochDay() + days.toLong())

    fun minusDays(days: Int): LocalDay = plusDays(-days)

    fun daysUntil(other: LocalDay): Int = (other.toEpochDay() - toEpochDay()).toInt()

    override fun compareTo(other: LocalDay): Int = toEpochDay().compareTo(other.toEpochDay())

    fun dayOfWeekIndex(): Int {
        // 1970-01-01 was Thursday (index 3 if Mon=0..Sun=6)
        val mod = ((toEpochDay() + 3L) % 7L + 7L) % 7L
        return mod.toInt() // 0=Mon .. 6=Sun
    }

    fun dayOfWeekShort(): String = DAYS_SHORT[dayOfWeekIndex()]

    fun dayOfWeekFull(): String = DAYS_FULL[dayOfWeekIndex()]

    fun monthShort(): String = MONTHS_SHORT[(month - 1).coerceIn(0, 11)]

    fun monthFull(): String = MONTHS_FULL[(month - 1).coerceIn(0, 11)]

    fun formatShort(): String = String.format(Locale.US, "%02d %s %02d", day, monthShort(), year % 100)

    fun formatDisplay(): String = String.format(Locale.US, "%02d %s %d", day, monthShort(), year)

    fun formatMonthDay(): String = String.format(Locale.US, "%02d %s", day, monthShort())

    fun formatIso(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun formatFullHeader(): String = "${dayOfWeekFull()}, ${String.format(Locale.US, "%02d", day)} ${monthFull()} $year"

    fun toCalendarMillis(hour: Int = 0, minute: Int = 0): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    companion object {
        private val DAYS_SHORT = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        private val DAYS_FULL = listOf(
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
        )
        private val MONTHS_SHORT = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        private val MONTHS_FULL = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )

        fun today(): LocalDay {
            val cal = Calendar.getInstance()
            return LocalDay(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
            )
        }

        fun fromEpochDay(epochDay: Long): LocalDay {
            val z = epochDay + 719468L
            val era = (if (z >= 0L) z else z - 146096L) / 146097L
            val doe = z - era * 146097L
            val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
            var y = yoe + era * 400L
            val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
            val mp = (5L * doy + 2L) / 153L
            val d = doy - (153L * mp + 2L) / 5L + 1L
            val m = mp + (if (mp < 10L) 3L else -9L)
            if (m <= 2L) y += 1L
            return LocalDay(y.toInt(), m.toInt(), d.toInt())
        }

        fun fromMillis(millis: Long): LocalDay {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return LocalDay(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
            )
        }
    }
}

@Immutable
data class TimeOfDay(
    val hour: Int,
    val minute: Int,
) : Comparable<TimeOfDay> {

    fun toMinutes(): Int = hour * 60 + minute

    fun toHhMm(): String = String.format(Locale.US, "%02d:%02d", hour, minute)

    fun format12h(): String {
        val amPm = if (hour < 12) "AM" else "PM"
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format(Locale.US, "%d:%02d %s", h12, minute, amPm)
    }

    override fun compareTo(other: TimeOfDay): Int = toMinutes().compareTo(other.toMinutes())

    companion object {
        fun now(): TimeOfDay {
            val cal = Calendar.getInstance()
            return TimeOfDay(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        }

        fun fromHhMm(value: String): TimeOfDay {
            val parts = value.trim().split(":")
            val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
            val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            return TimeOfDay(h, m)
        }

        fun fromMinutes(totalMinutes: Int): TimeOfDay {
            val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
            return TimeOfDay(clamped / 60, clamped % 60)
        }
    }
}
