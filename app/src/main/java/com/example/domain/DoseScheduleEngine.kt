package com.example.domain

object DoseScheduleEngine {
    const val GRACE_MINUTES = 60
    const val DUE_WINDOW_BEFORE_MINUTES = 15
    const val LOW_STOCK_DOSES = 7
    const val LOW_STOCK_DAYS = 3
    const val EXPIRY_WARN_DAYS = 30

    fun defaultTimesForCount(count: Int): List<String> = when (count.coerceIn(1, 6)) {
        1 -> listOf("08:00")
        2 -> listOf("08:00", "20:00")
        3 -> listOf("08:00", "14:00", "20:00")
        4 -> listOf("07:00", "12:00", "17:00", "22:00")
        5 -> listOf("07:00", "10:00", "13:00", "17:00", "21:00")
        else -> listOf("06:00", "09:00", "12:00", "15:00", "18:00", "21:00")
    }

    fun isExpiredOn(medicine: MedicineItem, day: LocalDay): Boolean =
        medicine.expiryDay < day

    fun isActiveOn(medicine: MedicineItem, day: LocalDay): Boolean {
        if (medicine.paused) return false
        if (isExpiredOn(medicine, day)) return false
        if (medicine.startDay > day) return false
        val end = medicine.endDay
        if (end != null && end < day) return false
        return true
    }

    fun generateScheduledSlotsForRange(
        medicine: MedicineItem,
        rangeStart: LocalDay,
        rangeEnd: LocalDay,
    ): List<Pair<LocalDay, String>> {
        if (rangeEnd < rangeStart) return emptyList()
        val result = mutableListOf<Pair<LocalDay, String>>()
        val totalDays = rangeStart.daysUntil(rangeEnd)
        for (offset in 0..totalDays) {
            val day = rangeStart.plusDays(offset)
            if (isActiveOn(medicine, day)) {
                medicine.times.sorted().forEach { time ->
                    result.add(day to time)
                }
            }
        }
        return result
    }

    fun computeDoseStatus(
        scheduledTime: String,
        doseDay: LocalDay,
        today: LocalDay,
        nowTime: TimeOfDay,
        loggedStatus: DoseStatus?,
    ): DoseStatus {
        if (doseDay < today) {
            return loggedStatus ?: DoseStatus.MISSED
        }
        if (doseDay > today) {
            return DoseStatus.UPCOMING
        }
        if (loggedStatus != null) {
            return loggedStatus
        }
        val schedMin = TimeOfDay.fromHhMm(scheduledTime).toMinutes()
        val nowMin = nowTime.toMinutes()
        return when {
            nowMin > schedMin + GRACE_MINUTES -> DoseStatus.MISSED
            nowMin >= schedMin - DUE_WINDOW_BEFORE_MINUTES -> DoseStatus.DUE
            else -> DoseStatus.UPCOMING
        }
    }

    fun computeStockState(medicine: MedicineItem): StockState {
        if (medicine.stock <= 0) return StockState.OUT
        val dosesPerDay = medicine.times.size.coerceAtLeast(1)
        val daysSupply = medicine.stock / dosesPerDay
        return if (medicine.stock < LOW_STOCK_DOSES || daysSupply <= LOW_STOCK_DAYS) {
            StockState.LOW
        } else {
            StockState.AVAILABLE
        }
    }

    fun computeExpiryState(medicine: MedicineItem, today: LocalDay): ExpiryState {
        val daysLeft = today.daysUntil(medicine.expiryDay)
        return when {
            daysLeft < 0 -> ExpiryState.EXPIRED
            daysLeft <= EXPIRY_WARN_DAYS -> ExpiryState.SOON
            else -> ExpiryState.OK
        }
    }

    fun stockDaysRemaining(medicine: MedicineItem): Int {
        val perDay = medicine.times.size.coerceAtLeast(1)
        return medicine.stock / perDay
    }

    fun buildAlerts(
        profiles: List<FamilyProfile>,
        medicines: List<MedicineItem>,
        today: LocalDay,
    ): List<SafetyAlert> {
        val profileMap = profiles.associateBy { it.id }
        val alerts = mutableListOf<SafetyAlert>()

        for (med in medicines) {
            val profile = profileMap[med.profileId] ?: continue
            val daysUntilExpiry = today.daysUntil(med.expiryDay)
            val expState = computeExpiryState(med, today)
            if (expState == ExpiryState.EXPIRED) {
                alerts.add(
                    SafetyAlert(
                        kind = AlertKind.EXPIRY,
                        isUrgent = true,
                        sortRank = daysUntilExpiry,
                        profile = profile,
                        medicine = med,
                        daysMetric = daysUntilExpiry,
                        title = "Expired medicine · Do not use",
                        detail = "${profile.shortName}’s ${med.name} expired ${-daysUntilExpiry} day(s) ago. Safely dispose of the old pack and arrange a refill.",
                        actionLabel = "Review expiry",
                    )
                )
            } else if (expState == ExpiryState.SOON) {
                alerts.add(
                    SafetyAlert(
                        kind = AlertKind.EXPIRY,
                        isUrgent = false,
                        sortRank = daysUntilExpiry,
                        profile = profile,
                        medicine = med,
                        daysMetric = daysUntilExpiry,
                        title = "A replacement is due soon",
                        detail = "${profile.shortName}’s ${med.name} expires in $daysUntilExpiry day(s) (${med.expiryDay.formatDisplay()}). Plan a fresh supply.",
                        actionLabel = "Plan refill",
                    )
                )
            }

            val stockState = computeStockState(med)
            if (stockState != StockState.AVAILABLE) {
                val daysLeft = stockDaysRemaining(med)
                val isOut = stockState == StockState.OUT
                alerts.add(
                    SafetyAlert(
                        kind = AlertKind.STOCK,
                        isUrgent = isOut,
                        sortRank = med.stock,
                        profile = profile,
                        medicine = med,
                        daysMetric = daysLeft,
                        title = if (isOut) "Out of Stock" else "Low Stock Warning",
                        detail = if (isOut) {
                            "${med.name} · ${profile.shortName} · No doses left. Arrange a refill."
                        } else {
                            "${med.name} · ${profile.shortName} · ${med.stock} left. About $daysLeft day(s) of supply remaining."
                        },
                        actionLabel = "Update quantity",
                    )
                )
            }
        }

        return alerts.sortedWith(compareBy<SafetyAlert> { it.kind.ordinal }.thenBy { it.sortRank })
    }

