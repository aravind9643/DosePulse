package io.aravind9643.medtrack.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DoseLogDao {
    @Query("SELECT * FROM dose_logs ORDER BY dateEpochDay DESC, loggedAtEpochMillis DESC")
    fun observeAll(): Flow<List<DoseLogEntity>>

    @Query("SELECT * FROM dose_logs ORDER BY dateEpochDay DESC, loggedAtEpochMillis DESC")
    suspend fun getAllOnce(): List<DoseLogEntity>

    @Query("SELECT * FROM dose_logs WHERE dateEpochDay BETWEEN :startDay AND :endDay")
    fun observeRange(startDay: Long, endDay: Long): Flow<List<DoseLogEntity>>

    @Query("SELECT * FROM dose_logs WHERE medicationId = :medicationId AND dateEpochDay = :dateEpochDay AND timeSlot = :timeSlot LIMIT 1")
    suspend fun find(medicationId: Long, dateEpochDay: Long, timeSlot: String): DoseLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: DoseLogEntity): Long

    @Query("DELETE FROM dose_logs WHERE medicationId = :medicationId AND dateEpochDay = :dateEpochDay AND timeSlot = :timeSlot")
    suspend fun deleteSlot(medicationId: Long, dateEpochDay: Long, timeSlot: String)

    @Query("DELETE FROM dose_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM dose_logs")
    suspend fun deleteAll()
}
