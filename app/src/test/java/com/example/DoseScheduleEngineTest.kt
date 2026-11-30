package com.example

import com.example.domain.AlertKind
import com.example.domain.DoseScheduleEngine
import com.example.domain.DoseStatus
import com.example.domain.ExpiryState
import com.example.domain.FamilyProfile
import com.example.domain.LocalDay
import com.example.domain.MedicineForm
import com.example.domain.MedicineItem
import com.example.domain.StockState
import com.example.domain.TimeOfDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DoseScheduleEngineTest {

    private val today = LocalDay(2026, 11, 30)

    private fun sampleProfile(id: String = "p1") = FamilyProfile(
        id = id,
        shortName = "Humaira",
        fullName = "Humaira",
        relation = "Me",
        age = 23,
        sex = "Female",
        conditions = "None",
        allergies = "None",
        contactName = "Humaira",
        contactPhone = "01911111111",
        isOwner = true,
        sortOrder = 0,
        createdAtEpochDay = today.minusDays(10).toEpochDay(),
    )

    private fun sampleMedicine(
        times: List<String> = listOf("08:00", "14:00", "20:00"),
        stock: Int = 30,
        total: Int = 30,
        startOffset: Int = 0,
        endOffset: Int? = 4,
        expiryOffset: Int = 90,
    ) = MedicineItem(
        id = "m1",
        profileId = "p1",
        name = "Amoxicillin",
        dose = "500 mg",
        form = MedicineForm.CAPSULE,
        times = times,
        stock = stock,
        total = total,
        expiryDay = today.plusDays(expiryOffset),
        startDay = today.plusDays(startOffset),
        endDay = endOffset?.let { today.plusDays(it) },
        paused = false,
        remindersEnabled = true,
        instructions = "",
    )

    @Test
    fun `end date earlier than start date produces validation error`() {
        val errors = DoseScheduleEngine.validateMedicineInput(
            name = "Paracetamol",
            dose = "500 mg",
            times = listOf("08:00"),
            startDay = today,
            endDay = today.minusDays(1),
            total = 10,
            remaining = 10,
        )
        assertTrue(errors.any { it.contains("end date", ignoreCase = true) })
    }

    @Test
    fun `medicine with 3 times per day for 5 days generates 15 dose slots`() {
        val med = sampleMedicine(
            times = listOf("08:00", "14:00", "20:00"),
            startOffset = 0,
            endOffset = 4,
        )
        val slots = DoseScheduleEngine.generateScheduledSlotsForRange(med, today, today.plusDays(4))
        assertEquals(15, slots.size)
    }

    @Test
    fun `ignoring reminder for more than 60 minutes marks dose missed`() {
        val status = DoseScheduleEngine.computeDoseStatus(
            scheduledTime = "08:00",
            doseDay = today,
            today = today,
            nowTime = TimeOfDay(9, 5),
            loggedStatus = null,
        )
        assertEquals(DoseStatus.MISSED, status)

        val dueStatus = DoseScheduleEngine.computeDoseStatus(
            scheduledTime = "08:00",
            doseDay = today,
            today = today,
            nowTime = TimeOfDay(7, 50),
            loggedStatus = null,
        )
        assertEquals(DoseStatus.DUE, dueStatus)
    }

    @Test
    fun `remaining quantity at 3 days supply triggers low stock alert`() {
        // 3 times/day * 3 days = 9 doses remaining -> 3 days supply
        val med = sampleMedicine(times = listOf("08:00", "14:00", "20:00"), stock = 9, total = 30)
        assertEquals(StockState.LOW, DoseScheduleEngine.computeStockState(med))

        val alerts = DoseScheduleEngine.buildAlerts(listOf(sampleProfile()), listOf(med), today)
        assertTrue(alerts.any { it.kind == AlertKind.STOCK && it.medicine.id == med.id })
    }

    @Test
    fun `expiry within 30 days triggers soon alert and expired stops reminders`() {
        val soonMed = sampleMedicine(expiryOffset = 12)
        assertEquals(ExpiryState.SOON, DoseScheduleEngine.computeExpiryState(soonMed, today))
        assertTrue(DoseScheduleEngine.isActiveOn(soonMed, today))

        val expiredMed = sampleMedicine(expiryOffset = -1)
        assertEquals(ExpiryState.EXPIRED, DoseScheduleEngine.computeExpiryState(expiredMed, today))
        assertFalse(DoseScheduleEngine.isActiveOn(expiredMed, today))
    }
}
