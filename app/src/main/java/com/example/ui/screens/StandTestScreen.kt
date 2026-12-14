package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ble.BleConnectionPhase
import com.example.ble.BlePodState
import com.example.data.local.StandTestEntity
import com.example.ui.theme.ActiveRangeCyan
import com.example.ui.theme.BatteryMint
import com.example.ui.theme.CardiacCoral
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.HrvEmerald
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedSubtitleText
import com.example.ui.theme.PostureAzure
import com.example.ui.theme.SoftSlateText
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.TriggerGold
import com.example.viewmodel.StandTestPhase
import com.example.viewmodel.StandTestUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StandTestScreen(
    bleState: BlePodState,
    standTest: StandTestUiState,
    history: List<StandTestEntity>,
    onSetBaselineMinutes: (Int) -> Unit,
    onStartTest: () -> Unit,
    onStandUpNow: () -> Unit,
    onFinishAndSave: () -> Unit,
    onReset: () -> Unit,
    onDeleteHistory: (Long) -> Unit,
    onConnectPod: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPodConnected = bleState.phase == BleConnectionPhase.CONNECTED_LIVE ||
        bleState.phase == BleConnectionPhase.SYNCING_BACKLOG

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "stand_test_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MidnightSurface)
                    .border(1.dp, SurfaceStroke, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AccessibilityNew,
                        contentDescription = null,
                        tint = PostureAzure,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Guided 10-Min Active Stand Test",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Measures lying baseline heart rate from laurs_pots_pod, then tracks your 1, 3, 5, and 10-minute standing response and +30 BPM delta. Informational log only — not a medical diagnosis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSlateText
                )

                if (!isPodConnected) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(TriggerGold.copy(alpha = 0.14f))
                            .border(1.dp, TriggerGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pod disconnected. Connect for live BPM.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TriggerGold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onConnectPod,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("stand_test_connect_btn")
                        ) {
                            Icon(Icons.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Connect", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Main Interactive Test Console
        item(key = "stand_test_console") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MidnightSurface)
                    .border(1.dp, SurfaceStroke, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Phase badge & Timer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val phaseTitle = when (standTest.phase) {
                        StandTestPhase.IDLE -> "READY TO START"
                        StandTestPhase.LYING_BASELINE -> "STEP 1: LIE FLAT & RELAX"
                        StandTestPhase.READY_TO_STAND -> "STEP 2: STAND UP NOW"
                        StandTestPhase.STANDING_ACTIVE -> "STEP 3: STAND STILL"
                        StandTestPhase.COMPLETED -> "TEST COMPLETE"
                    }
                    val phaseColor = when (standTest.phase) {
                        StandTestPhase.IDLE -> SoftSlateText
                        StandTestPhase.LYING_BASELINE -> PostureAzure
                        StandTestPhase.READY_TO_STAND -> TriggerGold
                        StandTestPhase.STANDING_ACTIVE -> CardiacCoral
                        StandTestPhase.COMPLETED -> BatteryMint
                    }
                    Text(
                        text = phaseTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = phaseColor
                    )
                    Text(
                        text = formatTimer(standTest.elapsedSec),
                        fontFamily = MonoFontFamily,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Progress bar during active phases
                if (standTest.phase == StandTestPhase.LYING_BASELINE || standTest.phase == StandTestPhase.STANDING_ACTIVE) {
                    val totalTarget = if (standTest.phase == StandTestPhase.LYING_BASELINE) {
                        standTest.baselineDurationSec.coerceAtLeast(1)
                    } else 600
                    LinearProgressIndicator(
                        progress = { (standTest.elapsedSec.toFloat() / totalTarget).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (standTest.phase == StandTestPhase.LYING_BASELINE) PostureAzure else CardiacCoral,
                        trackColor = ElevatedSurface
                    )
                }

                // Baseline duration selector in IDLE
                if (standTest.phase == StandTestPhase.IDLE) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Lying Baseline Duration",
                            style = MaterialTheme.typography.labelMedium,
                            color = SoftSlateText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 3, 5).forEach { mins ->
                                FilterChip(
                                    selected = standTest.baselineDurationSec == mins * 60,
                                    onClick = { onSetBaselineMinutes(mins) },
                                    label = { Text("$mins min") }
                                )
                            }
                        }
                    }
                }

                // Live Telemetry Readouts Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StandMetricTile(
                        label = "Baseline",
                        value = standTest.baselineAvgBpm?.let { "${it.roundToInt()} BPM" } ?: "--",
                        color = PostureAzure,
                        modifier = Modifier.weight(1f)
                    )
                    StandMetricTile(
                        label = "Live BPM",
                        value = standTest.currentBpm?.let { "${it.roundToInt()} BPM" } ?: "--",
                        color = CardiacCoral,
                        modifier = Modifier.weight(1f)
                    )
                    val deltaVal = standTest.currentDeltaBpm ?: standTest.maxDeltaBpm
                    val deltaColor = if ((deltaVal ?: 0.0) >= 30.0) TriggerGold else HrvEmerald
                    StandMetricTile(
                        label = "Stand Δ",
                        value = deltaVal?.let {
                            val r = it.roundToInt()
                            "${if (r >= 0) "+" else ""}$r"
                        } ?: "--",
                        color = deltaColor,
                        modifier = Modifier.weight(1f)
                    )
                }

                // 1m / 3m / 5m / 10m Checkpoints
                if (standTest.phase == StandTestPhase.STANDING_ACTIVE || standTest.phase == StandTestPhase.COMPLETED) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CheckpointChip("1m", standTest.min1Bpm, Modifier.weight(1f))
                        CheckpointChip("3m", standTest.min3Bpm, Modifier.weight(1f))
                        CheckpointChip("5m", standTest.min5Bpm, Modifier.weight(1f))
                        CheckpointChip("10m", standTest.min10Bpm, Modifier.weight(1f))
                    }
                    if (standTest.sustained30PlusSec > 0) {
                        Text(
                            text = "Time at ≥ +30 BPM jump: ${formatTimer(standTest.sustained30PlusSec)}  •  Peak: ${standTest.peakStandingBpm?.roundToInt() ?: "--"} BPM",
                            style = MaterialTheme.typography.bodySmall,
                            color = TriggerGold
                        )
                    }
                }

                // Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (standTest.phase) {
                        StandTestPhase.IDLE -> {
                            Button(
                                onClick = onStartTest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("start_stand_test_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ActiveRangeCyan,
                                    contentColor = Color(0xFF04131E)
                                )
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start Lying Baseline", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        StandTestPhase.LYING_BASELINE -> {
                            OutlinedButton(
                                onClick = onReset,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = onStandUpNow,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(48.dp)
                                    .testTag("stand_up_now_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TriggerGold,
                                    contentColor = Color(0xFF0F172A)
                                )
                            ) {
                                Text("Skip & Stand Up")
                            }
                        }

                        StandTestPhase.READY_TO_STAND -> {
                            Button(
                                onClick = onStandUpNow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("confirm_stood_up_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TriggerGold,
                                    contentColor = Color(0xFF0F172A)
                                )
                            ) {
                                Icon(Icons.Rounded.AccessibilityNew, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("I Stood Up — Start 10-Min Timer")
                            }
                        }

                        StandTestPhase.STANDING_ACTIVE -> {
                            OutlinedButton(
                                onClick = onReset,
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(48.dp)
                            ) {
                                Text("Discard")
                            }
                            Button(
                                onClick = onFinishAndSave,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(48.dp)
                                    .testTag("finish_stand_test_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BatteryMint,
                                    contentColor = Color(0xFF042014)
                                )
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Stop & Save Test")
                            }
                        }

                        StandTestPhase.COMPLETED -> {
                            Button(
                                onClick = onReset,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Stand Test")
                            }
                        }
                    }
                }
            }
        }

        // Saved Stand Test History
        item(key = "history_title") {
            Text(
                text = "SAVED STAND TESTS (${history.size})",
                style = MaterialTheme.typography.labelMedium,
                color = SoftSlateText,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (history.isEmpty()) {
            item(key = "history_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MidnightSurface)
                        .border(1.dp, SurfaceStroke, RoundedCornerShape(14.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "No saved stand tests yet. Complete a test while wearing laurs_pots_pod to record your baseline-to-standing BPM response.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSlateText
                    )
                }
            }
        } else {
            items(history, key = { it.id }) { item ->
                StandTestHistoryCard(item = item, onDelete = { onDeleteHistory(item.id) })
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun StandMetricTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ElevatedSurface)
            .border(1.dp, SurfaceStroke, RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label.uppercase(), style = MaterialTheme.typography.labelSmall, color = SoftSlateText)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = color
        )
    }
}

