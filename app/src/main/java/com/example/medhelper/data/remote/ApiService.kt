package com.example.medhelper.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface ApiService {

    @POST("api/auth/register")
    suspend fun registerUser(@Body request: RegisterRequest): Response<AuthResponse>

    @POST("api/auth/login")
    suspend fun loginUser(@Body request: LoginRequest): Response<AuthResponse>

    @GET("api/auth/me")
    suspend fun getProfile(@Header("x-auth-token") token: String): Response<UserProfileDto>

    @POST("api/medications")
    suspend fun addMedication(
        @Header("x-auth-token") token: String,
        @Body medication: CreateMedicationRequest
    ): Response<MedicationDto>

    @GET("api/medications")
    suspend fun getMedications(@Header("x-auth-token") token: String): Response<List<MedicationDto>>

    @PUT("api/medications/{id}")
    suspend fun updateMedicationStock(
        @Header("x-auth-token") token: String,
        @Path("id") id: String,
        @Body request: UpdateMedicationStockRequest
    ): Response<MedicationDto>

    @PUT("api/medications/{id}")
    suspend fun updateMedication(
        @Header("x-auth-token") token: String,
        @Path("id") id: String,
        @Body request: UpdateMedicationRequest
    ): Response<MedicationDto>

    @DELETE("api/medications/{id}")
    suspend fun deleteMedication(
        @Header("x-auth-token") token: String,
        @Path("id") id: String
    ): Response<Unit>

    @POST("api/family")
    suspend fun addFamilyMember(
        @Header("x-auth-token") token: String,
        @Body familyMember: CreateFamilyMemberRequest
    ): Response<FamilyMemberDto>

    @GET("api/family")
    suspend fun getFamilyMembers(@Header("x-auth-token") token: String): Response<List<FamilyMemberDto>>

    @DELETE("api/family/{id}")
    suspend fun deleteFamilyMember(
        @Header("x-auth-token") token: String,
        @Path("id") id: String
    ): Response<Unit>
}
