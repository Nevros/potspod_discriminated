package com.example.data.repository

import com.example.data.local.PotsLogDao
import com.example.data.local.PotsLogEntity
import com.example.data.local.StandTestEntity
import com.example.data.weather.WeatherRepository
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PotsLabRepository(
    private val dao: PotsLogDao,
    private val weatherRepository: WeatherRepository
) {
    val allLogs: Flow<List<PotsLogEntity>> = dao.observeAllLogs()
    val totalLogCount: Flow<Int> = dao.observeLogCount()
    val standTests: Flow<List<StandTestEntity>> = dao.observeStandTests()

    suspend fun getAllLogsSnapshot(): List<PotsLogEntity> = dao.getAllLogsSnapshot()

    suspend fun insertTelemetryLog(log: PotsLogEntity): Long {
        val wx = if (log.pressure == null) weatherRepository.lookupForTimestamp(log.ts) else null
        val enriched = if (wx != null) {
            log.copy(
                outTempF = wx.outTempF,
                humidity = wx.humidity,
                pressure = wx.pressure
            )
        } else {
            log
        }
        return dao.insertLog(enriched)
    }

    suspend fun insertTriggerMarker(
        note: String,
        latestSensorBpm: Double,
        latestBattery: Int
    ): Long {
        val now = System.currentTimeMillis()
        val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(now))
        val wx = weatherRepository.lookupForTimestamp(now)
        val entry = PotsLogEntity(
            ts = now,
            time = timeStr,
            isTriggerOnly = true,
            trigger = note.trim(),
            bpm = latestSensorBpm,
            still = 1,
            bat = latestBattery,
            outTempF = wx?.outTempF,
            humidity = wx?.humidity,
            pressure = wx?.pressure
        )
        return dao.insertLog(entry)
    }

    suspend fun importLogs(logs: List<PotsLogEntity>): Int {
        if (logs.isEmpty()) return 0
        val enriched = logs.map { log ->
            if (log.pressure == null) {
                val wx = weatherRepository.lookupForTimestamp(log.ts)
                if (wx != null) {
                    log.copy(outTempF = wx.outTempF, humidity = wx.humidity, pressure = wx.pressure)
                } else {
                    log
                }
            } else {
                log
            }
        }
        dao.insertLogs(enriched)
        return enriched.size
    }

    suspend fun backfillMissingWeather(): Int {
        val missing = dao.getLogsMissingWeather()
        if (missing.isEmpty()) return 0
        val toUpdate = mutableListOf<PotsLogEntity>()
        for (log in missing) {
            val wx = weatherRepository.lookupForTimestamp(log.ts)
            if (wx != null) {
                toUpdate.add(
                    log.copy(
                        outTempF = wx.outTempF,
                        humidity = wx.humidity,
                        pressure = wx.pressure
                    )
                )
            }
        }
        if (toUpdate.isNotEmpty()) {
            dao.updateLogs(toUpdate)
        }
        return toUpdate.size
    }

    suspend fun deleteLogById(id: Long) = dao.deleteLogById(id)

    suspend fun clearAllLogs() = dao.clearAllLogs()

    suspend fun saveStandTest(test: StandTestEntity): Long = dao.insertStandTest(test)

    suspend fun deleteStandTest(id: Long) = dao.deleteStandTest(id)
}
