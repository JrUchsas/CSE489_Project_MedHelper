package com.example.medhelper.repository

import com.example.medhelper.data.UserPreferencesRepository
import com.example.medhelper.data.local.FamilyMember
import com.example.medhelper.data.local.FamilyMemberDao
import com.example.medhelper.data.local.MedicationDao
import com.example.medhelper.data.remote.ApiService
import com.example.medhelper.data.remote.CreateFamilyMemberRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FamilyRepository @Inject constructor(
    private val familyMemberDao: FamilyMemberDao,
    private val medicationDao: MedicationDao,
    private val apiService: ApiService,
    private val userPreferencesRepository: UserPreferencesRepository
) {

    fun getAllFamilyMembers(): Flow<List<FamilyMember>> = familyMemberDao.getAllFamilyMembers()

    suspend fun addFamilyMember(token: String, familyMember: FamilyMember) {
        val response = apiService.addFamilyMember(
            token,
            CreateFamilyMemberRequest(
                name = familyMember.name,
                relationship = familyMember.relationship
            )
        )
        if (response.code() == 401) {
            userPreferencesRepository.clearAuthToken()
            throw IllegalStateException("Session expired. Please log in again.")
        }
        if (!response.isSuccessful || response.body() == null) {
            throw IllegalStateException("Failed to add family member (${response.code()})")
        }
        val dto = response.body()!!
        familyMemberDao.insertFamilyMember(
            familyMember.copy(remoteId = dto.remoteId)
        )
    }

    suspend fun fetchAndCacheFamilyMembers(token: String) {
        val response = apiService.getFamilyMembers(token)
        if (response.code() == 401) {
            userPreferencesRepository.clearAuthToken()
            return
        }
        if (response.isSuccessful && response.body() != null) {
            val existingByRemote = familyMemberDao.getAllFamilyMembersSync()
                .mapNotNull { member -> member.remoteId?.let { it to member.id } }
                .toMap()

            familyMemberDao.clearAllFamilyMembers()
            response.body()!!.forEach { dto ->
                familyMemberDao.insertFamilyMember(
                    FamilyMember(
                        id = existingByRemote[dto.remoteId] ?: 0,
                        remoteId = dto.remoteId,
                        name = dto.name,
                        relationship = dto.relationship
                    )
                )
            }
        }
    }

    suspend fun deleteFamilyMember(familyMember: FamilyMember) {
        medicationDao.unlinkFamilyMember(familyMember.id)
        familyMemberDao.deleteFamilyMember(familyMember)
        val remoteId = familyMember.remoteId ?: return
        val token = userPreferencesRepository.authToken.first() ?: return
        val response = apiService.deleteFamilyMember(token, remoteId)
        if (response.code() == 401) {
            userPreferencesRepository.clearAuthToken()
        }
    }
}
