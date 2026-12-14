package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PotsLogDao {
    @Query("SELECT * FROM pots_logs ORDER BY ts ASC")
    fun observeAllLogs(): Flow<List<PotsLogEntity>>

    @Query("SELECT * FROM pots_logs ORDER BY ts ASC")
    suspend fun getAllLogsSnapshot(): List<PotsLogEntity>

    @Query("SELECT * FROM pots_logs WHERE pressure IS NULL")
    suspend fun getLogsMissingWeather(): List<PotsLogEntity>

    @Query("SELECT * FROM pots_logs WHERE isTriggerOnly = 0 ORDER BY ts DESC LIMIT 1")
    suspend fun getLatestSensorLog(): PotsLogEntity?

    @Query("SELECT COUNT(*) FROM pots_logs")
    fun observeLogCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: PotsLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<PotsLogEntity>)

    @Update
    suspend fun updateLogs(logs: List<PotsLogEntity>)

    @Query("DELETE FROM pots_logs WHERE id = :id")
    suspend fun deleteLogById(id: Long)

    @Query("DELETE FROM pots_logs")
    suspend fun clearAllLogs()

    // Stand Tests
    @Query("SELECT * FROM stand_tests ORDER BY startedAtTs DESC")
    fun observeStandTests(): Flow<List<StandTestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStandTest(test: StandTestEntity): Long

    @Query("DELETE FROM stand_tests WHERE id = :id")
    suspend fun deleteStandTest(id: Long)
}
