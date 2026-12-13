package com.example.medhelper.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedication(medication: Medication): Long

    @Update
    suspend fun updateMedication(medication: Medication)

    @Query("SELECT * FROM medications")
    fun getAllMedications(): Flow<List<Medication>>

    @Query("SELECT * FROM medications")
    suspend fun getAllMedicationsSync(): List<Medication>

    @Query("SELECT * FROM medications WHERE id = :medicationId LIMIT 1")
    suspend fun getMedicationById(medicationId: Int): Medication?

    @Query("UPDATE medications SET stockCount = stockCount - 1 WHERE id = :medicationId AND stockCount > 0")
    suspend fun decrementStockCount(medicationId: Int)

    @Query("UPDATE medications SET stockCount = stockCount + :amount WHERE id = :medicationId")
    suspend fun refillStockCount(medicationId: Int, amount: Int = 10)

    @Query("UPDATE medications SET familyMemberId = NULL, familyMemberRemoteId = NULL WHERE familyMemberId = :familyMemberId")
    suspend fun unlinkFamilyMember(familyMemberId: Int)

    @Delete
    suspend fun deleteMedication(medication: Medication)

    @Query("DELETE FROM medications")
    suspend fun clearAllMedications()
}
