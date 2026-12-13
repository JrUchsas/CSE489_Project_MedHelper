package com.example.medhelper.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PrescriptionDao {
    @Query("SELECT * FROM prescriptions ORDER BY id DESC")
    fun getAllPrescriptions(): Flow<List<Prescription>>

    @Insert
    suspend fun insertPrescription(prescription: Prescription)

    @Delete
    suspend fun deletePrescription(prescription: Prescription)
}
