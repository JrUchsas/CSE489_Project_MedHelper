package com.example.medhelper.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "user_prefs")

data class EmergencyCardData(
    val bloodGroup: String = "",
    val conditions: String = "",
    val allergies: String = "",
    val contactName: String = "",
    val contactPhone: String = "",
    val lockScreenEnabled: Boolean = false
)

@Singleton
class UserPreferencesRepository @Inject constructor(@ApplicationContext private val context: Context) {

    private val AUTH_TOKEN_KEY = stringPreferencesKey("auth_token")
    private val DARK_THEME_KEY = booleanPreferencesKey("dark_theme")

    private val BLOOD_GROUP_KEY = stringPreferencesKey("emergency_blood_group")
    private val CONDITIONS_KEY = stringPreferencesKey("emergency_conditions")
    private val ALLERGIES_KEY = stringPreferencesKey("emergency_allergies")
    private val CONTACT_NAME_KEY = stringPreferencesKey("emergency_contact_name")
    private val CONTACT_PHONE_KEY = stringPreferencesKey("emergency_contact_phone")
    private val LOCK_SCREEN_ENABLED_KEY = booleanPreferencesKey("emergency_lock_enabled")
    private val REDUCED_MOTION_KEY = booleanPreferencesKey("reduced_motion")
    private val SLOW_MO_KEY = booleanPreferencesKey("slow_mo_motion")
    private val LARGE_TEXT_KEY = booleanPreferencesKey("large_text_enabled")
    private val REMINDERS_ENABLED_KEY = booleanPreferencesKey("reminders_enabled")
    private val LOW_STOCK_THRESHOLD_KEY = intPreferencesKey("low_stock_threshold")
    private val DEFAULT_REFILL_AMOUNT_KEY = intPreferencesKey("default_refill_amount")

    val authToken: Flow<String?> = context.dataStore.data
        .map { preferences -> preferences[AUTH_TOKEN_KEY] }

    val darkTheme: Flow<Boolean?> = context.dataStore.data
        .map { preferences -> preferences[DARK_THEME_KEY] }

    val reducedMotion: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[REDUCED_MOTION_KEY] ?: false }

    val slowMoMotion: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[SLOW_MO_KEY] ?: false }

    val largeTextEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[LARGE_TEXT_KEY] ?: false }

    val remindersEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[REMINDERS_ENABLED_KEY] ?: true }

    val lowStockThreshold: Flow<Int> = context.dataStore.data
        .map { preferences -> preferences[LOW_STOCK_THRESHOLD_KEY] ?: 5 }

    val defaultRefillAmount: Flow<Int> = context.dataStore.data
        .map { preferences -> preferences[DEFAULT_REFILL_AMOUNT_KEY] ?: 10 }

    val emergencyCard: Flow<EmergencyCardData> = context.dataStore.data
        .map { preferences ->
            EmergencyCardData(
                bloodGroup = preferences[BLOOD_GROUP_KEY] ?: "",
                conditions = preferences[CONDITIONS_KEY] ?: "",
                allergies = preferences[ALLERGIES_KEY] ?: "",
                contactName = preferences[CONTACT_NAME_KEY] ?: "",
                contactPhone = preferences[CONTACT_PHONE_KEY] ?: "",
                lockScreenEnabled = preferences[LOCK_SCREEN_ENABLED_KEY] ?: false
            )
        }

    suspend fun saveAuthToken(token: String) {
        context.dataStore.edit { preferences ->
            preferences[AUTH_TOKEN_KEY] = token
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[DARK_THEME_KEY] = enabled
        }
    }

    suspend fun clearDarkTheme() {
        context.dataStore.edit { preferences ->
            preferences.remove(DARK_THEME_KEY)
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[REDUCED_MOTION_KEY] = enabled
        }
    }

    suspend fun setSlowMoMotion(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[SLOW_MO_KEY] = enabled
        }
    }

    suspend fun setLargeTextEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[LARGE_TEXT_KEY] = enabled
        }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[REMINDERS_ENABLED_KEY] = enabled
        }
    }

    suspend fun setLowStockThreshold(threshold: Int) {
        context.dataStore.edit { preferences ->
            preferences[LOW_STOCK_THRESHOLD_KEY] = threshold
        }
    }

    suspend fun setDefaultRefillAmount(amount: Int) {
        context.dataStore.edit { preferences ->
            preferences[DEFAULT_REFILL_AMOUNT_KEY] = amount
        }
    }

    suspend fun saveEmergencyCard(data: EmergencyCardData) {
        context.dataStore.edit { preferences ->
            preferences[BLOOD_GROUP_KEY] = data.bloodGroup
            preferences[CONDITIONS_KEY] = data.conditions
            preferences[ALLERGIES_KEY] = data.allergies
            preferences[CONTACT_NAME_KEY] = data.contactName
            preferences[CONTACT_PHONE_KEY] = data.contactPhone
            preferences[LOCK_SCREEN_ENABLED_KEY] = data.lockScreenEnabled
        }
    }

    suspend fun clearAuthToken() {
        context.dataStore.edit { preferences ->
            preferences.remove(AUTH_TOKEN_KEY)
        }
    }
}
