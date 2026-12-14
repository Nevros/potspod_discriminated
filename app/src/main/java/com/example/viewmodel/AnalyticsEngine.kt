package com.example.viewmodel

import com.example.data.local.PotsLogEntity
import kotlin.math.max
import kotlin.math.roundToInt

enum class TimeRange(val label: String, val hours: Int) {
    ONE_HOUR("Last 1 Hr", 1),
    EIGHT_HOURS("Last 8 Hrs (Sleep)", 8),
    TWENTY_FOUR_HOURS("Last 24 Hrs", 24),
    ALL("All Logs", 9999)
}

data class TriggerCorrelation(
    val label: String,
    val count: Int,
    val avgBpm: Double?,
    val avgPressureHpa: Double?
)

data class DashboardSummary(
    val totalSavedCount: Int = 0,
    val windowCount: Int = 0,
    val latestSensor: PotsLogEntity? = null,
    val minRestingBpm: Double? = null,
    val maxWindowBpm: Double? = null,
    val avgWindowBpm: Double? = null,
    val minSpo2: Double? = null,
    val spo2DipCount: Int = 0,
    val stillAvgHrv: Double? = null,
    val minTempF: Double? = null,
    val maxTempF: Double? = null,
    val avgLyingBpm: Double? = null,
    val avgStandBpm: Double? = null,
    val standDeltaBpm: Double? = null,
    val sleepMinutes: Int = 0,
    val stillnessPercent: Int? = null,
    val uprightPercent: Int? = null,
    val turnEventsCount: Int = 0,
    val avgRespRate: Double? = null,
    val triggerEvents: List<PotsLogEntity> = emptyList(),
    val triggerCorrelations: List<TriggerCorrelation> = emptyList(),
    val chartSamples: List<PotsLogEntity> = emptyList()
)

object AnalyticsEngine {

    fun compute(
        allLogs: List<PotsLogEntity>,
        range: TimeRange,
        nowMs: Long = System.currentTimeMillis()
    ): DashboardSummary {
        if (allLogs.isEmpty()) return DashboardSummary()

        val sorted = allLogs.sortedBy { it.ts }
        val cutoff = nowMs - (range.hours.toLong() * 3_600_000L)
        val filtered = if (range == TimeRange.ALL) sorted else sorted.filter { it.ts >= cutoff }
        val sensorLogs = filtered.filter { !it.isTriggerOnly }
        val triggers = filtered.filter { it.trigger.isNotBlank() }.reversed()

        val step = max(1, filtered.size / 250)
        val chartSamples = filtered.filterIndexed { idx, r ->
            idx % step == 0 || r.trigger.isNotBlank()
        }

        if (sensorLogs.isEmpty()) {
            return DashboardSummary(
                totalSavedCount = allLogs.size,
                windowCount = filtered.size,
                triggerEvents = triggers,
                triggerCorrelations = computeTriggerCorrelations(triggers),
                chartSamples = chartSamples
            )
        }

        val latest = sensorLogs.last()
        val validBpms = sensorLogs.filter { it.bpm > 35.0 }.map { it.bpm }
        val validSpo2 = sensorLogs.filter { it.spo2 > 70.0 }.map { it.spo2 }
        val stillHrvs = sensorLogs.filter { it.still == 1 && it.hrv > 0.0 }.map { it.hrv }
        val validTemps = sensorLogs.filter { it.tempF > 50.0 }.map { it.tempF }
        val validResp = sensorLogs.filter { it.respRate > 0.0 }.map { it.respRate }

        val lyingBpms = sensorLogs.filter { it.posture == 0 && it.bpm > 35.0 }.map { it.bpm }
        val standBpms = sensorLogs.filter { it.posture == 1 && it.bpm > 35.0 }.map { it.bpm }

        val avgLie = lyingBpms.takeIf { it.isNotEmpty() }?.average()
        val avgStand = standBpms.takeIf { it.isNotEmpty() }?.average()
        val delta = if (avgLie != null && avgStand != null) avgStand - avgLie else null

        val sleepMins = sensorLogs.count { it.posture == 0 && it.still == 1 }
        val stillPct = ((sensorLogs.count { it.still == 1 }.toDouble() / sensorLogs.size) * 100.0).roundToInt()
        val uprightPct = ((sensorLogs.count { it.posture == 1 }.toDouble() / sensorLogs.size) * 100.0).roundToInt()
        val turns = sensorLogs.count { it.gyroDps >= 15.0 }
        val spo2Dips = validSpo2.count { it < 94.0 }

        return DashboardSummary(
            totalSavedCount = allLogs.size,
            windowCount = filtered.size,
            latestSensor = latest,
            minRestingBpm = validBpms.minOrNull(),
            maxWindowBpm = validBpms.maxOrNull(),
            avgWindowBpm = validBpms.takeIf { it.isNotEmpty() }?.average(),
            minSpo2 = validSpo2.minOrNull(),
            spo2DipCount = spo2Dips,
            stillAvgHrv = stillHrvs.takeIf { it.isNotEmpty() }?.average(),
            minTempF = validTemps.minOrNull(),
            maxTempF = validTemps.maxOrNull(),
            avgLyingBpm = avgLie,
            avgStandBpm = avgStand,
            standDeltaBpm = delta,
            sleepMinutes = sleepMins,
            stillnessPercent = stillPct,
            uprightPercent = uprightPct,
            turnEventsCount = turns,
            avgRespRate = validResp.takeIf { it.isNotEmpty() }?.average(),
            triggerEvents = triggers,
            triggerCorrelations = computeTriggerCorrelations(triggers),
            chartSamples = chartSamples
        )
    }

    private fun computeTriggerCorrelations(triggers: List<PotsLogEntity>): List<TriggerCorrelation> {
        if (triggers.isEmpty()) return emptyList()
        return triggers
            .groupBy { it.trigger.trim() }
            .map { (label, list) ->
                val bpms = list.filter { it.bpm > 35.0 }.map { it.bpm }
                val pressures = list.mapNotNull { it.pressure }
                TriggerCorrelation(
                    label = label,
                    count = list.size,
                    avgBpm = bpms.takeIf { it.isNotEmpty() }?.average(),
                    avgPressureHpa = pressures.takeIf { it.isNotEmpty() }?.average()
                )
            }
            .sortedByDescending { it.count }
    }
}
