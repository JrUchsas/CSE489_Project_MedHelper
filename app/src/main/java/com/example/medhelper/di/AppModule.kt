package com.example.medhelper.di

import android.content.Context
import androidx.room.Room
import com.example.medhelper.data.UserPreferencesRepository
import com.example.medhelper.data.local.DoctorDao
import com.example.medhelper.data.local.DoseLogDao
import com.example.medhelper.data.local.FamilyMemberDao
import com.example.medhelper.data.local.MedHelperDatabase
import com.example.medhelper.data.local.MedicationDao
import com.example.medhelper.data.local.PrescriptionDao
import com.example.medhelper.data.remote.ApiService
import com.example.medhelper.util.AlarmScheduler
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideMedHelperDatabase(@ApplicationContext context: Context): MedHelperDatabase {
        return Room.databaseBuilder(
            context,
            MedHelperDatabase::class.java,
            "medhelper_db"
        )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    @Provides
    @Singleton
    fun provideMedicationDao(database: MedHelperDatabase): MedicationDao = database.medicationDao()

    @Provides
    @Singleton
    fun provideFamilyMemberDao(database: MedHelperDatabase): FamilyMemberDao = database.familyMemberDao()

    @Provides
    @Singleton
    fun provideDoseLogDao(database: MedHelperDatabase): DoseLogDao = database.doseLogDao()

    @Provides
    @Singleton
    fun provideDoctorDao(database: MedHelperDatabase): DoctorDao = database.doctorDao()

    @Provides
    @Singleton
    fun providePrescriptionDao(database: MedHelperDatabase): PrescriptionDao = database.prescriptionDao()

    @Provides
    @Singleton
    fun provideAlarmScheduler(@ApplicationContext context: Context): AlarmScheduler = AlarmScheduler(context)

    @Provides
    @Singleton
    fun provideApiService(): ApiService {
        return Retrofit.Builder()
            .baseUrl("http://192.168.0.120:5000/") // Local machine LAN IP for physical device
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideUserPreferencesRepository(@ApplicationContext context: Context): UserPreferencesRepository {
        return UserPreferencesRepository(context)
    }
}