    fun buildNotifications(
        todayDoses: List<DoseSlot>,
        alerts: List<SafetyAlert>,
        nowTime: TimeOfDay,
    ): List<NotificationItem> {
        val items = mutableListOf<NotificationItem>()
        val nextUp = todayDoses.firstOrNull { it.status == DoseStatus.DUE || it.status == DoseStatus.UPCOMING }
        if (nextUp != null) {
            val mins = TimeOfDay.fromHhMm(nextUp.scheduledTime).toMinutes() - nowTime.toMinutes()
            val whenText = when {
                mins <= 0 -> "Due now"
                mins >= 60 -> "In ${mins / 60} h ${mins % 60} min"
                else -> "In $mins min"
            }
            items.add(
                NotificationItem(
                    id = "next-${nextUp.medicine.id}-${nextUp.scheduledTime}",
                    iconType = NotificationIconType.UPCOMING,
                    title = "${nextUp.medicine.name} is due at ${TimeOfDay.fromHhMm(nextUp.scheduledTime).format12h()}",
                    subtitle = "${nextUp.profile.shortName} · ${nextUp.medicine.dose}",
                    badge = whenText,
                )
            )
        }

        val stockAlert = alerts.firstOrNull { it.kind == AlertKind.STOCK }
        if (stockAlert != null) {
            items.add(
                NotificationItem(
                    id = "stock-${stockAlert.medicine.id}",
                    iconType = NotificationIconType.REFILL,
                    title = "Time to refill ${stockAlert.medicine.name}",
                    subtitle = "${stockAlert.profile.shortName} · Only ${stockAlert.medicine.stock} of ${stockAlert.medicine.total} remaining",
                    badge = "Refill soon",
                )
            )
        }

        val expiredAlert = alerts.firstOrNull { it.kind == AlertKind.EXPIRY && it.isUrgent }
        if (expiredAlert != null) {
            items.add(
                NotificationItem(
                    id = "exp-${expiredAlert.medicine.id}",
                    iconType = NotificationIconType.EXPIRED,
                    title = "${expiredAlert.medicine.name} has expired",
                    subtitle = "${expiredAlert.profile.shortName} · Expired ${expiredAlert.medicine.expiryDay.formatMonthDay()} · Do not use",
                    badge = "Replace it",
                    isUrgent = true,
                )
            )
        }

        val missed = todayDoses.firstOrNull { it.status == DoseStatus.MISSED }
        if (missed != null) {
            items.add(
                NotificationItem(
                    id = "missed-${missed.medicine.id}-${missed.scheduledTime}",
                    iconType = NotificationIconType.MISSED,
                    title = "A dose was missed",
                    subtitle = "${missed.profile.shortName} · ${missed.medicine.name} · Scheduled for ${TimeOfDay.fromHhMm(missed.scheduledTime).format12h()}",
                    badge = "Check in",
                    isUrgent = true,
                )
            )
        }

        return items
    }

    fun timeBucketFor(hhMm: String): TimeBucket {
        val hour = TimeOfDay.fromHhMm(hhMm).hour
        val adjusted = if (hour < 5) hour + 24 else hour
        return TimeBucket.entries.firstOrNull { adjusted in it.startHour until it.endHour }
            ?: TimeBucket.NIGHT
    }

    fun validateMedicineInput(
        name: String,
        dose: String,
        times: List<String>,
        startDay: LocalDay,
        endDay: LocalDay?,
        total: Int,
        remaining: Int,
    ): List<String> {
        val errors = mutableListOf<String>()
        if (name.isBlank()) errors.add("Enter a medicine name.")
        if (dose.isBlank()) errors.add("Enter the dosage.")
        if (total < 1) errors.add("Total quantity must be at least 1.")
        if (remaining < 0) errors.add("Remaining quantity cannot be negative.")
        if (remaining > total) errors.add("Remaining quantity cannot be more than total quantity.")
        if (endDay != null && endDay < startDay) errors.add("The end date must be on or after the start date.")
        if (times.distinct().size < times.size) errors.add("Each reminder needs a different time.")
        return errors
    }
}
