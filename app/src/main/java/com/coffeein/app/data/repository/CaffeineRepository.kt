package com.coffeein.app.data.repository

import com.coffeein.app.data.local.IntakeDao
import com.coffeein.app.data.local.IntakeEntity
import com.coffeein.app.data.local.UserProfileDataStore
import com.coffeein.app.domain.model.CaffeineIntake
import com.coffeein.app.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CaffeineRepository(
    private val intakeDao: IntakeDao,
    private val profileDataStore: UserProfileDataStore
) {
    val allIntakesFlow: Flow<List<CaffeineIntake>> =
        intakeDao.observeAllDesc().map { list -> list.map { it.toDomain() } }

    val userProfileFlow: Flow<UserProfile> = profileDataStore.profileFlow

    suspend fun addIntake(intake: CaffeineIntake): Long {
        return intakeDao.insert(IntakeEntity.fromDomain(intake.copy(id = 0L)))
    }

    suspend fun updateIntake(intake: CaffeineIntake) {
        intakeDao.update(IntakeEntity.fromDomain(intake))
    }

    suspend fun deleteIntake(id: Long) {
        intakeDao.deleteById(id)
    }

    suspend fun clearAllIntakes() {
        intakeDao.deleteAll()
    }

    suspend fun saveProfile(profile: UserProfile) {
        updateProfile { profile }
    }

    suspend fun updateProfile(transform: (UserProfile) -> UserProfile) {
        profileDataStore.updateProfile(transform)
    }

    suspend fun resetProfileToDefaults() {
        profileDataStore.resetToDefaults()
    }
}
