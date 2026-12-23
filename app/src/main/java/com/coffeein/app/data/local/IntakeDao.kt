package com.coffeein.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface IntakeDao {

    @Query("SELECT * FROM caffeine_intakes ORDER BY timestampEpochMillis DESC")
    fun observeAllDesc(): Flow<List<IntakeEntity>>

    @Query("SELECT * FROM caffeine_intakes WHERE timestampEpochMillis >= :sinceMillis ORDER BY timestampEpochMillis ASC")
    fun observeSinceAsc(sinceMillis: Long): Flow<List<IntakeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: IntakeEntity): Long

    @Update
    suspend fun update(entity: IntakeEntity)

    @Query("DELETE FROM caffeine_intakes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM caffeine_intakes")
    suspend fun deleteAll()
}
