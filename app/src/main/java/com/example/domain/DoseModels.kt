package com.example.domain

import androidx.compose.runtime.Immutable

enum class MedicineForm(val label: String) {
    TABLET("Tablet"),
    CAPSULE("Capsule"),
    SYRUP("Syrup"),
    DROPS("Drops"),
    INJECTION("Injection"),
    CREAM("Cream"),
    OTHER("Other");

    companion object {
        fun fromLabel(value: String): MedicineForm =
            entries.firstOrNull { it.label.equals(value, ignoreCase = true) } ?: OTHER
    }
}

enum class FamilyRelation(val label: String) {
    FATHER("Father"),
    MOTHER("Mother"),
    CHILD("Child"),
    SPOUSE("Spouse"),
    SIBLING("Sibling"),
    GRANDPARENT("Grandparent"),
    OTHER("Other");

    companion object {
        val selectableLabels: List<String> = entries.map { it.label }
    }
}

enum class DoseStatus(val label: String) {
    TAKEN("Taken"),
    SKIPPED("Skipped"),
    MISSED("Missed"),
    DUE("Due now"),
    UPCOMING("Upcoming");

    companion object {
        fun fromStorage(value: String?): DoseStatus? = when (value?.lowercase()) {
            "taken" -> TAKEN
            "skipped" -> SKIPPED
            "missed" -> MISSED
            else -> null
        }
    }

    fun toStorage(): String = name.lowercase()
}

enum class StockState(val label: String) {
    AVAILABLE("Available"),
    LOW("Low Stock"),
    OUT("Out of Stock"),
}

enum class ExpiryState(val label: String) {
    OK("Valid"),
    SOON("Expiring Soon"),
    EXPIRED("Expired"),
}

enum class AlertKind {
    EXPIRY,
    STOCK,
}

enum class TimeBucket(val label: String, val startHour: Int, val endHour: Int) {
    MORNING("Morning", 5, 12),
    AFTERNOON("Afternoon", 12, 17),
    EVENING("Evening", 17, 21),
    NIGHT("Night", 21, 29),
}

@Immutable
data class FamilyProfile(
    val id: String,
    val shortName: String,
    val fullName: String,
    val relation: String,
    val age: Int,
    val sex: String,
    val conditions: String,
    val allergies: String,
    val contactName: String,
    val contactPhone: String,
    val isOwner: Boolean,
    val sortOrder: Int,
    val createdAtEpochDay: Long,
) {
    val initials: String
        get() = fullName.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "?" }

    val displayRelation: String
        get() = if (isOwner) "My Profile" else relation
}

@Immutable
data class MedicineItem(
    val id: String,
    val profileId: String,
    val name: String,
    val dose: String,
    val form: MedicineForm,
    val times: List<String>, // sorted "HH:mm"
    val stock: Int,
    val total: Int,
    val expiryDay: LocalDay,
    val startDay: LocalDay,
    val endDay: LocalDay?,
    val paused: Boolean,
    val remindersEnabled: Boolean,
    val instructions: String,
    val photoPath: String? = null,
) {
    val unitSuffix: String
        get() = if (form == MedicineForm.SYRUP) " ml" else ""
}

@Immutable
data class DoseSlot(
    val profile: FamilyProfile,
    val medicine: MedicineItem,
    val scheduledTime: String,
    val date: LocalDay,
    val status: DoseStatus,
)

@Immutable
data class SafetyAlert(
    val kind: AlertKind,
    val isUrgent: Boolean,
    val sortRank: Int,
    val profile: FamilyProfile,
    val medicine: MedicineItem,
    val daysMetric: Int,
    val title: String,
    val detail: String,
    val actionLabel: String,
)

@Immutable
data class NotificationItem(
    val id: String,
    val iconType: NotificationIconType,
    val title: String,
    val subtitle: String,
    val badge: String,
    val isUrgent: Boolean = false,
)

enum class NotificationIconType {
    UPCOMING,
    REFILL,
    EXPIRED,
    MISSED,
}

@Immutable
data class WeeklyDaySummary(
    val day: LocalDay,
    val dayShort: String,
    val taken: Int,
    val skipped: Int,
    val missed: Int,
    val total: Int,
    val isToday: Boolean,
)

@Immutable
data class HistoryRecord(
    val date: LocalDay,
    val scheduledTime: String,
    val medicineName: String,
    val dose: String,
    val status: DoseStatus,
) {
    fun dateTimeSortKey(): Long = date.toEpochDay() * 1440L + TimeOfDay.fromHhMm(scheduledTime).toMinutes()
}
