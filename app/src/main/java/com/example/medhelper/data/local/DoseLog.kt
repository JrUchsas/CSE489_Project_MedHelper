package com.example.medhelper.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "dose_logs")
data class DoseLog(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val medicationName: String,
    val dosage: String,
    val assigneeName: String,
    val status: String, // "Taken" or "Skipped"
    val timestampMillis: Long = System.currentTimeMillis()
)
