package com.example.medhelper.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.medhelper.data.UserPreferencesRepository
import com.example.medhelper.data.local.DoseLogDao
import com.example.medhelper.data.local.FamilyMemberDao
import com.example.medhelper.data.local.MedicationDao
import com.example.medhelper.data.remote.ApiService
import com.example.medhelper.data.remote.LoginRequest
import com.example.medhelper.data.remote.RegisterRequest
import com.example.medhelper.data.remote.UserProfileDto
import com.example.medhelper.util.AlarmScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val apiService: ApiService,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val medicationDao: MedicationDao,
    private val familyMemberDao: FamilyMemberDao,
    private val doseLogDao: DoseLogDao,
    private val alarmScheduler: AlarmScheduler
) : ViewModel() {

    private val _authToken = MutableStateFlow<String?>(null)
    val authToken: StateFlow<String?> = _authToken

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _registrationSuccess = MutableStateFlow(false)
    val registrationSuccess: StateFlow<Boolean> = _registrationSuccess

    private val _isDarkTheme = MutableStateFlow<Boolean?>(null)
    val isDarkTheme: StateFlow<Boolean?> = _isDarkTheme

    private val _reducedMotion = MutableStateFlow(false)
    val reducedMotion: StateFlow<Boolean> = _reducedMotion

    private val _slowMoMotion = MutableStateFlow(false)
    val slowMoMotion: StateFlow<Boolean> = _slowMoMotion

    private val _largeTextEnabled = MutableStateFlow(false)
    val largeTextEnabled: StateFlow<Boolean> = _largeTextEnabled

    private val _userProfile = MutableStateFlow<UserProfileDto?>(null)
    val userProfile: StateFlow<UserProfileDto?> = _userProfile

    init {
        viewModelScope.launch {
            userPreferencesRepository.authToken.collect { token ->
                _authToken.value = token
            }
        }
        viewModelScope.launch {
            userPreferencesRepository.darkTheme.collect { dark ->
                _isDarkTheme.value = dark
            }
        }
        viewModelScope.launch {
            userPreferencesRepository.reducedMotion.collect { rm ->
                _reducedMotion.value = rm
            }
        }
        viewModelScope.launch {
            userPreferencesRepository.slowMoMotion.collect { sm ->
                _slowMoMotion.value = sm
            }
        }
        viewModelScope.launch {
            userPreferencesRepository.largeTextEnabled.collect { lt ->
                _largeTextEnabled.value = lt
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun resetRegistrationSuccess() {
        _registrationSuccess.value = false
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setDarkTheme(enabled)
        }
    }

    fun clearDarkTheme() {
        viewModelScope.launch {
            userPreferencesRepository.clearDarkTheme()
        }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setReducedMotion(enabled)
        }
    }

    fun setSlowMoMotion(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setSlowMoMotion(enabled)
        }
    }

    fun setLargeTextEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setLargeTextEnabled(enabled)
        }
    }

    fun fetchProfile() {
        val token = _authToken.value ?: return
        viewModelScope.launch {
            try {
                val response = apiService.getProfile(token)
                if (response.isSuccessful) {
                    _userProfile.value = response.body()
                } else if (response.code() == 401) {
                    logout()
                }
            } catch (_: Exception) {
            }
        }
    }

    fun login(loginIdentifier: String, password: String) {
        val trimmedId = loginIdentifier.trim()
        if (trimmedId.isBlank() || password.isBlank()) {
            _error.value = "Please enter your email/username and password."
            return
        }
        _isLoading.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                val response = apiService.loginUser(LoginRequest(trimmedId, password))
                if (response.isSuccessful && response.body() != null) {
                    userPreferencesRepository.saveAuthToken(response.body()!!.token)
                } else {
                    val errorBody = response.errorBody()?.string()
                    val errorResponse = try {
                        com.google.gson.Gson().fromJson(errorBody, com.example.medhelper.data.remote.ErrorResponse::class.java)
                    } catch (e: Exception) {
                        null
                    }
                    _error.value = errorResponse?.msg ?: errorBody ?: "Login failed"
                }
            } catch (e: Exception) {
                _error.value = when (e) {
                    is java.net.UnknownHostException -> "No internet connection. Please check your network settings."
                    is java.net.ConnectException -> "Unable to connect to the server. Please try again later."
                    else -> e.message ?: "An unexpected network error occurred."
                }
            }
            _isLoading.value = false
        }
    }

    fun register(username: String, email: String, phoneNumber: String, password: String) {
        val trimmedUser = username.trim()
        val trimmedEmail = email.trim()
        val trimmedPhone = phoneNumber.trim()
        if (trimmedUser.isBlank() || trimmedEmail.isBlank() || trimmedPhone.isBlank() || password.isBlank()) {
            _error.value = "All fields are required."
            return
        }
        if (password.length < 6) {
            _error.value = "Password must be at least 6 characters."
            return
        }
        _isLoading.value = true
        _error.value = null
        _registrationSuccess.value = false
        viewModelScope.launch {
            try {
                val response = apiService.registerUser(
                    RegisterRequest(trimmedUser, trimmedEmail, trimmedPhone, password)
                )
                if (response.isSuccessful && response.body() != null) {
                    _error.value = null
                    _registrationSuccess.value = true
                } else {
                    val errorBody = response.errorBody()?.string()
                    val errorResponse = try {
                        com.google.gson.Gson().fromJson(errorBody, com.example.medhelper.data.remote.ErrorResponse::class.java)
                    } catch (e: Exception) {
                        null
                    }
                    _error.value = errorResponse?.msg ?: errorBody ?: "Registration failed"
                }
            } catch (e: Exception) {
                _error.value = when (e) {
                    is java.net.UnknownHostException -> "No internet connection. Please check your network settings."
                    is java.net.ConnectException -> "Unable to connect to the server. Please try again later."
                    else -> e.message ?: "An unexpected network error occurred."
                }
            }
            _isLoading.value = false
        }
    }

    fun logout() {
        viewModelScope.launch {
            medicationDao.getAllMedicationsSync().forEach { alarmScheduler.cancelAlarm(it.id) }
            medicationDao.clearAllMedications()
            familyMemberDao.clearAllFamilyMembers()
            doseLogDao.clearAllLogs()
            _userProfile.value = null
            userPreferencesRepository.clearAuthToken()
        }
    }
}
