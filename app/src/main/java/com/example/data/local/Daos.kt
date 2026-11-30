package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun findByEmail(email: String): UserAccountEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): UserAccountEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<UserAccountEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(user: UserAccountEntity)

    @Query("UPDATE users SET failedAttempts = :attempts, lockedUntilMillis = :lockedUntil WHERE id = :id")
    suspend fun updateLockout(id: String, attempts: Int, lockedUntil: Long)

    @Query("UPDATE users SET isVerified = 1, resetCodeHash = NULL, resetCodePurpose = NULL, resetCodeAttempts = 0 WHERE id = :id")
    suspend fun markVerified(id: String)

    @Query(
        "UPDATE users SET resetCodeHash = :codeHash, resetCodePurpose = :purpose, " +
            "resetCodeExpiresAtMillis = :expiresAt, resetCodeAttempts = 0 WHERE id = :id"
    )
    suspend fun setResetCode(id: String, codeHash: String, purpose: String, expiresAt: Long)

    @Query("UPDATE users SET resetCodeAttempts = :attempts WHERE id = :id")
    suspend fun updateResetCodeAttempts(id: String, attempts: Int)

    @Query(
        "UPDATE users SET passwordHash = :passwordHash, failedAttempts = 0, lockedUntilMillis = 0, " +
            "resetCodeHash = NULL, resetCodePurpose = NULL, resetCodeAttempts = 0 WHERE id = :id"
    )
    suspend fun updatePassword(id: String, passwordHash: String)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles WHERE ownerUserId = :userId ORDER BY sortOrder ASC, fullName ASC")
    fun observeForUser(userId: String): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE ownerUserId = :userId ORDER BY sortOrder ASC, fullName ASC")
    suspend fun getForUserOnce(userId: String): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProfileEntity?

    @Query("SELECT COUNT(*) FROM profiles WHERE ownerUserId = :userId")
    suspend fun countForUser(userId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(profiles: List<ProfileEntity>)

    @Query("DELETE FROM profiles WHERE id = :id AND ownerUserId = :userId AND isOwner = 0")
    suspend fun deleteNonOwnerById(id: String, userId: String)
}

@Dao
interface MedicineDao {
    @Query(
        "SELECT m.* FROM medicines m INNER JOIN profiles p ON m.profileId = p.id " +
            "WHERE p.ownerUserId = :userId ORDER BY m.name ASC"
    )
    fun observeForUser(userId: String): Flow<List<MedicineEntity>>

    @Query(
        "SELECT m.* FROM medicines m INNER JOIN profiles p ON m.profileId = p.id " +
            "WHERE p.ownerUserId = :userId ORDER BY m.name ASC"
    )
    suspend fun getForUserOnce(userId: String): List<MedicineEntity>

    @Query("SELECT * FROM medicines WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MedicineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(medicine: MedicineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(medicines: List<MedicineEntity>)

    @Query("UPDATE medicines SET stock = :stock, total = :total WHERE id = :id")
    suspend fun updateStock(id: String, stock: Int, total: Int)

    @Query("DELETE FROM medicines WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface DoseLogDao {
    @Query(
        "SELECT d.* FROM dose_logs d INNER JOIN profiles p ON d.profileId = p.id " +
            "WHERE p.ownerUserId = :userId"
    )
    fun observeForUser(userId: String): Flow<List<DoseLogEntity>>

    @Query("SELECT * FROM dose_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DoseLogEntity?

    @Query("SELECT * FROM dose_logs WHERE dateEpochDay = :dateEpochDay")
    suspend fun getForDay(dateEpochDay: Long): List<DoseLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: DoseLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(logs: List<DoseLogEntity>)

    @Query("DELETE FROM dose_logs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM dose_logs WHERE medicineId = :medicineId AND dateEpochDay = :dateEpochDay")
    suspend fun deleteForMedicineOnDay(medicineId: String, dateEpochDay: Long)
}
