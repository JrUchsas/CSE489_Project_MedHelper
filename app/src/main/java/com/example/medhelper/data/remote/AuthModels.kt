package com.example.medhelper.data.remote

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    val loginIdentifier: String,
    val password: String
)

data class RegisterRequest(
    val username: String,
    val email: String,
    val phoneNumber: String,
    val password: String
)

data class AuthResponse(
    val token: String
)

data class UserProfileDto(
    val username: String,
    val email: String,
    val phoneNumber: String
)

data class ErrorResponse(
    val msg: String
)

data class CreateMedicationRequest(
    val name: String,
    val dosage: String,
    val schedule: String,
    val stockCount: Int,
    val familyMemberId: String? = null
)

data class UpdateMedicationStockRequest(
    val stockCount: Int
)

data class UpdateMedicationRequest(
    val name: String,
    val dosage: String,
    val schedule: String,
    val stockCount: Int,
    val familyMemberId: String? = null
)

data class MedicationDto(
    @SerializedName("_id") val remoteId: String,
    val name: String,
    val dosage: String,
    val schedule: String,
    val stockCount: Int,
    val familyMemberId: String? = null
)

data class CreateFamilyMemberRequest(
    val name: String,
    val relationship: String
)

data class FamilyMemberDto(
    @SerializedName("_id") val remoteId: String,
    val name: String,
    val relationship: String
)
