package com.example.medhelper.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "prescriptions")
data class Prescription(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val title: String,
    val doctor: String,
    val date: String,
    val meds: String,
    val imageUri: String? = null
)
