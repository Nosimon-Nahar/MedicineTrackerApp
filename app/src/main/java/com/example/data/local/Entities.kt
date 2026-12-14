package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.DoseStatus
import com.example.domain.FamilyProfile
import com.example.domain.LocalDay
import com.example.domain.MedicineForm
import com.example.domain.MedicineItem

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)],
)
data class UserAccountEntity(
    @PrimaryKey val id: String,
    val email: String,
    val fullName: String,
    val phone: String,
    val passwordHash: String,
    val isVerified: Boolean,
    val isDemo: Boolean,
    val failedAttempts: Int = 0,
    val lockedUntilMillis: Long = 0L,
    val resetCodeHash: String? = null,
    val resetCodePurpose: String? = null,
    val resetCodeExpiresAtMillis: Long = 0L,
    val resetCodeAttempts: Int = 0,
    val createdAtEpochDay: Long,
)

@Entity(
    tableName = "profiles",
    foreignKeys = [
        ForeignKey(
            entity = UserAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["ownerUserId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["ownerUserId"])],
)
data class ProfileEntity(
    @PrimaryKey val id: String,
    val ownerUserId: String,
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
    fun toDomain(): FamilyProfile = FamilyProfile(
        id = id,
        shortName = shortName,
        fullName = fullName,
        relation = relation,
        age = age,
        sex = sex,
        conditions = conditions,
        allergies = allergies,
        contactName = contactName,
        contactPhone = contactPhone,
        isOwner = isOwner,
        sortOrder = sortOrder,
        createdAtEpochDay = createdAtEpochDay,
    )

    companion object {
        fun fromDomain(profile: FamilyProfile, ownerUserId: String): ProfileEntity = ProfileEntity(
            id = profile.id,
            ownerUserId = ownerUserId,
            shortName = profile.shortName,
            fullName = profile.fullName,
            relation = profile.relation,
            age = profile.age,
            sex = profile.sex,
            conditions = profile.conditions,
            allergies = profile.allergies,
            contactName = profile.contactName,
            contactPhone = profile.contactPhone,
            isOwner = profile.isOwner,
            sortOrder = profile.sortOrder,
            createdAtEpochDay = profile.createdAtEpochDay,
        )
    }
}

@Entity(
    tableName = "medicines",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["profileId"])],
)
data class MedicineEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val name: String,
    val dose: String,
    val form: String,
    val timesCsv: String,
    val stock: Int,
    val total: Int,
    val expiryEpochDay: Long,
    val startEpochDay: Long,
    val endEpochDay: Long?,
    val paused: Boolean,
    val remindersEnabled: Boolean,
    val instructions: String,
    val photoPath: String?,
) {
    fun toDomain(): MedicineItem = MedicineItem(
        id = id,
        profileId = profileId,
        name = name,
        dose = dose,
        form = MedicineForm.fromLabel(form),
        times = timesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.sorted(),
        stock = stock,
        total = total,
        expiryDay = LocalDay.fromEpochDay(expiryEpochDay),
        startDay = LocalDay.fromEpochDay(startEpochDay),
        endDay = endEpochDay?.let { LocalDay.fromEpochDay(it) },
        paused = paused,
        remindersEnabled = remindersEnabled,
        instructions = instructions,
        photoPath = photoPath,
    )

    companion object {
        fun fromDomain(med: MedicineItem): MedicineEntity = MedicineEntity(
            id = med.id,
            profileId = med.profileId,
            name = med.name,
            dose = med.dose,
            form = med.form.label,
            timesCsv = med.times.sorted().joinToString(","),
            stock = med.stock,
            total = med.total,
            expiryEpochDay = med.expiryDay.toEpochDay(),
            startEpochDay = med.startDay.toEpochDay(),
            endEpochDay = med.endDay?.toEpochDay(),
            paused = med.paused,
            remindersEnabled = med.remindersEnabled,
            instructions = med.instructions,
            photoPath = med.photoPath,
        )
    }
}

@Entity(
    tableName = "dose_logs",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MedicineEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["profileId"]),
        Index(value = ["medicineId"]),
        Index(value = ["dateEpochDay"]),
    ],
)
data class DoseLogEntity(
    @PrimaryKey val id: String,
    val dateEpochDay: Long,
    val profileId: String,
    val medicineId: String,
    val scheduledTime: String,
    val status: String,
    val updatedAtMillis: Long,
) {
    fun toStatus(): DoseStatus? = DoseStatus.fromStorage(status)

    companion object {
        fun buildId(dateEpochDay: Long, profileId: String, medicineId: String, scheduledTime: String): String =
            "${dateEpochDay}_${profileId}_${medicineId}_${scheduledTime}"
    }
}
