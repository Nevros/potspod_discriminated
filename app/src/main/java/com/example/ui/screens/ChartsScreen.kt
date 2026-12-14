package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.components.ChartAxis
import com.example.ui.components.TelemetryChartCard
import com.example.ui.components.TelemetrySeries
import com.example.ui.components.TimeRangeBar
import com.example.ui.theme.BatteryMint
import com.example.ui.theme.CardiacCoral
import com.example.ui.theme.GyroOrange
import com.example.ui.theme.HrvEmerald
import com.example.ui.theme.MotionOrchid
import com.example.ui.theme.OutdoorRose
import com.example.ui.theme.PostureAzure
import com.example.ui.theme.RespPink
import com.example.ui.theme.SkinAmber
import com.example.ui.theme.SoftSlateText
import com.example.ui.theme.Spo2Sky
import com.example.ui.theme.TriggerGold
import com.example.ui.theme.WeatherTeal
import com.example.viewmodel.DashboardSummary
import com.example.viewmodel.TimeRange

@Composable
fun ChartsScreen(
    summary: DashboardSummary,
    selectedRange: TimeRange,
    onSelectRange: (TimeRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val d = summary.chartSamples
    val labels = d.map { it.time }
    val triggerNotes = d.map { it.trigger.ifBlank { null } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "charts_range_bar") {
            TimeRangeBar(selectedRange = selectedRange, onSelect = onSelectRange)
        }

        item(key = "charts_tip") {
            Text(
                text = "Drag or tap across any graph to scrub exact timestamped readings (${d.size} plotted points).",
                style = MaterialTheme.typography.bodySmall,
                color = SoftSlateText
            )
        }

        // Chart 1: Heart Rate, Arm Tilt & Triggers
        item(key = "chart_1") {
            TelemetryChartCard(
                title = "1. Heart Rate (BPM), Arm Tilt (0–90°) & Marked Triggers",
                labels = labels,
                triggerNotes = triggerNotes,
                seriesList = listOf(
                    TelemetrySeries(
                        label = "BPM",
                        values = d.map { if (!it.isTriggerOnly && it.bpm > 0) it.bpm else null },
                        color = CardiacCoral,
                        axis = ChartAxis.LEFT,
                        unit = " BPM"
                    ),
                    TelemetrySeries(
                        label = "Arm Tilt (0-90°)",
                        values = d.map { if (!it.isTriggerOnly) it.tiltDeg else null },
                        color = PostureAzure,
                        axis = ChartAxis.RIGHT,
                        fillArea = true,
                        unit = "°"
                    ),
                    TelemetrySeries(
                        label = "Trigger Event",
                        values = d.map { if (it.trigger.isNotBlank()) (if (it.bpm > 0) it.bpm else 80.0) else null },
                        color = TriggerGold,
                        axis = ChartAxis.LEFT,
                        isTriggerMarker = true
                    )
                ),
                rightRange = 0.0 to 90.0
            )
        }

        // Chart 2: HRV & SpO2
        item(key = "chart_2") {
            TelemetryChartCard(
                title = "2. Stress / HRV (ms) & Blood Oxygen SpO2 (%)",
                labels = labels,
                triggerNotes = triggerNotes,
                seriesList = listOf(
                    TelemetrySeries(
                        label = "HRV (ms)",
                        values = d.map { if (!it.isTriggerOnly && it.still == 1 && it.hrv > 0) it.hrv else null },
                        color = HrvEmerald,
                        axis = ChartAxis.LEFT,
                        unit = " ms"
                    ),
                    TelemetrySeries(
                        label = "SpO2 (%)",
                        values = d.map { if (!it.isTriggerOnly && it.spo2 > 70) it.spo2 else null },
                        color = Spo2Sky,
                        axis = ChartAxis.RIGHT,
                        unit = "%"
                    )
                ),
                rightRange = 88.0 to 100.0
            )
        }

        // Chart 3: Skin Temperature & Respiratory Rate
        item(key = "chart_3") {
            TelemetryChartCard(
                title = "3. Skin Temperature (°F) & Overnight Respiratory Rate",
                labels = labels,
                triggerNotes = triggerNotes,
                seriesList = listOf(
                    TelemetrySeries(
                        label = "Skin Temp (°F)",
                        values = d.map { if (!it.isTriggerOnly && it.tempF > 50) it.tempF else null },
                        color = SkinAmber,
                        axis = ChartAxis.LEFT,
                        unit = "°F"
                    ),
                    TelemetrySeries(
                        label = "Breaths/Min",
                        values = d.map { if (!it.isTriggerOnly && it.respRate > 0) it.respRate else null },
                        color = RespPink,
                        axis = ChartAxis.RIGHT,
                        unit = " br/m"
                    )
                ),
                rightRange = 6.0 to 30.0
            )
        }

        // Chart 4: 6-Axis Sleep Actigraphy (Linear Motion & Gyro Turn Rate)
        item(key = "chart_4") {
            TelemetryChartCard(
                title = "4. 6-Axis Sleep Actigraphy: Motion (m/s²) & Gyro (°/s)",
                labels = labels,
                triggerNotes = triggerNotes,
                seriesList = listOf(
                    TelemetrySeries(
                        label = "Accel Motion (m/s²)",
                        values = d.map { if (!it.isTriggerOnly) it.motion else null },
                        color = MotionOrchid,
                        axis = ChartAxis.LEFT,
                        fillArea = true,
                        unit = " m/s²"
                    ),
                    TelemetrySeries(
                        label = "Gyro Turn (°/s)",
                        values = d.map { if (!it.isTriggerOnly) it.gyroDps else null },
                        color = GyroOrange,
                        axis = ChartAxis.RIGHT,
                        unit = " °/s"
                    )
                ),
                leftBeginAtZero = true,
                rightBeginAtZero = true
            )
        }

        // Chart 5: 3-Axis Sleep Orientation Vectors (X, Y, Z)
        item(key = "chart_5") {
            TelemetryChartCard(
                title = "5. 3-Axis Sleep Orientation Vectors (X, Y, Z Gravity m/s²)",
                labels = labels,
                triggerNotes = triggerNotes,
                seriesList = listOf(
                    TelemetrySeries(
                        label = "Accel X",
                        values = d.map { if (!it.isTriggerOnly) it.ax else null },
                        color = CardiacCoral,
                        axis = ChartAxis.LEFT,
                        unit = ""
                    ),
                    TelemetrySeries(
                        label = "Accel Y",
                        values = d.map { if (!it.isTriggerOnly) it.ay else null },
                        color = BatteryMint,
                        axis = ChartAxis.LEFT,
                        unit = ""
                    ),
                    TelemetrySeries(
                        label = "Accel Z",
                        values = d.map { if (!it.isTriggerOnly) it.az else null },
                        color = Spo2Sky,
                        axis = ChartAxis.LEFT,
                        unit = ""
                    )
                ),
                leftRange = -11.0 to 11.0
            )
        }

        // Chart 6: Local Weather Triggers (Barometric Pressure & Outdoor Temp)
        item(key = "chart_6") {
            TelemetryChartCard(
                title = "6. Local Weather Triggers: Pressure (hPa) & Outdoor Temp (°F)",
                labels = labels,
                triggerNotes = triggerNotes,
                seriesList = listOf(
                    TelemetrySeries(
                        label = "Pressure (hPa)",
                        values = d.map { it.pressure },
                        color = WeatherTeal,
                        axis = ChartAxis.LEFT,
                        unit = " hPa"
                    ),
                    TelemetrySeries(
                        label = "Outdoor Temp (°F)",
                        values = d.map { it.outTempF },
                        color = OutdoorRose,
                        axis = ChartAxis.RIGHT,
                        unit = "°F"
                    )
                )
            )
        }

        // Chart 7: Pod Battery Level (%)
        item(key = "chart_7") {
            TelemetryChartCard(
                title = "7. Pod Battery Level (%)",
                labels = labels,
                triggerNotes = triggerNotes,
                seriesList = listOf(
                    TelemetrySeries(
                        label = "Battery %",
                        values = d.map { if (!it.isTriggerOnly) it.bat.toDouble() else null },
                        color = BatteryMint,
                        axis = ChartAxis.LEFT,
                        fillArea = true,
                        unit = "%"
                    )
                ),
                leftRange = 0.0 to 100.0
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