@Composable
private fun CheckpointChip(label: String, bpm: Double?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ElevatedSurface)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SoftSlateText)
        Text(
            text = bpm?.roundToInt()?.toString() ?: "--",
            fontFamily = MonoFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (bpm != null) CardiacCoral else SoftSlateText
        )
    }
}

@Composable
private fun StandTestHistoryCard(item: StandTestEntity, onDelete: () -> Unit) {
    val dateFmt = SimpleDateFormat("MMM d, hh:mm a", Locale.getDefault())
    val deltaInt = item.maxDeltaBpm.roundToInt()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MidnightSurface)
            .border(1.dp, SurfaceStroke, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = dateFmt.format(Date(item.startedAtTs)),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (item.sustained30Plus) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(TriggerGold.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TriggerGold, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("≥ +30 BPM", fontFamily = MonoFontFamily, fontSize = 10.sp, color = TriggerGold)
                    }
                }
            }
            Text(
                text = "Lying ${item.baselineAvgBpm.roundToInt()} → Peak ${item.peakStandingBpm.roundToInt()} BPM (${if (deltaInt >= 0) "+" else ""}$deltaInt BPM) • ${formatTimer(item.durationSec)}",
                fontFamily = MonoFontFamily,
                fontSize = 12.sp,
                color = MutedSubtitleText
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete saved stand test", tint = SoftSlateText)
        }
    }
}

private fun formatTimer(totalSec: Int): String {
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}
