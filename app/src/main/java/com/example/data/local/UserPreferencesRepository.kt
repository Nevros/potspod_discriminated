package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.potsPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "potspod_settings")

data class AlertSettings(
    val alertsEnabled: Boolean = true,
    val highBpmThreshold: Int = 120,
    val standJumpThreshold: Int = 30,
    val lowSpo2Threshold: Int = 92,
    val lowBatteryThreshold: Int = 20,
    val alertCooldownSec: Int = 60,
    val autoReconnect: Boolean = true,
    val continuousBackgroundScan: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ALERTS_ENABLED = booleanPreferencesKey("alerts_enabled")
        val HIGH_BPM_THRESHOLD = intPreferencesKey("high_bpm_threshold")
        val STAND_JUMP_THRESHOLD = intPreferencesKey("stand_jump_threshold")
        val LOW_SPO2_THRESHOLD = intPreferencesKey("low_spo2_threshold")
        val LOW_BATTERY_THRESHOLD = intPreferencesKey("low_battery_threshold")
        val ALERT_COOLDOWN_SEC = intPreferencesKey("alert_cooldown_sec")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val CONTINUOUS_BG_SCAN = booleanPreferencesKey("background_sync")
    }

    val settingsFlow: Flow<AlertSettings> = context.potsPrefsDataStore.data.map { prefs ->
        AlertSettings(
            alertsEnabled = prefs[Keys.ALERTS_ENABLED] ?: true,
            highBpmThreshold = prefs[Keys.HIGH_BPM_THRESHOLD] ?: 120,
            standJumpThreshold = prefs[Keys.STAND_JUMP_THRESHOLD] ?: 30,
            lowSpo2Threshold = prefs[Keys.LOW_SPO2_THRESHOLD] ?: 92,
            lowBatteryThreshold = prefs[Keys.LOW_BATTERY_THRESHOLD] ?: 20,
            alertCooldownSec = prefs[Keys.ALERT_COOLDOWN_SEC] ?: 60,
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            continuousBackgroundScan = prefs[Keys.CONTINUOUS_BG_SCAN] ?: true
        )
    }

    suspend fun updateSettings(transform: (AlertSettings) -> AlertSettings) {
        context.potsPrefsDataStore.edit { prefs ->
            val current = AlertSettings(
                alertsEnabled = prefs[Keys.ALERTS_ENABLED] ?: true,
                highBpmThreshold = prefs[Keys.HIGH_BPM_THRESHOLD] ?: 120,
                standJumpThreshold = prefs[Keys.STAND_JUMP_THRESHOLD] ?: 30,
                lowSpo2Threshold = prefs[Keys.LOW_SPO2_THRESHOLD] ?: 92,
                lowBatteryThreshold = prefs[Keys.LOW_BATTERY_THRESHOLD] ?: 20,
                alertCooldownSec = prefs[Keys.ALERT_COOLDOWN_SEC] ?: 60,
                autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
                continuousBackgroundScan = prefs[Keys.CONTINUOUS_BG_SCAN] ?: true
            )
            val updated = transform(current)
            prefs[Keys.ALERTS_ENABLED] = updated.alertsEnabled
            prefs[Keys.HIGH_BPM_THRESHOLD] = updated.highBpmThreshold
            prefs[Keys.STAND_JUMP_THRESHOLD] = updated.standJumpThreshold
            prefs[Keys.LOW_SPO2_THRESHOLD] = updated.lowSpo2Threshold
            prefs[Keys.LOW_BATTERY_THRESHOLD] = updated.lowBatteryThreshold
            prefs[Keys.ALERT_COOLDOWN_SEC] = updated.alertCooldownSec
            prefs[Keys.AUTO_RECONNECT] = updated.autoReconnect
            prefs[Keys.CONTINUOUS_BG_SCAN] = updated.continuousBackgroundScan
        }
    }
}
