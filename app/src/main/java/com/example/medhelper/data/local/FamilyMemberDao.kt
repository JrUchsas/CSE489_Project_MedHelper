package com.example.medhelper.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FamilyMemberDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFamilyMember(familyMember: FamilyMember): Long

    @Query("SELECT * FROM family_members")
    fun getAllFamilyMembers(): Flow<List<FamilyMember>>

    @Query("SELECT * FROM family_members")
    suspend fun getAllFamilyMembersSync(): List<FamilyMember>

    @Query("SELECT * FROM family_members WHERE id = :id LIMIT 1")
    suspend fun getFamilyMemberById(id: Int): FamilyMember?

    @Query("DELETE FROM family_members")
    suspend fun clearAllFamilyMembers()

    @Delete
    suspend fun deleteFamilyMember(familyMember: FamilyMember)
}
