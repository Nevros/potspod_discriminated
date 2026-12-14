package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.weather.CurrentWeatherState
import com.example.ui.components.TimeRangeBar
import com.example.ui.theme.BatteryMint
import com.example.ui.theme.CardiacCoral
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.HrvEmerald
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedSubtitleText
import com.example.ui.theme.PostureAzure
import com.example.ui.theme.SleepViolet
import com.example.ui.theme.SoftSlateText
import com.example.ui.theme.Spo2Sky
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.TriggerGold
import com.example.ui.theme.WeatherTeal
import com.example.viewmodel.DashboardSummary
import com.example.viewmodel.TimeRange
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(
    summary: DashboardSummary,
    weather: CurrentWeatherState,
    selectedRange: TimeRange,
    onSelectRange: (TimeRange) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "insights_range") {
            TimeRangeBar(selectedRange = selectedRange, onSelect = onSelectRange)
        }

        // 1. Orthostatic & Posture Telemetry Breakdown
        item(key = "insight_orthostatic") {
            InsightCardContainer(
                title = "Orthostatic & Posture Response",
                icon = Icons.Rounded.AccessibilityNew,
                accent = PostureAzure
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatColumn(
                        label = "Lying Avg",
                        value = summary.avgLyingBpm?.let { "${it.roundToInt()} BPM" } ?: "--",
                        color = PostureAzure,
                        modifier = Modifier.weight(1f)
                    )
                    StatColumn(
                        label = "Standing Avg",
                        value = summary.avgStandBpm?.let { "${it.roundToInt()} BPM" } ?: "--",
                        color = CardiacCoral,
                        modifier = Modifier.weight(1f)
                    )
                    val delta = summary.standDeltaBpm
                    StatColumn(
                        label = "Stand Jump",
                        value = delta?.let {
                            val r = it.roundToInt()
                            "${if (r >= 0) "+" else ""}$r BPM"
                        } ?: "--",
                        color = if ((delta ?: 0.0) >= 30.0) TriggerGold else HrvEmerald,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (summary.uprightPercent != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val uprightPct = summary.uprightPercent
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Upright Time: $uprightPct%", style = MaterialTheme.typography.bodySmall, color = MutedSubtitleText)
                        Text("Lying Time: ${100 - uprightPct}%", style = MaterialTheme.typography.bodySmall, color = SoftSlateText)
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { (uprightPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = PostureAzure,
                        trackColor = SleepViolet.copy(alpha = 0.4f)
                    )
                }
            }
        }

        // 2. Barometric Pressure & Weather Flare Watch
        item(key = "insight_weather") {
            InsightCardContainer(
                title = "Barometric Pressure Shift Watch",
                icon = Icons.Rounded.Cloud,
                accent = WeatherTeal
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatColumn(
                        label = "Current",
                        value = weather.pressureHpa?.let { String.format(Locale.US, "%.1f hPa", it) } ?: "--",
                        color = WeatherTeal,
                        modifier = Modifier.weight(1f)
                    )
                    val d6 = weather.pressureDelta6h
                    StatColumn(
                        label = "6h Shift",
                        value = d6?.let { "${if (it >= 0) "+" else ""}${String.format(Locale.US, "%.1f", it)}" } ?: "--",
                        color = if ((d6 ?: 0.0) <= -3.0) TriggerGold else MutedSubtitleText,
                        modifier = Modifier.weight(1f)
                    )
                    val d24 = weather.pressureDelta24h
                    StatColumn(
                        label = "24h Shift",
                        value = d24?.let { "${if (it >= 0) "+" else ""}${String.format(Locale.US, "%.1f", it)}" } ?: "--",
                        color = if ((d24 ?: 0.0) <= -5.0) CardiacCoral else MutedSubtitleText,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val pressureMessage = when {
                    weather.pressureHpa == null -> "Enable location on the Live Lab weather card to track barometric pressure drops alongside symptoms."
                    (weather.pressureDelta6h ?: 0.0) <= -3.0 || (weather.pressureDelta24h ?: 0.0) <= -5.0 ->
                        "Notable barometric pressure drop detected. Rapid pressure falls are commonly associated with POTS flares — consider extra hydration and electrolytes."
                    else ->
                        "Barometric pressure is relatively steady over the last 6–24 hours."
                }
                Text(
                    text = pressureMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSlateText
                )
            }
        }

        // 3. Sleep & 6-Axis Actigraphy Summary
        item(key = "insight_sleep") {
            InsightCardContainer(
                title = "Sleep, Stillness & Overnight SpO2",
                icon = Icons.Rounded.Bedtime,
                accent = SleepViolet
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatColumn(
                        label = "Still Sleep",
                        value = "${summary.sleepMinutes / 60}h ${summary.sleepMinutes % 60}m",
                        color = SleepViolet,
                        modifier = Modifier.weight(1f)
                    )
                    StatColumn(
                        label = "Turns (≥15°/s)",
                        value = "${summary.turnEventsCount}",
                        color = TriggerGold,
                        modifier = Modifier.weight(1f)
                    )
                    StatColumn(
                        label = "SpO2 <94%",
                        value = "${summary.spo2DipCount}",
                        color = if (summary.spo2DipCount > 0) CardiacCoral else Spo2Sky,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatColumn(
                        label = "Still HRV Avg",
                        value = summary.stillAvgHrv?.let { "${it.roundToInt()} ms" } ?: "--",
                        color = HrvEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    StatColumn(
                        label = "Avg Resp Rate",
                        value = summary.avgRespRate?.let { String.format(Locale.US, "%.1f br/m", it) } ?: "--",
                        color = MutedSubtitleText,
                        modifier = Modifier.weight(1f)
                    )
                    StatColumn(
                        label = "BPM Range",
                        value = if (summary.minRestingBpm != null && summary.maxWindowBpm != null) {
                            "${summary.minRestingBpm.roundToInt()}–${summary.maxWindowBpm.roundToInt()}"
                        } else "--",
                        color = BatteryMint,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Symptom & Trigger Correlations
        item(key = "insight_triggers") {
            InsightCardContainer(
                title = "Trigger & Symptom Correlations",
                icon = Icons.Rounded.Insights,
                accent = TriggerGold
            ) {
                if (summary.triggerCorrelations.isEmpty()) {
                    Text(
                        text = "No trigger markers recorded in this time window. Log triggers as symptoms appear to see average heart rate and barometric pressure per symptom.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSlateText
                    )
                } else {
                    summary.triggerCorrelations.forEachIndexed { idx, corr ->
                        if (idx > 0) {
                            HorizontalDivider(
                                color = SurfaceStroke.copy(alpha = 0.6f),
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = corr.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFFDE047)
                                )
                                Text(
                                    text = "${corr.count} logged ${if (corr.count == 1) "time" else "times"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftSlateText
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = corr.avgBpm?.let { "Avg ${it.roundToInt()} BPM" } ?: "-- BPM",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CardiacCoral
                                )
                                corr.avgPressureHpa?.let { p ->
                                    Text(
                                        text = String.format(Locale.US, "%.1f hPa", p),
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        color = WeatherTeal
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun InsightCardContainer(
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MidnightSurface)
            .border(1.dp, SurfaceStroke, RoundedCornerShape(16.dp))
            .padding(15.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun StatColumn(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ElevatedSurface)
            .padding(vertical = 8.dp, horizontal = 8.dp)
    ) {
        Text(text = label.uppercase(), style = MaterialTheme.typography.labelSmall, color = SoftSlateText)
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = color
        )
    }
}
