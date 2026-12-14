package com.example.ble

import com.example.data.local.PotsLogEntity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class ThresholdAlertEvent(
    val type: ThresholdAlertType,
    val title: String,
    val detail: String,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class ThresholdAlertType(val notificationId: Int) {
    HIGH_HEART_RATE(4201),
    STAND_JUMP_DELTA(4202),
    LOW_SPO2(4203),
    LOW_BATTERY(4204),
    TEST_ALERT(4299)
}

/**
 * Process-scoped state bridge between BleSyncForegroundService and UI ViewModels.
 */
object BleServiceStateHolder {
    private val _bleState = MutableStateFlow(BlePodState())
    val bleState: StateFlow<BlePodState> = _bleState.asStateFlow()

    private val _livePackets = MutableSharedFlow<PotsLogEntity>(extraBufferCapacity = 128)
    val livePackets: SharedFlow<PotsLogEntity> = _livePackets.asSharedFlow()

    private val _latestAlert = MutableStateFlow<ThresholdAlertEvent?>(null)
    val latestAlert: StateFlow<ThresholdAlertEvent?> = _latestAlert.asStateFlow()

    fun updateBleState(state: BlePodState) {
        _bleState.value = state
    }

    fun emitLivePacket(entity: PotsLogEntity) {
        _livePackets.tryEmit(entity)
    }

    fun postAlert(alert: ThresholdAlertEvent) {
        _latestAlert.value = alert
    }

    fun dismissAlert() {
        _latestAlert.value = null
    }
}
