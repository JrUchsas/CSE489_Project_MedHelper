package com.example.medhelper.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.medhelper.data.UserPreferencesRepository
import com.example.medhelper.data.local.DoseLog
import com.example.medhelper.data.local.DoseLogDao
import com.example.medhelper.data.local.Medication
import com.example.medhelper.repository.FamilyRepository
import com.example.medhelper.repository.MedicationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
class MedicationViewModel @Inject constructor(
    private val medicationRepository: MedicationRepository,
    private val familyRepository: FamilyRepository,
    private val doseLogDao: DoseLogDao,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _medications = MutableStateFlow<List<Medication>>(emptyList())
    val medications: StateFlow<List<Medication>> = _medications

    private val _doseLogs = MutableStateFlow<List<DoseLog>>(emptyList())
    val doseLogs: StateFlow<List<DoseLog>> = _doseLogs

    private val _dosesTakenToday = MutableStateFlow(0)
    val dosesTakenToday: StateFlow<Int> = _dosesTakenToday

    private val _remindersEnabled = MutableStateFlow(true)
    val remindersEnabled: StateFlow<Boolean> = _remindersEnabled

    private val _lowStockThreshold = MutableStateFlow(5)
    val lowStockThreshold: StateFlow<Int> = _lowStockThreshold

    private val _defaultRefillAmount = MutableStateFlow(10)
    val defaultRefillAmount: StateFlow<Int> = _defaultRefillAmount

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    init {
        viewModelScope.launch {
            medicationRepository.getAllMedications().collect { meds ->
                _medications.value = meds
            }
        }
        viewModelScope.launch {
            doseLogDao.getAllLogs().collect { logs ->
                _doseLogs.value = logs
            }
        }
        viewModelScope.launch {
            val startOfDay = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            doseLogDao.getTakenCountSince(startOfDay).collect { count ->
                _dosesTakenToday.value = count
            }
        }
        viewModelScope.launch {
            userPreferencesRepository.remindersEnabled.collect { _remindersEnabled.value = it }
        }
        viewModelScope.launch {
            userPreferencesRepository.lowStockThreshold.collect { _lowStockThreshold.value = it }
        }
        viewModelScope.launch {
            userPreferencesRepository.defaultRefillAmount.collect { _defaultRefillAmount.value = it }
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            medicationRepository.setRemindersEnabled(enabled)
        }
    }

    fun setLowStockThreshold(threshold: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setLowStockThreshold(threshold)
        }
    }

    fun setDefaultRefillAmount(amount: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setDefaultRefillAmount(amount)
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun addMedication(medication: Medication) {
        viewModelScope.launch {
            try {
                val token = userPreferencesRepository.authToken.first()
                token?.let {
                    medicationRepository.addMedication(it, medication)
                }
            } catch (e: Exception) {
                _error.value = mapError(e)
            }
        }
    }

    fun takeDose(medication: Medication, assigneeName: String) {
        viewModelScope.launch {
            try {
                medicationRepository.decrementMedicationStock(medication.id)
                doseLogDao.insertLog(
                    DoseLog(
                        medicationName = medication.name,
                        dosage = medication.dosage,
                        assigneeName = assigneeName,
                        status = "Taken"
                    )
                )
            } catch (e: Exception) {
                _error.value = mapError(e)
            }
        }
    }

    fun skipDose(medication: Medication, assigneeName: String) {
        viewModelScope.launch {
            try {
                doseLogDao.insertLog(
                    DoseLog(
                        medicationName = medication.name,
                        dosage = medication.dosage,
                        assigneeName = assigneeName,
                        status = "Skipped"
                    )
                )
            } catch (e: Exception) {
                _error.value = mapError(e)
            }
        }
    }

    fun clearDoseLogs() {
        viewModelScope.launch {
            doseLogDao.clearAllLogs()
        }
    }

    fun refillMedicationStock(medicationId: Int, amount: Int = 10) {
        viewModelScope.launch {
            try {
                medicationRepository.refillMedicationStock(medicationId, amount)
            } catch (e: Exception) {
                _error.value = mapError(e)
            }
        }
    }

    fun deleteMedication(medication: Medication) {
        viewModelScope.launch {
            try {
                medicationRepository.deleteMedication(medication)
            } catch (e: Exception) {
                _error.value = mapError(e)
            }
        }
    }

    fun fetchMedications() {
        viewModelScope.launch {
            try {
                val token = userPreferencesRepository.authToken.first()
                token?.let {
                    familyRepository.fetchAndCacheFamilyMembers(it)
                    medicationRepository.fetchAndCacheMedications(it)
                }
            } catch (e: Exception) {
                _error.value = mapError(e)
            }
        }
    }

    private fun mapError(e: Exception): String = when (e) {
        is java.net.UnknownHostException -> "No internet connection. Please check your network settings."
        is java.net.ConnectException -> "Unable to connect to the server. Please try again later."
        else -> e.message ?: "An unexpected error occurred."
    }
}
