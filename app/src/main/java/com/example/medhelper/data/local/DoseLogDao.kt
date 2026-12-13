package com.example.medhelper.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DoseLogDao {
    @Insert
    suspend fun insertLog(log: DoseLog)

    @Query("SELECT * FROM dose_logs ORDER BY timestampMillis DESC")
    fun getAllLogs(): Flow<List<DoseLog>>

    @Query("SELECT COUNT(*) FROM dose_logs WHERE status = 'Taken' AND timestampMillis >= :startOfDayMillis")
    fun getTakenCountSince(startOfDayMillis: Long): Flow<Int>

    @Query("DELETE FROM dose_logs")
    suspend fun clearAllLogs()
}
