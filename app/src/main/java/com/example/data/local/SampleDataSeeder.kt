package com.example.data.local

import com.example.domain.DoseScheduleEngine
import com.example.domain.LocalDay
import com.example.domain.MedicineForm
import com.example.domain.MedicineItem
import kotlin.random.Random

object SampleDataSeeder {

    const val DEMO_USER_ID = "demo_user"
    const val DEMO_USER_EMAIL = "demo@dosekeeper.local"

    fun buildDemoUser(today: LocalDay): UserAccountEntity = UserAccountEntity(
        id = DEMO_USER_ID,
        email = DEMO_USER_EMAIL,
        fullName = "Humaira",
        phone = "01911111111",
        passwordHash = PasswordHasher.hashSecret("DemoPass123"),
        isVerified = true,
        isDemo = true,
        createdAtEpochDay = today.minusDays(7).toEpochDay(),
    )

    fun buildSeedData(
        today: LocalDay,
        ownerUserId: String = DEMO_USER_ID,
    ): Triple<List<ProfileEntity>, List<MedicineEntity>, List<DoseLogEntity>> {
        val createdDay = today.minusDays(7).toEpochDay()

        val profiles = listOf(
            ProfileEntity(
                id = "${ownerUserId}_humaira",
                ownerUserId = ownerUserId,
                shortName = "Humaira",
                fullName = "Humaira",
                relation = "Me",
                age = 23,
                sex = "Female",
                conditions = "None reported",
                allergies = "No known medicine allergies",
                contactName = "Humaira · Self",
                contactPhone = "01911111111",
                isOwner = true,
                sortOrder = 0,
                createdAtEpochDay = createdDay,
            ),
            ProfileEntity(
                id = "${ownerUserId}_upama",
                ownerUserId = ownerUserId,
                shortName = "Upama",
                fullName = "Upama",
                relation = "Grandparent",
                age = 68,
                sex = "Female",
                conditions = "Type 2 diabetes, hypertension",
                allergies = "No known medicine allergies",
                contactName = "Upama · Self",
                contactPhone = "01922222222",
                isOwner = false,
                sortOrder = 1,
                createdAtEpochDay = createdDay,
            ),
            ProfileEntity(
                id = "${ownerUserId}_diba",
                ownerUserId = ownerUserId,
                shortName = "Diba",
                fullName = "Diba",
                relation = "Child",
                age = 10,
                sex = "Male",
                conditions = "Seasonal allergies",
                allergies = "No known medicine allergies",
                contactName = "Humaira · Mother",
                contactPhone = "01811111111",
                isOwner = false,
                sortOrder = 2,
                createdAtEpochDay = createdDay,
            ),
        )

        fun med(
            id: String,
            profileId: String,
            name: String,
            dose: String,
            form: MedicineForm,
            times: List<String>,
            stock: Int,
            total: Int,
            expOffset: Int,
            startOffset: Int,
            endOffset: Int? = null,
            instr: String = "",
        ): MedicineEntity = MedicineEntity.fromDomain(
            MedicineItem(
                id = "${ownerUserId}_$id",
                profileId = "${ownerUserId}_$profileId",
                name = name,
                dose = dose,
                form = form,
                times = times,
                stock = stock,
                total = total,
                expiryDay = today.plusDays(expOffset),
                startDay = today.plusDays(startOffset),
                endDay = endOffset?.let { today.plusDays(it) },
                paused = false,
                remindersEnabled = true,
                instructions = instr,
                photoPath = null,
            )
        )

        val medicines = listOf(
            med("m1", "humaira", "Paracetamol", "500 mg", MedicineForm.TABLET, listOf("08:00"), 20, 30, 240, -9, 4),
            med("m2", "humaira", "Vitamin D", "1,000 IU", MedicineForm.CAPSULE, listOf("09:00"), 18, 30, 300, -34, 57, "With breakfast"),
            med("m3", "humaira", "Calcium", "500 mg", MedicineForm.TABLET, listOf("13:00"), 5, 30, 12, -25, 26),
            med("m4", "humaira", "Cetirizine", "10 mg", MedicineForm.TABLET, listOf("21:00"), 12, 30, 140, -19, 10),
            med("m5", "upama", "Metformin", "500 mg", MedicineForm.TABLET, listOf("08:00", "20:00"), 60, 90, 420, -63, null),
            med("m6", "upama", "Losartan", "50 mg", MedicineForm.TABLET, listOf("09:00"), 22, 30, 200, -63, null),
            med("m7", "diba", "Napa", "250 mg / 5 ml", MedicineForm.SYRUP, listOf("07:00"), 60, 100, 540, -3, 2),
        )

        val nowMs = System.currentTimeMillis()
        val logs = mutableListOf<DoseLogEntity>()
        val todayEpoch = today.toEpochDay()
        val initialToday = listOf(
            Triple("${ownerUserId}_humaira", "${ownerUserId}_m1", "08:00"),
            Triple("${ownerUserId}_humaira", "${ownerUserId}_m2", "09:00"),
            Triple("${ownerUserId}_upama", "${ownerUserId}_m5", "08:00"),
            Triple("${ownerUserId}_upama", "${ownerUserId}_m6", "09:00"),
        )
        for ((pId, mId, time) in initialToday) {
            logs.add(
                DoseLogEntity(
                    id = DoseLogEntity.buildId(todayEpoch, pId, mId, time),
                    dateEpochDay = todayEpoch,
                    profileId = pId,
                    medicineId = mId,
                    scheduledTime = time,
                    status = "taken",
                    updatedAtMillis = nowMs,
                )
            )
        }

        val rng = Random(7)
        val domainMeds = medicines.map { it.toDomain() }
        for (back in 1..6) {
            val day = today.minusDays(back)
            val epoch = day.toEpochDay()
            for (m in domainMeds) {
                if (!DoseScheduleEngine.isActiveOn(m, day)) continue
                for (t in m.times) {
                    val roll = rng.nextDouble()
                    val status = when {
                        roll < 0.86 -> "taken"
                        roll < 0.92 -> "skipped"
                        else -> "missed"
                    }
                    logs.add(
                        DoseLogEntity(
                            id = DoseLogEntity.buildId(epoch, m.profileId, m.id, t),
                            dateEpochDay = epoch,
                            profileId = m.profileId,
                            medicineId = m.id,
                            scheduledTime = t,
                            status = status,
                            updatedAtMillis = nowMs,
                        )
                    )
                }
            }
        }

        return Triple(profiles, medicines, logs)
    }
}
