package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ble.BleConnectionPhase
import com.example.ble.BlePodState
import com.example.data.weather.CurrentWeatherState
import com.example.ui.components.AlertBannerCard
import com.example.ui.components.ChartAxis
import com.example.ui.components.TelemetryChartCard
import com.example.ui.components.TelemetryMetricCard
import com.example.ui.components.TelemetrySeries
import com.example.ui.components.TimeRangeBar
import com.example.ui.theme.BatteryMint
import com.example.ui.theme.CardiacCoral
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.HrvEmerald
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedSubtitleText
import com.example.ui.theme.PostureAzure
import com.example.ui.theme.RespPink
import com.example.ui.theme.SkinAmber
import com.example.ui.theme.SleepViolet
import com.example.ui.theme.SoftSlateText
import com.example.ui.theme.Spo2Sky
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.TriggerGold
import com.example.ui.theme.WeatherTeal
import com.example.viewmodel.DashboardSummary
import com.example.viewmodel.LiveAlertBanner
import com.example.viewmodel.TimeRange
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    bleState: BlePodState,
    summary: DashboardSummary,
    weather: CurrentWeatherState,
    selectedRange: TimeRange,
    activeAlert: LiveAlertBanner?,
    onSelectRange: (TimeRange) -> Unit,
    onOpenTriggerModal: () -> Unit,
    onDeleteTrigger: (Long) -> Unit,
    onSaveCsv: () -> Unit,
    onLoadCsv: () -> Unit,
    onShareCsv: () -> Unit,
    onClearLogsRequest: () -> Unit,
    onRefreshWeather: () -> Unit,
    onDismissAlert: () -> Unit,
    onOpenChartsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latest = summary.latestSensor

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Threshold Alert Banner
        if (activeAlert != null) {
            item(key = "alert_banner") {
                AlertBannerCard(alert = activeAlert, onDismiss = onDismissAlert)
            }
        }

        // Quick Action Bar (Save CSV, Load CSV, Share, Clear)
        item(key = "csv_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickUtilityChip(
                    label = "Save CSV",
                    icon = Icons.Rounded.Download,
                    onClick = onSaveCsv,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_csv_button")
                )
                QuickUtilityChip(
                    label = "Load CSV",
                    icon = Icons.Rounded.Upload,
                    onClick = onLoadCsv,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("load_csv_button")
                )
                QuickUtilityChip(
                    label = "Share",
                    icon = Icons.Rounded.Share,
                    onClick = onShareCsv,
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("share_csv_button")
                )
                QuickUtilityChip(
                    label = "Clear",
                    icon = Icons.Rounded.DeleteOutline,
                    tint = CardiacCoral,
                    onClick = onClearLogsRequest,
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("clear_logs_button")
                )
            }
        }

        // Time Window Selector
        item(key = "range_selector") {
            TimeRangeBar(selectedRange = selectedRange, onSelect = onSelectRange)
        }

        // Row 1: Heart Rate & SpO2
        item(key = "row_hr_spo2") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val bpmText = when {
                    latest == null -> "-- BPM"
                    latest.bpm > 0 -> "${latest.bpm.roundToInt()} BPM"
                    else -> "No Contact"
                }
                val bpmSub = "Min Resting: ${summary.minRestingBpm?.roundToInt()?.toString() ?: "--"} BPM"
                TelemetryMetricCard(
                    label = "Heart Rate",
                    value = bpmText,
                    subtitle = bpmSub,
                    accentColor = CardiacCoral,
                    icon = Icons.Rounded.Favorite,
                    modifier = Modifier.weight(1f)
                )

                val spo2Text = if (latest != null && latest.spo2 > 70.0) {
                    String.format(Locale.US, "%.1f%%", latest.spo2)
                } else "--%"
                val spo2Sub = "Window Min: ${summary.minSpo2?.let { String.format(Locale.US, "%.1f%%", it) } ?: "--%"}"
                TelemetryMetricCard(
                    label = "Blood Oxygen",
                    value = spo2Text,
                    subtitle = spo2Sub,
                    accentColor = Spo2Sky,
                    icon = Icons.Rounded.WaterDrop,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Row 2: HRV & Skin Temperature
        item(key = "row_hrv_temp") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hrvText = when {
                    latest == null -> "-- ms"
                    latest.still == 1 -> "${latest.hrv.roundToInt()} ms"
                    else -> "Moving…"
                }
                val hrvSub = "Still Avg: ${summary.stillAvgHrv?.roundToInt()?.toString() ?: "--"} ms"
                TelemetryMetricCard(
                    label = "Stress (HRV)",
                    value = hrvText,
                    subtitle = hrvSub,
                    accentColor = HrvEmerald,
                    icon = Icons.Rounded.MonitorHeart,
                    modifier = Modifier.weight(1f)
                )

                val tempText = if (latest != null && latest.tempF > 50.0) {
                    String.format(Locale.US, "%.1f °F", latest.tempF)
                } else "-- °F"
                val tempSub = if (summary.minTempF != null && summary.maxTempF != null) {
                    String.format(Locale.US, "%.1f° – %.1f°F", summary.minTempF, summary.maxTempF)
                } else "Range: -- to -- °F"
                TelemetryMetricCard(
                    label = "Skin Temp",
                    value = tempText,
                    subtitle = tempSub,
                    accentColor = SkinAmber,
                    icon = Icons.Rounded.Thermostat,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Row 3: Posture & Tilt + Sleep & Stillness
        item(key = "row_posture_sleep") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val postureText = if (latest != null) {
                    "${if (latest.posture == 1) "Stand" else "Lying"} (${latest.tiltDeg.roundToInt()}°)"
                } else "--"
                val orthoSub = summary.standDeltaBpm?.let { d ->
                    val r = d.roundToInt()
                    "Stand Delta: ${if (r >= 0) "+" else ""}$r BPM"
                } ?: "Need lying + stand data"
                val orthoBadge = summary.standDeltaBpm?.let { d ->
                    if (d >= 30.0) "+30!" else null
                }
                TelemetryMetricCard(
                    label = "Posture & Tilt",
                    value = postureText,
                    subtitle = orthoSub,
                    accentColor = PostureAzure,
                    icon = Icons.Rounded.AccessibilityNew,
                    badgeText = orthoBadge,
                    modifier = Modifier.weight(1f)
                )

                val sleepVal = if (latest != null) {
                    "${summary.sleepMinutes / 60}h ${summary.sleepMinutes % 60}m"
                } else "--h --m"
                val stillSub = "Stillness: ${summary.stillnessPercent?.let { "$it%" } ?: "--%"}"
                TelemetryMetricCard(
                    label = "Sleep & Still",
                    value = sleepVal,
                    subtitle = stillSub,
                    accentColor = SleepViolet,
                    icon = Icons.Rounded.Bedtime,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Row 4: Breathing & Turns + Local Weather
        item(key = "row_resp_wx") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val respText = when {
                    latest == null -> "-- br/m"
                    latest.respRate > 0.0 -> String.format(Locale.US, "%.1f br/m", latest.respRate)
                    else -> "Active"
                }
                val gyroSub = if (latest != null) {
                    String.format(Locale.US, "Gyro Turn: %.1f °/s", latest.gyroDps)
                } else "Gyro Turn: -- °/s"
                TelemetryMetricCard(
                    label = "Breathing",
                    value = respText,
                    subtitle = gyroSub,
                    accentColor = RespPink,
                    icon = Icons.Rounded.Air,
                    modifier = Modifier.weight(1f)
                )

                val wxVal = if (weather.tempF != null && weather.humidity != null) {
                    "${weather.tempF.roundToInt()}°F | ${weather.humidity.roundToInt()}%"
                } else "--°F | --%"
                val deltaBadge = weather.pressureDelta6h?.let { dp ->
                    val sign = if (dp >= 0) "+" else ""
                    "${sign}${String.format(Locale.US, "%.1f", dp)}"
                }
                TelemetryMetricCard(
                    label = "Local Weather",
                    value = wxVal,
                    subtitle = weather.statusNote,
                    accentColor = WeatherTeal,
                    icon = Icons.Rounded.Cloud,
                    badgeText = deltaBadge,
                    onClick = onRefreshWeather,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("weather_refresh_card")
                )
            }
        }

        // Row 5: Pod Battery & On-Device Storage (Full Width)
        item(key = "battery_storage_card") {
            val batPct = latest?.bat
            val batColor = if (batPct != null && batPct <= 20) CardiacCoral else BatteryMint
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MidnightSurface)
                    .border(1.dp, SurfaceStroke, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = batColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "POD BATTERY & ON-DEVICE STORAGE",
                            style = MaterialTheme.typography.labelMedium,
                            color = SoftSlateText
                        )
                    }
                    if (bleState.rssi != null && bleState.phase != BleConnectionPhase.DISCONNECTED) {
                        Text(
                            text = "RSSI ${bleState.rssi} dBm • MTU ${bleState.negotiatedMtu}",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = SoftSlateText
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = batPct?.let { "$it%" } ?: "--%",
                        fontFamily = MonoFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = batColor
                    )
                    Text(
                        text = "${summary.totalSavedCount} total saved logs (${summary.windowCount} in view)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSubtitleText
                    )
                }
                if (batPct != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (batPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = batColor,
                        trackColor = ElevatedSurface
                    )
                }
            }
        }

        // Row 6: Marked Triggers & Symptoms Card
        item(key = "triggers_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MidnightSurface)
                    .border(1.dp, SurfaceStroke, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AddAlert,
                            contentDescription = null,
                            tint = TriggerGold,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "MARKED TRIGGERS & SYMPTOMS",
                            style = MaterialTheme.typography.labelMedium,
                            color = SoftSlateText
                        )
                    }
                    Button(
                        onClick = onOpenTriggerModal,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TriggerGold,
                            contentColor = Color(0xFF0F172A)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("card_add_trigger_button")
                    ) {
                        Text("+ Trigger", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (summary.triggerEvents.isEmpty()) {
                    Text(
                        text = "No triggers marked in this window. Tap + Trigger when you stand up, feel dizzy, or hydrate.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSlateText
                    )
                } else {
                    summary.triggerEvents.take(8).forEachIndexed { idx, event ->
                        if (idx > 0) {
                            HorizontalDivider(color = SurfaceStroke.copy(alpha = 0.6f))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(TriggerGold)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${event.time} — ${event.trigger}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFFDE047),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (event.bpm > 0) {
                                    Text(
                                        text = "${event.bpm.roundToInt()} BPM",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        color = CardiacCoral
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteTrigger(event.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete trigger marker",
                                        tint = SoftSlateText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Primary Chart Preview (Heart Rate, Arm Tilt & Triggers) + Jump to All 7 Charts
        item(key = "primary_chart_preview") {
            val d = summary.chartSamples
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TelemetryChartCard(
                    title = "1. Heart Rate (BPM), Arm Tilt (0–90°) & Triggers",
                    labels = d.map { it.time },
                    triggerNotes = d.map { it.trigger.ifBlank { null } },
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

                OutlinedButton(
                    onClick = onOpenChartsTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_all_charts_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Inspect All 7 Bio-Telemetry & Actigraphy Charts")
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuickUtilityChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MutedSubtitleText
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ElevatedSurface)
            .border(1.dp, SurfaceStroke, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
