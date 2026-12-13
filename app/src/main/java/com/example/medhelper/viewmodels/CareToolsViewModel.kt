package com.example.medhelper.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.medhelper.data.EmergencyCardData
import com.example.medhelper.data.UserPreferencesRepository
import com.example.medhelper.data.local.Appointment
import com.example.medhelper.data.local.Doctor
import com.example.medhelper.data.local.DoctorDao
import com.example.medhelper.data.local.Prescription
import com.example.medhelper.data.local.PrescriptionDao
import com.example.medhelper.util.NotificationHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CareToolsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val doctorDao: DoctorDao,
    private val prescriptionDao: PrescriptionDao,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _doctors = MutableStateFlow<List<Doctor>>(emptyList())
    val doctors: StateFlow<List<Doctor>> = _doctors

    private val _appointments = MutableStateFlow<List<Appointment>>(emptyList())
    val appointments: StateFlow<List<Appointment>> = _appointments

    private val _prescriptions = MutableStateFlow<List<Prescription>>(emptyList())
    val prescriptions: StateFlow<List<Prescription>> = _prescriptions

    private val _emergencyCard = MutableStateFlow(EmergencyCardData())
    val emergencyCard: StateFlow<EmergencyCardData> = _emergencyCard

    init {
        viewModelScope.launch {
            doctorDao.getAllDoctors().collect { _doctors.value = it }
        }
        viewModelScope.launch {
            doctorDao.getAllAppointments().collect { _appointments.value = it }
        }
        viewModelScope.launch {
            prescriptionDao.getAllPrescriptions().collect { _prescriptions.value = it }
        }
        viewModelScope.launch {
            userPreferencesRepository.emergencyCard.collect { _emergencyCard.value = it }
        }
    }

    fun addDoctor(name: String, specialization: String, hospital: String, phone: String) {
        viewModelScope.launch {
            doctorDao.insertDoctor(
                Doctor(
                    name = name.trim(),
                    specialization = specialization.trim().ifBlank { "General Physician" },
                    hospital = hospital.trim(),
                    phone = phone.trim()
                )
            )
        }
    }

    fun deleteDoctor(doctor: Doctor) {
        viewModelScope.launch {
            doctorDao.deleteDoctor(doctor)
        }
    }

    fun addAppointment(doctorName: String, dateTime: String, notes: String) {
        viewModelScope.launch {
            doctorDao.insertAppointment(
                Appointment(
                    doctorName = doctorName.trim(),
                    dateTime = dateTime.trim(),
                    notes = notes.trim()
                )
            )
        }
    }

    fun deleteAppointment(appointment: Appointment) {
        viewModelScope.launch {
            doctorDao.deleteAppointment(appointment)
        }
    }

    fun addPrescription(title: String, doctor: String, date: String, meds: String, imageUri: String?) {
        viewModelScope.launch {
            prescriptionDao.insertPrescription(
                Prescription(
                    title = title.trim(),
                    doctor = doctor.trim(),
                    date = date.trim(),
                    meds = meds.trim(),
                    imageUri = imageUri
                )
            )
        }
    }

    fun deletePrescription(prescription: Prescription) {
        viewModelScope.launch {
            prescriptionDao.deletePrescription(prescription)
        }
    }

    fun saveEmergencyCard(data: EmergencyCardData) {
        viewModelScope.launch {
            userPreferencesRepository.saveEmergencyCard(data)
            NotificationHelper.updateEmergencyNotification(context, data)
        }
    }
}
