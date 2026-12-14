package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Exact telemetry & trigger record matching the potspod.html schema and 20-column CSV format.
 */
@Entity(
    tableName = "pots_logs",
    indices = [Index(value = ["ts"])]
)
data class PotsLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ts: Long,
    val time: String,
    val isTriggerOnly: Boolean = false,
    val trigger: String = "",
    val bpm: Double = 0.0,
    val hrv: Double = 0.0,
    val spo2: Double = 0.0,
    val still: Int = 1,
    val tempF: Double = 0.0,
    val posture: Int = 0, // 0 = Lying, 1 = Stand/Upright
    val tiltDeg: Double = 0.0,
    val motion: Double = 0.0,
    val gyroDps: Double = 0.0,
    val respRate: Double = 0.0,
    val ax: Double = 0.0,
    val ay: Double = 0.0,
    val az: Double = 0.0,
    val bat: Int = 0,
    val outTempF: Double? = null,
    val humidity: Double? = null,
    val pressure: Double? = null
)

/**
 * Saved summary of a completed Guided Orthostatic / Active Stand Test.
 */
@Entity(
    tableName = "stand_tests",
    indices = [Index(value = ["startedAtTs"])]
)
data class StandTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtTs: Long,
    val baselineAvgBpm: Double,
    val peakStandingBpm: Double,
    val maxDeltaBpm: Double,
    val min1Bpm: Double?,
    val min3Bpm: Double?,
    val min5Bpm: Double?,
    val min10Bpm: Double?,
    val sustained30Plus: Boolean,
    val durationSec: Int,
    val notes: String = ""
)
