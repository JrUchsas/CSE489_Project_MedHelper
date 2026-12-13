package com.example.medhelper.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        Medication::class,
        FamilyMember::class,
        DoseLog::class,
        Doctor::class,
        Appointment::class,
        Prescription::class
    ],
    version = 3,
    exportSchema = false
)
abstract class MedHelperDatabase : RoomDatabase() {
    abstract fun medicationDao(): MedicationDao
    abstract fun familyMemberDao(): FamilyMemberDao
    abstract fun doseLogDao(): DoseLogDao
    abstract fun doctorDao(): DoctorDao
    abstract fun prescriptionDao(): PrescriptionDao
}
