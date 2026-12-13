package com.example.medhelper.repository

import com.example.medhelper.data.UserPreferencesRepository
import com.example.medhelper.data.local.FamilyMemberDao
import com.example.medhelper.data.local.Medication
import com.example.medhelper.data.local.MedicationDao
import com.example.medhelper.data.remote.ApiService
import com.example.medhelper.data.remote.CreateMedicationRequest
import com.example.medhelper.data.remote.UpdateMedicationRequest
import com.example.medhelper.data.remote.UpdateMedicationStockRequest
import com.example.medhelper.util.AlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MedicationRepository @Inject constructor(
    private val medicationDao: MedicationDao,
    private val familyMemberDao: FamilyMemberDao,
    private val apiService: ApiService,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val alarmScheduler: AlarmScheduler
) {

    fun getAllMedications(): Flow<List<Medication>> = medicationDao.getAllMedications()

    suspend fun addMedication(token: String, medication: Medication) {
        val familyRemoteId = medication.familyMemberRemoteId
            ?: medication.familyMemberId?.let { familyMemberDao.getFamilyMemberById(it)?.remoteId }

        val response = apiService.addMedication(
            token,
            CreateMedicationRequest(
                name = medication.name,
                dosage = medication.dosage,
                schedule = medication.schedule,
                stockCount = medication.stockCount,
                familyMemberId = familyRemoteId
            )
        )

        if (response.code() == 401) {
            userPreferencesRepository.clearAuthToken()
            throw IllegalStateException("Session expired. Please log in again.")
        }
        if (!response.isSuccessful || response.body() == null) {
            throw IllegalStateException("Failed to save medication (${response.code()})")
        }

        val dto = response.body()!!
        val savedEntity = medication.copy(
            remoteId = dto.remoteId,
            familyMemberRemoteId = dto.familyMemberId
        )
        val insertedId = medicationDao.insertMedication(savedEntity).toInt()
        if (userPreferencesRepository.remindersEnabled.first()) {
            alarmScheduler.scheduleAlarm(savedEntity.copy(id = insertedId))
        }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        userPreferencesRepository.setRemindersEnabled(enabled)
        val meds = medicationDao.getAllMedicationsSync()
        if (enabled) {
            meds.forEach { alarmScheduler.scheduleAlarm(it) }
        } else {
            meds.forEach { alarmScheduler.cancelAlarm(it.id) }
        }
    }

    suspend fun decrementMedicationStock(medicationId: Int) {
        medicationDao.decrementStockCount(medicationId)
        syncStockToBackend(medicationId)
    }

    suspend fun refillMedicationStock(medicationId: Int, amount: Int = 10) {
        medicationDao.refillStockCount(medicationId, amount)
        syncStockToBackend(medicationId)
    }

    suspend fun updateMedication(medication: Medication) {
        val familyRemoteId = medication.familyMemberId?.let {
            familyMemberDao.getFamilyMemberById(it)?.remoteId
        }
        val updatedLocal = medication.copy(familyMemberRemoteId = familyRemoteId)
        medicationDao.updateMedication(updatedLocal)

        alarmScheduler.cancelAlarm(updatedLocal.id)
        if (userPreferencesRepository.remindersEnabled.first()) {
            alarmScheduler.scheduleAlarm(updatedLocal)
        }

        val remoteId = updatedLocal.remoteId ?: return
        val token = userPreferencesRepository.authToken.first() ?: return
        val response = apiService.updateMedication(
            token,
            remoteId,
            UpdateMedicationRequest(
                name = updatedLocal.name,
                dosage = updatedLocal.dosage,
                schedule = updatedLocal.schedule,
                stockCount = updatedLocal.stockCount,
                familyMemberId = familyRemoteId
            )
        )
        if (response.code() == 401) {
            userPreferencesRepository.clearAuthToken()
        }
    }

    private suspend fun syncStockToBackend(medicationId: Int) {
        val updated = medicationDao.getMedicationById(medicationId) ?: return
        val remoteId = updated.remoteId ?: return
        val token = userPreferencesRepository.authToken.first() ?: return
        val response = apiService.updateMedicationStock(
            token,
            remoteId,
            UpdateMedicationStockRequest(updated.stockCount)
        )
        if (response.code() == 401) {
            userPreferencesRepository.clearAuthToken()
        }
    }

    suspend fun deleteMedication(medication: Medication) {
        alarmScheduler.cancelAlarm(medication.id)
        medicationDao.deleteMedication(medication)
        val remoteId = medication.remoteId ?: return
        val token = userPreferencesRepository.authToken.first() ?: return
        val response = apiService.deleteMedication(token, remoteId)
        if (response.code() == 401) {
            userPreferencesRepository.clearAuthToken()
        }
    }

    suspend fun fetchAndCacheMedications(token: String) {
        val response = apiService.getMedications(token)
        if (response.code() == 401) {
            userPreferencesRepository.clearAuthToken()
            return
        }
        if (response.isSuccessful && response.body() != null) {
            val existing = medicationDao.getAllMedicationsSync()
            existing.forEach { alarmScheduler.cancelAlarm(it.id) }

            val familyMembers = familyMemberDao.getAllFamilyMembersSync()
            val familyIdByRemote = familyMembers.mapNotNull { member ->
                member.remoteId?.let { it to member.id }
            }.toMap()

            val remindersEnabled = userPreferencesRepository.remindersEnabled.first()
            medicationDao.clearAllMedications()
            response.body()!!.forEach { dto ->
                val entity = Medication(
                    remoteId = dto.remoteId,
                    name = dto.name,
                    dosage = dto.dosage,
                    schedule = dto.schedule,
                    stockCount = dto.stockCount,
                    familyMemberId = dto.familyMemberId?.let { familyIdByRemote[it] },
                    familyMemberRemoteId = dto.familyMemberId
                )
                val insertedId = medicationDao.insertMedication(entity).toInt()
                if (remindersEnabled) {
                    alarmScheduler.scheduleAlarm(entity.copy(id = insertedId))
                }
            }
        }
    }
}
