package com.example.medhelper.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.medhelper.data.UserPreferencesRepository
import com.example.medhelper.data.local.DoseLog
import com.example.medhelper.data.local.DoseLogDao
import com.example.medhelper.data.local.Medication
import com.example.medhelper.repository.FamilyRepository
import com.example.medhelper.repository.MedicationRepository
import com.example.medhelper.util.NotificationHelper
import com.example.medhelper.util.ScheduleHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
class MedicationViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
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

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing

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

    fun clearError() {
        _error.value = null
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            medicationRepository.setRemindersEnabled(enabled)
        }
    }

    fun setLowStockThreshold(threshold: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setLowStockThreshold(threshold.coerceIn(1, 30))
        }
    }

    fun setDefaultRefillAmount(amount: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setDefaultRefillAmount(amount.coerceIn(1, 100))
        }
    }

    fun addMedication(medication: Medication, onSuccess: (() -> Unit)? = null) {
        viewModelScope.launch {
            try {
                val token = userPreferencesRepository.authToken.first()
                token?.let {
                    medicationRepository.addMedication(it, medication)
                    onSuccess?.invoke()
                }
            } catch (e: Exception) {
                _error.value = mapError(e)
            }
        }
    }

    fun updateMedication(medication: Medication, onSuccess: (() -> Unit)? = null) {
        viewModelScope.launch {
            try {
                medicationRepository.updateMedication(medication)
                onSuccess?.invoke()
            } catch (e: Exception) {
                _error.value = mapError(e)
            }
        }
    }

    fun takeDose(medication: Medication, assigneeName: String) {
        viewModelScope.launch {
            try {
                if (medication.stockCount <= 0) return@launch
                val startOfToday = ScheduleHelper.startOfTodayMillis()
                val takenToday = _doseLogs.value.count { log ->
                    log.status == "Taken" &&
                        log.timestampMillis >= startOfToday &&
                        log.medicationName.equals(medication.name, ignoreCase = true) &&
                        log.assigneeName.equals(assigneeName, ignoreCase = true)
                }
                val dailyTarget = ScheduleHelper.targetDosesPerDay(medication.schedule)
                if (takenToday >= dailyTarget) return@launch

                medicationRepository.decrementMedicationStock(medication.id)
                doseLogDao.insertLog(
                    DoseLog(
                        medicationName = medication.name,
                        dosage = medication.dosage,
                        assigneeName = assigneeName,
                        status = "Taken"
                    )
                )
                val updatedStock = (medication.stockCount - 1).coerceAtLeast(0)
                if (updatedStock <= _lowStockThreshold.value) {
                    NotificationHelper.showLowStockAlert(context, medication.id, medication.name, updatedStock)
                }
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

    fun refillMedicationStock(medicationId: Int, amount: Int = _defaultRefillAmount.value) {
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
            _isSyncing.value = true
            try {
                val token = userPreferencesRepository.authToken.first()
                token?.let {
                    familyRepository.fetchAndCacheFamilyMembers(it)
                    medicationRepository.fetchAndCacheMedications(it)
                }
            } catch (e: Exception) {
                _error.value = mapError(e)
            }
            _isSyncing.value = false
        }
    }

    private fun mapError(e: Exception): String = when (e) {
        is java.net.UnknownHostException -> "No internet connection. Please check your network settings."
        is java.net.ConnectException -> "Unable to connect to the server. Please try again later."
        else -> e.message ?: "An unexpected error occurred."
    }
}
