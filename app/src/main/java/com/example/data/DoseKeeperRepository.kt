package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.DoseLogEntity
import com.example.data.local.MedicineEntity
import com.example.data.local.PasswordHasher
import com.example.data.local.ProfileEntity
import com.example.data.local.SampleDataSeeder
import com.example.data.local.UserAccountEntity
import com.example.domain.DoseStatus
import com.example.domain.FamilyProfile
import com.example.domain.LocalDay
import com.example.domain.MedicineItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.UUID

sealed class AuthOutcome {
    data class SignedIn(val userId: String, val message: String? = null) : AuthOutcome()
    data class NeedsVerification(
        val email: String,
        val offlineCode: String,
        val message: String? = null,
    ) : AuthOutcome()
    data class ResetCodeIssued(
        val email: String,
        val offlineCode: String?,
        val message: String,
    ) : AuthOutcome()
    data class PasswordResetDone(val message: String) : AuthOutcome()
    data class Error(val message: String) : AuthOutcome()
}

@OptIn(ExperimentalCoroutinesApi::class)
class DoseKeeperRepository(
    private val db: AppDatabase,
    private val filesDir: File? = null,
    private val prefs: SharedPreferences? = null,
) {
    private val userDao = db.userDao()
    private val profileDao = db.profileDao()
    private val medicineDao = db.medicineDao()
    private val doseLogDao = db.doseLogDao()

    private val _activeUserIdFlow = MutableStateFlow(prefs?.getString(KEY_ACTIVE_USER_ID, null))
    val activeUserIdFlow: Flow<String?> = _activeUserIdFlow.asStateFlow()

    val currentUserFlow: Flow<UserAccountEntity?> = activeUserIdFlow.flatMapLatest { uid ->
        if (uid == null) flowOf(null) else userDao.observeById(uid)
    }

    val profilesFlow: Flow<List<FamilyProfile>> = activeUserIdFlow.flatMapLatest { uid ->
        if (uid == null) flowOf(emptyList())
        else profileDao.observeForUser(uid).map { list -> list.map { it.toDomain() } }
    }

    val medicinesFlow: Flow<List<MedicineItem>> = activeUserIdFlow.flatMapLatest { uid ->
        if (uid == null) flowOf(emptyList())
        else medicineDao.observeForUser(uid).map { list -> list.map { it.toDomain() } }
    }

    val doseLogsFlow: Flow<Map<String, DoseStatus>> = activeUserIdFlow.flatMapLatest { uid ->
        if (uid == null) flowOf(emptyMap())
        else doseLogDao.observeForUser(uid).map { list ->
            list.mapNotNull { entity ->
                entity.toStatus()?.let { status -> entity.id to status }
            }.toMap()
        }
    }

    fun currentUserId(): String? = _activeUserIdFlow.value

    private fun setActiveUserId(userId: String?) {
        _activeUserIdFlow.value = userId
        prefs?.edit()?.apply {
            if (userId == null) remove(KEY_ACTIVE_USER_ID) else putString(KEY_ACTIVE_USER_ID, userId)
        }?.apply()
    }

    suspend fun verifySavedSession() {
        val uid = _activeUserIdFlow.value ?: return
        if (userDao.findById(uid) == null) {
            setActiveUserId(null)
        }
    }

    suspend fun signUp(
        fullName: String,
        email: String,
        phone: String,
        password: String,
        confirmPassword: String,
    ): AuthOutcome {
        val trimmedName = fullName.trim()
        val cleanedEmail = PasswordHasher.cleanEmail(email)
        if (trimmedName.isEmpty()) {
            return AuthOutcome.Error("Enter your full name.")
        }
        if (!PasswordHasher.isValidEmail(cleanedEmail)) {
            return AuthOutcome.Error("Enter a valid email address.")
        }
        val pwProblems = PasswordHasher.passwordProblems(password, confirmPassword)
        if (pwProblems.isNotEmpty()) {
            return AuthOutcome.Error(pwProblems.first())
        }
        if (userDao.findByEmail(cleanedEmail) != null) {
            return AuthOutcome.Error("An account with this email already exists. Try logging in.")
        }

        val today = LocalDay.today()
        val uid = "u_${UUID.randomUUID().toString().take(10)}"
        val code = PasswordHasher.generateSixDigitCode()
        val expiresAt = System.currentTimeMillis() + CODE_TTL_MILLIS

        val user = UserAccountEntity(
            id = uid,
            email = cleanedEmail,
            fullName = trimmedName,
            phone = phone.trim().ifBlank { "Not added yet" },
            passwordHash = PasswordHasher.hashSecret(password),
            isVerified = false,
            isDemo = false,
            resetCodeHash = PasswordHasher.hashSecret(code),
            resetCodePurpose = PURPOSE_VERIFY,
            resetCodeExpiresAtMillis = expiresAt,
            resetCodeAttempts = 0,
            createdAtEpochDay = today.toEpochDay(),
        )
        val shortName = trimmedName.split(Regex("\\s+")).firstOrNull()?.ifEmpty { "Me" } ?: "Me"
        val ownerProfile = ProfileEntity(
            id = "${uid}_owner",
            ownerUserId = uid,
            shortName = shortName,
            fullName = trimmedName,
            relation = "Me",
            age = 30,
            sex = "Female",
            conditions = "None reported",
            allergies = "No known medicine allergies",
            contactName = "$trimmedName · Self",
            contactPhone = phone.trim().ifBlank { "Not added yet" },
            isOwner = true,
            sortOrder = 0,
            createdAtEpochDay = today.toEpochDay(),
        )

        db.withTransaction {
            userDao.upsert(user)
            profileDao.upsert(ownerProfile)
        }

        return AuthOutcome.NeedsVerification(
            email = cleanedEmail,
            offlineCode = code,
            message = "Confirm your email with the 6-digit code below.",
        )
    }

    suspend fun login(email: String, password: String): AuthOutcome {
        val cleanedEmail = PasswordHasher.cleanEmail(email)
        if (!PasswordHasher.isValidEmail(cleanedEmail) || password.isEmpty()) {
            return AuthOutcome.Error("Enter a valid email and password.")
        }
        val user = userDao.findByEmail(cleanedEmail)
            ?: return AuthOutcome.Error("Wrong email or password.")

        val now = System.currentTimeMillis()
        if (user.lockedUntilMillis > now) {
            return AuthOutcome.Error("Too many wrong passwords. Please wait a few minutes or reset your password.")
        }

        if (!PasswordHasher.verifySecret(password, user.passwordHash)) {
            val attempts = user.failedAttempts + 1
            val lockUntil = if (attempts >= MAX_LOGIN_ATTEMPTS) now + LOCKOUT_MILLIS else 0L
            userDao.updateLockout(user.id, attempts, lockUntil)
            return if (lockUntil > 0L) {
                AuthOutcome.Error("Too many wrong passwords. Account locked for 15 minutes, or reset your password.")
            } else {
                AuthOutcome.Error("Wrong email or password.")
            }
        }

        userDao.updateLockout(user.id, 0, 0L)
        if (!user.isVerified) {
            val code = PasswordHasher.generateSixDigitCode()
            userDao.setResetCode(
                id = user.id,
                codeHash = PasswordHasher.hashSecret(code),
                purpose = PURPOSE_VERIFY,
                expiresAt = now + CODE_TTL_MILLIS,
            )
            return AuthOutcome.NeedsVerification(
                email = user.email,
                offlineCode = code,
                message = "Please confirm your email first using the 6-digit code below.",
            )
        }

        setActiveUserId(user.id)
        return AuthOutcome.SignedIn(user.id, "Welcome back, ${user.fullName}!")
    }

    suspend fun verifyEmailCode(email: String, code: String): AuthOutcome {
        val cleanedEmail = PasswordHasher.cleanEmail(email)
        val user = userDao.findByEmail(cleanedEmail)
            ?: return AuthOutcome.Error("No active verification request for that email.")

        val err = validateCodeAttempt(user, PURPOSE_VERIFY, code)
        if (err != null) return AuthOutcome.Error(err)

        userDao.markVerified(user.id)
        setActiveUserId(user.id)
        return AuthOutcome.SignedIn(user.id, "Email confirmed. Welcome to DoseKeeper!")
    }

    suspend fun requestPasswordReset(email: String): AuthOutcome {
        val cleanedEmail = PasswordHasher.cleanEmail(email)
        if (!PasswordHasher.isValidEmail(cleanedEmail)) {
            return AuthOutcome.Error("Enter a valid email address.")
        }
        val user = userDao.findByEmail(cleanedEmail)
        val code: String? = if (user != null) {
            val generated = PasswordHasher.generateSixDigitCode()
            userDao.setResetCode(
                id = user.id,
                codeHash = PasswordHasher.hashSecret(generated),
                purpose = PURPOSE_RESET,
                expiresAt = System.currentTimeMillis() + CODE_TTL_MILLIS,
            )
            generated
        } else {
            null
        }
        return AuthOutcome.ResetCodeIssued(
            email = cleanedEmail,
            offlineCode = code,
            message = "If an account exists for ${PasswordHasher.maskEmail(cleanedEmail)}, a 6-digit reset code is ready.",
        )
    }

    suspend fun resendCode(email: String, purpose: String): AuthOutcome {
        val cleanedEmail = PasswordHasher.cleanEmail(email)
        val user = userDao.findByEmail(cleanedEmail)
        val generated = if (user != null) {
            val code = PasswordHasher.generateSixDigitCode()
            userDao.setResetCode(
                id = user.id,
                codeHash = PasswordHasher.hashSecret(code),
                purpose = purpose,
                expiresAt = System.currentTimeMillis() + CODE_TTL_MILLIS,
            )
            code
        } else null

        return if (purpose == PURPOSE_VERIFY) {
            if (generated == null) AuthOutcome.Error("Account not found.")
            else AuthOutcome.NeedsVerification(cleanedEmail, generated, "A new confirmation code is ready.")
        } else {
            AuthOutcome.ResetCodeIssued(
                email = cleanedEmail,
                offlineCode = generated,
                message = "If an account exists for ${PasswordHasher.maskEmail(cleanedEmail)}, a new code is ready.",
            )
        }
    }

    suspend fun completePasswordReset(
        email: String,
        code: String,
        newPassword: String,
        confirmPassword: String,
    ): AuthOutcome {
        val cleanedEmail = PasswordHasher.cleanEmail(email)
        val pwProblems = PasswordHasher.passwordProblems(newPassword, confirmPassword)
        if (pwProblems.isNotEmpty()) {
            return AuthOutcome.Error(pwProblems.first())
        }
        val user = userDao.findByEmail(cleanedEmail)
            ?: return AuthOutcome.Error("That code isn’t valid. Please request a new code.")

        val err = validateCodeAttempt(user, PURPOSE_RESET, code)
        if (err != null) return AuthOutcome.Error(err)

        userDao.updatePassword(user.id, PasswordHasher.hashSecret(newPassword))
        return AuthOutcome.PasswordResetDone("Password updated. Please log in with your new password.")
    }

    private suspend fun validateCodeAttempt(
        user: UserAccountEntity,
        expectedPurpose: String,
        rawCode: String,
    ): String? {
        val code = rawCode.trim()
        if (user.resetCodeHash == null || user.resetCodePurpose != expectedPurpose) {
            return "There is no active code for this email. Request a new code."
        }
        if (user.resetCodeAttempts >= MAX_CODE_ATTEMPTS) {
            return "Too many wrong tries for that code. Request a new code."
        }
        if (System.currentTimeMillis() > user.resetCodeExpiresAtMillis) {
            return "That code has expired. Request a new code."
        }
        if (!PasswordHasher.verifySecret(code, user.resetCodeHash)) {
            userDao.updateResetCodeAttempts(user.id, user.resetCodeAttempts + 1)
            return "That code isn’t right. Please check and try again."
        }
        return null
    }

    suspend fun startDemoAccount(today: LocalDay = LocalDay.today()): String {
        val demoId = SampleDataSeeder.DEMO_USER_ID
        db.withTransaction {
            if (userDao.findById(demoId) == null) {
                userDao.upsert(SampleDataSeeder.buildDemoUser(today))
            }
            if (profileDao.countForUser(demoId) == 0) {
                val (profiles, meds, logs) = SampleDataSeeder.buildSeedData(today, demoId)
                profileDao.upsertAll(profiles)
                medicineDao.upsertAll(meds)
                doseLogDao.upsertAll(logs)
            }
        }
        setActiveUserId(demoId)
        return demoId
    }

    fun logout() {
        setActiveUserId(null)
    }

    suspend fun getAllProfilesOnce(): List<FamilyProfile> {
        val uid = _activeUserIdFlow.value ?: return emptyList()
        return profileDao.getForUserOnce(uid).map { it.toDomain() }
    }

    suspend fun getAllMedicinesOnce(): List<MedicineItem> {
        val uid = _activeUserIdFlow.value ?: return emptyList()
        return medicineDao.getForUserOnce(uid).map { it.toDomain() }
    }

    suspend fun getMedicineById(id: String): MedicineItem? =
        medicineDao.getById(id)?.toDomain()

    suspend fun getDoseLogsForDay(day: LocalDay): Map<String, DoseStatus> =
        doseLogDao.getForDay(day.toEpochDay())
            .mapNotNull { e -> e.toStatus()?.let { e.id to it } }
            .toMap()

    suspend fun addFamilyMember(
        fullName: String,
        relation: String,
        age: Int,
        sex: String,
        conditions: String = "Not added yet",
        allergies: String = "Not added yet",
        contactPhone: String = "Not added yet",
    ): FamilyProfile {
        val uid = _activeUserIdFlow.value ?: SampleDataSeeder.DEMO_USER_ID
        val existing = profileDao.getForUserOnce(uid)
        val ownerName = existing.firstOrNull { it.isOwner }?.fullName ?: "Caregiver"
        val baseShort = fullName.trim().split(Regex("\\s+")).firstOrNull()?.ifEmpty { "Member" } ?: "Member"
        val existingShorts = existing.map { it.shortName }.toSet()
        var shortName = baseShort
        var suffix = 2
        while (shortName in existingShorts) {
            shortName = "$baseShort$suffix"
            suffix++
        }
        val profile = FamilyProfile(
            id = "p_${UUID.randomUUID().toString().take(8)}",
            shortName = shortName,
            fullName = fullName.trim(),
            relation = relation,
            age = age.coerceIn(0, 120),
            sex = sex,
            conditions = conditions.ifBlank { "Not added yet" },
            allergies = allergies.ifBlank { "Not added yet" },
            contactName = "$ownerName · Caregiver",
            contactPhone = contactPhone.ifBlank { "Not added yet" },
            isOwner = false,
            sortOrder = existing.size,
            createdAtEpochDay = LocalDay.today().toEpochDay(),
        )
        profileDao.upsert(ProfileEntity.fromDomain(profile, uid))
        return profile
    }

    suspend fun updateProfile(profile: FamilyProfile) {
        val uid = _activeUserIdFlow.value ?: return
        profileDao.upsert(ProfileEntity.fromDomain(profile, uid))
    }

    suspend fun deleteProfile(profileId: String) {
        val uid = _activeUserIdFlow.value ?: return
        profileDao.deleteNonOwnerById(profileId, uid)
    }

    suspend fun saveMedicine(medicine: MedicineItem, originalProfileId: String? = null): MedicineItem {
        val finalMed = if (medicine.id.isBlank()) {
            medicine.copy(id = "m_${UUID.randomUUID().toString().take(10)}")
        } else {
            medicine
        }
        db.withTransaction {
            if (originalProfileId != null && originalProfileId != finalMed.profileId) {
                doseLogDao.deleteForMedicineOnDay(finalMed.id, LocalDay.today().toEpochDay())
            }
            medicineDao.upsert(MedicineEntity.fromDomain(finalMed))
        }
        return finalMed
    }

    suspend fun deleteMedicine(medicineId: String) {
        val med = medicineDao.getById(medicineId)
        medicineDao.deleteById(medicineId)
        med?.photoPath?.let { path ->
            runCatching { File(path).delete() }
        }
    }

    suspend fun updateMedicineStock(medicineId: String, newStock: Int) {
        val existing = medicineDao.getById(medicineId) ?: return
        val clampedStock = newStock.coerceAtLeast(0)
        val updatedTotal = maxOf(existing.total, clampedStock)
        medicineDao.updateStock(medicineId, clampedStock, updatedTotal)
    }

    suspend fun setDoseStatus(
        day: LocalDay,
        profileId: String,
        medicineId: String,
        scheduledTime: String,
        newStatus: DoseStatus?,
    ) {
        db.withTransaction {
            val epoch = day.toEpochDay()
            val logId = DoseLogEntity.buildId(epoch, profileId, medicineId, scheduledTime)
            val prevLog = doseLogDao.getById(logId)
            val prevStatus = prevLog?.toStatus()
            val med = medicineDao.getById(medicineId)

            if (med != null) {
                var stock = med.stock
                if (newStatus == DoseStatus.TAKEN && prevStatus != DoseStatus.TAKEN) {
                    stock = (stock - 1).coerceAtLeast(0)
                } else if (prevStatus == DoseStatus.TAKEN && newStatus != DoseStatus.TAKEN) {
                    stock = (stock + 1).coerceAtMost(med.total)
                }
                if (stock != med.stock) {
                    medicineDao.updateStock(medicineId, stock, med.total)
                }
            }

            if (newStatus == null) {
                doseLogDao.deleteById(logId)
            } else {
                doseLogDao.upsert(
                    DoseLogEntity(
                        id = logId,
                        dateEpochDay = epoch,
                        profileId = profileId,
                        medicineId = medicineId,
                        scheduledTime = scheduledTime,
                        status = newStatus.toStorage(),
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                )
            }
        }
    }

    fun copyPickedPhotoToAppStorage(context: Context, uri: android.net.Uri): String? {
        return runCatching {
            val dir = File(filesDir ?: context.filesDir, "med_photos").apply { mkdirs() }
            val destFile = File(dir, "med_${UUID.randomUUID().toString().take(10)}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            destFile.absolutePath
        }.getOrNull()
    }

    companion object {
        private const val KEY_ACTIVE_USER_ID = "active_user_id"
        const val PURPOSE_VERIFY = "verify"
        const val PURPOSE_RESET = "reset"
        private const val CODE_TTL_MILLIS = 15 * 60 * 1000L
        private const val LOCKOUT_MILLIS = 15 * 60 * 1000L
        private const val MAX_LOGIN_ATTEMPTS = 5
        private const val MAX_CODE_ATTEMPTS = 5
    }
}
