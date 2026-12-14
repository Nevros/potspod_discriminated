package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ble.BlePodState
import com.example.ble.PotsPodBleConstants
import com.example.data.local.AlertSettings
import com.example.ui.theme.ActiveRangeCyan
import com.example.ui.theme.BatteryMint
import com.example.ui.theme.CardiacCoral
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.HrvEmerald
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedSubtitleText
import com.example.ui.theme.SoftSlateText
import com.example.ui.theme.Spo2Sky
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.TriggerGold
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PodSettingsSheet(
    bleState: BlePodState,
    settings: AlertSettings,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    onPinQuickTriggerWidget: () -> Unit,
    onUpdateSettings: ((AlertSettings) -> AlertSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Background Service, Alerts & Widget",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Exact BLE Target IDs Verification Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElevatedSurface)
                    .border(1.dp, SurfaceStroke, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "EXACT BLUETOOTH LE IDENTIFIERS",
                    style = MaterialTheme.typography.labelMedium,
                    color = ActiveRangeCyan
                )
                IdRow("Device Name", PotsPodBleConstants.DEVICE_NAME)
                IdRow("Service UUID", PotsPodBleConstants.SERVICE_UUID_STRING)
                IdRow("Char UUID", PotsPodBleConstants.CHAR_UUID_STRING)
                HorizontalDivider(color = SurfaceStroke, modifier = Modifier.padding(vertical = 4.dp))
                IdRow(
                    "Foreground Service",
                    if (bleState.isBackgroundServiceRunning) {
                        "RUNNING (cycle #${bleState.scanCycleCount}) • ${bleState.statusText}"
                    } else {
                        "Stopped • Tap Connect to start continuous watch"
                    }
                )
                bleState.deviceAddress?.let { IdRow("MAC Address", it) }
                IdRow(
                    "MTU / Packets",
                    "${bleState.negotiatedMtu} B • ${bleState.backlogSyncedCount} backlog / ${bleState.livePacketsCount} live"
                )
            }

            // Home Screen Quick-Trigger Widget Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TriggerGold.copy(alpha = 0.1f))
                    .border(1.dp, TriggerGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = TriggerGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Home Screen Quick-Trigger Widget",
                        style = MaterialTheme.typography.titleMedium,
                        color = TriggerGold
                    )
                }
                Text(
                    text = "Log Dizzy, Stood Up, Overheated, Fog, Heart Racing, or Salt in one tap straight from your home screen without opening the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSubtitleText
                )
                Button(
                    onClick = onPinQuickTriggerWidget,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TriggerGold,
                        contentColor = Color(0xFF0F172A)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("pin_widget_button")
                ) {
                    Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Quick-Trigger Widget to Home Screen")
                }
            }

            // Recent Raw BLE Frames Inspector
            if (bleState.recentRawPackets.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElevatedSurface)
                        .border(1.dp, SurfaceStroke, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "RECENT RAW BLE PACKETS",
                        style = MaterialTheme.typography.labelMedium,
                        color = HrvEmerald
                    )
                    bleState.recentRawPackets.takeLast(4).reversed().forEach { pkt ->
                        Text(
                            text = pkt,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = MutedSubtitleText
                        )
                    }
                }
            }

            HorizontalDivider(color = SurfaceStroke)

            // Continuous Scan & Alert Toggles
            ToggleRow(
                title = "Continuous Background BLE Scan",
                subtitle = "Runs duty-cycled scans inside the Foreground Service to auto-reconnect whenever laurs_pots_pod is nearby.",
                checked = settings.continuousBackgroundScan,
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(continuousBackgroundScan = checked, autoReconnect = checked) }
                }
            )

            ToggleRow(
                title = "Local Threshold Notifications",
                subtitle = "Triggers high-priority system notifications & haptics in the background when vitals cross your limits.",
                checked = settings.alertsEnabled,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(alertsEnabled = checked) } }
            )

            if (!hasNotificationPermission) {
                OutlinedButton(
                    onClick = onRequestNotificationPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_notifications_button")
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Grant Notification Permission")
                }
            } else {
                OutlinedButton(
                    onClick = onSendTestNotification,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_notification_button")
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Test Local Threshold Notification")
                }
            }

            // Threshold Sliders
            if (settings.alertsEnabled) {
                ThresholdSliderRow(
                    label = "High Heart Rate Alert",
                    valueText = "${settings.highBpmThreshold} BPM",
                    accent = CardiacCoral,
                    value = settings.highBpmThreshold.toFloat(),
                    range = 95f..160f,
                    onChange = { v -> onUpdateSettings { it.copy(highBpmThreshold = v.roundToInt()) } }
                )

                ThresholdSliderRow(
                    label = "Stand Jump Delta Alert (ΔBPM)",
                    valueText = "+${settings.standJumpThreshold} BPM",
                    accent = TriggerGold,
                    value = settings.standJumpThreshold.toFloat(),
                    range = 15f..55f,
                    onChange = { v -> onUpdateSettings { it.copy(standJumpThreshold = v.roundToInt()) } }
                )

                ThresholdSliderRow(
                    label = "Low Blood Oxygen Alert (SpO2)",
                    valueText = "${settings.lowSpo2Threshold}%",
                    accent = Spo2Sky,
                    value = settings.lowSpo2Threshold.toFloat(),
                    range = 88f..95f,
                    onChange = { v -> onUpdateSettings { it.copy(lowSpo2Threshold = v.roundToInt()) } }
                )

                ThresholdSliderRow(
                    label = "Low Pod Battery Alert",
                    valueText = "${settings.lowBatteryThreshold}%",
                    accent = BatteryMint,
                    value = settings.lowBatteryThreshold.toFloat(),
                    range = 10f..35f,
                    onChange = { v -> onUpdateSettings { it.copy(lowBatteryThreshold = v.roundToInt()) } }
                )

                ThresholdSliderRow(
                    label = "Alert Cooldown Interval",
                    valueText = "${settings.alertCooldownSec}s",
                    accent = ActiveRangeCyan,
                    value = settings.alertCooldownSec.toFloat(),
                    range = 30f..300f,
                    onChange = { v -> onUpdateSettings { it.copy(alertCooldownSec = (v / 15f).roundToInt() * 15) } }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ThresholdSliderRow(
    label: String,
    valueText: String,
    accent: Color,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = MutedSubtitleText)
            Text(
                valueText,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range
        )
    }
}

@Composable
private fun IdRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = SoftSlateText)
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontSize = 11.5.sp,
            color = MutedSubtitleText
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = SoftSlateText)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
