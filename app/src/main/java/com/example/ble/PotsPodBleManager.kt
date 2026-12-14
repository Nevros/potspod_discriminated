package com.example.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import com.example.data.local.PotsLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BleConnectionPhase {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    SYNCING_BACKLOG,
    CONNECTED_LIVE,
    ERROR
}

data class BlePodState(
    val phase: BleConnectionPhase = BleConnectionPhase.DISCONNECTED,
    val statusText: String = "Disconnected",
    val isBackgroundServiceRunning: Boolean = false,
    val scanCycleCount: Int = 0,
    val deviceAddress: String? = null,
    val rssi: Int? = null,
    val negotiatedMtu: Int = 23,
    val backlogSyncedCount: Int = 0,
    val livePacketsCount: Int = 0,
    val lastPacketTimeMs: Long? = null,
    val recentRawPackets: List<String> = emptyList(),
    val errorDetail: String? = null
)

data class ParsedPodPacket(
    val isBacklog: Boolean,
    val entity: PotsLogEntity,
    val rawPayload: String
)

/**
 * BLE scanner and GATT client designed to run continuously inside BleSyncForegroundService.
 * Uses duty-cycled scans (10s active scan / 6s rest) to comply with Android's 5-starts-per-30s
 * BLE scan throttle while keeping continuous background detection active.
 */
class PotsPodBleManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _state = MutableStateFlow(BlePodState())
    val state: StateFlow<BlePodState> = _state.asStateFlow()

    private val _incomingPackets = MutableSharedFlow<ParsedPodPacket>(extraBufferCapacity = 256)
    val incomingPackets: SharedFlow<ParsedPodPacket> = _incomingPackets.asSharedFlow()

    private var activeGatt: BluetoothGatt? = null
    private var scanLoopJob: Job? = null
    private var mtuFallbackJob: Job? = null
    private var isScanning = false
    private var userRequestedStop = false
    private var continuousScanEnabled = true

    fun setContinuousScan(enabled: Boolean) {
        continuousScanEnabled = enabled
    }

    fun markServiceRunning(running: Boolean) {
        _state.value = _state.value.copy(isBackgroundServiceRunning = running)
    }

    @SuppressLint("MissingPermission")
    fun startContinuousScanAndConnect() {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _state.value = _state.value.copy(
                phase = BleConnectionPhase.ERROR,
                statusText = "Bluetooth LE unavailable on this device",
                errorDetail = "No Bluetooth adapter detected."
            )
            return
        }
        if (!adapter.isEnabled) {
            _state.value = _state.value.copy(
                phase = BleConnectionPhase.ERROR,
                statusText = "Bluetooth is turned off",
                errorDetail = "Turn on Bluetooth to scan for ${PotsPodBleConstants.DEVICE_NAME}."
            )
            return
        }

        if (activeGatt != null &&
            (_state.value.phase == BleConnectionPhase.CONNECTED_LIVE ||
                _state.value.phase == BleConnectionPhase.SYNCING_BACKLOG ||
                _state.value.phase == BleConnectionPhase.CONNECTING)
        ) {
            return
        }

        userRequestedStop = false
        startDutyCycledScanLoop()
    }

    private fun startDutyCycledScanLoop() {
        if (scanLoopJob?.isActive == true) return
        scanLoopJob = scope.launch {
            while (isActive && !userRequestedStop) {
                if (activeGatt != null) {
                    delay(2_000L)
                    continue
                }

                val adapter = bluetoothAdapter
                val scanner = adapter?.bluetoothLeScanner
                if (adapter == null || !adapter.isEnabled || scanner == null) {
                    _state.value = _state.value.copy(
                        phase = BleConnectionPhase.ERROR,
                        statusText = "Waiting for Bluetooth to turn on…",
                        errorDetail = "Bluetooth adapter disabled."
                    )
                    if (!continuousScanEnabled) break
                    delay(8_000L)
                    continue
                }

                val cycle = _state.value.scanCycleCount + 1
                val started = beginSingleBleScan(cycle)
                if (!started) {
                    if (!continuousScanEnabled) break
                    delay(8_000L)
                    continue
                }

                // Active scan window: 10s (stops early as soon as laurs_pots_pod is discovered)
                val scanWindowEnd = System.currentTimeMillis() + 10_000L
                while (isActive && isScanning && activeGatt == null && System.currentTimeMillis() < scanWindowEnd) {
                    delay(300L)
                }

                if (isScanning) {
                    stopScanInternal()
                }

                if (activeGatt != null || userRequestedStop) {
                    break
                }

                if (!continuousScanEnabled) {
                    _state.value = _state.value.copy(
                        phase = BleConnectionPhase.DISCONNECTED,
                        statusText = "Pod not found nearby. Wake pod & retry.",
                        errorDetail = "Timed out looking for ${PotsPodBleConstants.DEVICE_NAME}"
                    )
                    break
                }

                // Brief 6s rest interval before next cycle (10s + 6s = 16s period -> max ~2 starts/30s, well under Android's 5/30s limit)
                _state.value = _state.value.copy(
                    phase = BleConnectionPhase.SCANNING,
                    statusText = "Background watch active (cycle #$cycle) — listening for ${PotsPodBleConstants.DEVICE_NAME}…"
                )
                delay(6_000L)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun beginSingleBleScan(cycle: Int): Boolean {
        val scanner = bluetoothAdapter?.bluetoothLeScanner ?: return false

        val filters = listOf(
            ScanFilter.Builder()
                .setDeviceName(PotsPodBleConstants.DEVICE_NAME)
                .build(),
            ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(PotsPodBleConstants.SERVICE_UUID))
                .build()
        )
        // Use BALANCED mode after initial scan cycle for strong battery efficiency in continuous background mode
        val scanMode = if (cycle == 1) ScanSettings.SCAN_MODE_LOW_LATENCY else ScanSettings.SCAN_MODE_BALANCED
        val settings = ScanSettings.Builder()
            .setScanMode(scanMode)
            .build()

        return try {
            isScanning = true
            _state.value = _state.value.copy(
                phase = BleConnectionPhase.SCANNING,
                scanCycleCount = cycle,
                statusText = if (cycle == 1) {
                    "Scanning for ${PotsPodBleConstants.DEVICE_NAME}…"
                } else {
                    "Scanning for ${PotsPodBleConstants.DEVICE_NAME} (cycle #$cycle)…"
                },
                errorDetail = null
            )
            scanner.startScan(filters, settings, scanCallback)
            true
        } catch (err: Exception) {
            isScanning = false
            _state.value = _state.value.copy(
                phase = BleConnectionPhase.ERROR,
                statusText = "Scan error: ${err.localizedMessage ?: "Permission required"}",
                errorDetail = err.localizedMessage
            )
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectAndStop() {
        userRequestedStop = true
        scanLoopJob?.cancel()
        scanLoopJob = null
        mtuFallbackJob?.cancel()
        stopScanInternal()
        closeGattInternal()
        _state.value = _state.value.copy(
            phase = BleConnectionPhase.DISCONNECTED,
            statusText = "Disconnected",
            rssi = null,
            errorDetail = null
        )
    }

    fun destroy() {
        disconnectAndStop()
        scope.cancel()
    }

    @SuppressLint("MissingPermission")
    private fun stopScanInternal() {
        if (!isScanning) return
        isScanning = false
        runCatching {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
        }
    }

    @SuppressLint("MissingPermission")
    private fun closeGattInternal() {
        mtuFallbackJob?.cancel()
        activeGatt?.let { gatt ->
            runCatching { gatt.disconnect() }
            runCatching { gatt.close() }
        }
        activeGatt = null
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val advName = result.scanRecord?.deviceName ?: device.name
            val hasServiceUuid = result.scanRecord?.serviceUuids
                ?.any { it.uuid == PotsPodBleConstants.SERVICE_UUID } == true

            if (advName == PotsPodBleConstants.DEVICE_NAME || hasServiceUuid) {
                stopScanInternal()
                _state.value = _state.value.copy(
                    phase = BleConnectionPhase.CONNECTING,
                    statusText = "Connecting to ${PotsPodBleConstants.DEVICE_NAME}…",
                    deviceAddress = device.address,
                    rssi = result.rssi,
                    errorDetail = null
                )
                connectToDevice(device)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            _state.value = _state.value.copy(
                phase = BleConnectionPhase.ERROR,
                statusText = "BLE Scan failed (code $errorCode)",
                errorDetail = "Android BLE scan error code $errorCode"
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectToDevice(device: BluetoothDevice) {
        closeGattInternal()
        activeGatt = device.connectGatt(
            context,
            false,
            gattCallback,
            BluetoothDevice.TRANSPORT_LE
        )
    }

    private val gattCallback = object : BluetoothGattCallback() {

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS && newState != BluetoothProfile.STATE_CONNECTED) {
                closeGattInternal()
                val errMsg = "Connection dropped (GATT $status)"
                _state.value = _state.value.copy(
                    phase = if (continuousScanEnabled && !userRequestedStop) {
                        BleConnectionPhase.SCANNING
                    } else {
                        BleConnectionPhase.ERROR
                    },
                    statusText = if (continuousScanEnabled && !userRequestedStop) {
                        "Pod disconnected — resuming background scan…"
                    } else {
                        errMsg
                    },
                    rssi = null,
                    errorDetail = errMsg
                )
                if (continuousScanEnabled && !userRequestedStop) {
                    scope.launch {
                        delay(3_000L)
                        if (!userRequestedStop && activeGatt == null) {
                            startDutyCycledScanLoop()
                        }
                    }
                }
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    _state.value = _state.value.copy(
                        phase = BleConnectionPhase.CONNECTING,
                        statusText = "Connected — negotiating MTU & services…",
                        deviceAddress = gatt.device?.address
                    )
                    val mtuRequested = runCatching { gatt.requestMtu(512) }.getOrDefault(false)
                    if (!mtuRequested) {
                        gatt.discoverServices()
                    } else {
                        mtuFallbackJob?.cancel()
                        mtuFallbackJob = scope.launch {
                            delay(2_500L)
                            if (activeGatt == gatt && _state.value.phase == BleConnectionPhase.CONNECTING) {
                                runCatching { gatt.discoverServices() }
                            }
                        }
                    }
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    closeGattInternal()
                    if (userRequestedStop) {
                        _state.value = _state.value.copy(
                            phase = BleConnectionPhase.DISCONNECTED,
                            statusText = "Disconnected",
                            rssi = null
                        )
                    } else {
                        _state.value = _state.value.copy(
                            phase = if (continuousScanEnabled) BleConnectionPhase.SCANNING else BleConnectionPhase.DISCONNECTED,
                            statusText = if (continuousScanEnabled) "Pod out of range — scanning in background…" else "Disconnected",
                            rssi = null
                        )
                        if (continuousScanEnabled) {
                            scope.launch {
                                delay(3_000L)
                                if (!userRequestedStop && activeGatt == null) {
                                    startDutyCycledScanLoop()
                                }
                            }
                        }
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            mtuFallbackJob?.cancel()
            _state.value = _state.value.copy(negotiatedMtu = mtu)
            gatt.discoverServices()
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _state.value = _state.value.copy(
                    phase = BleConnectionPhase.ERROR,
                    statusText = "Service discovery failed ($status)",
                    errorDetail = "GATT discovery error $status"
                )
                return
            }

            val service = gatt.getService(PotsPodBleConstants.SERVICE_UUID)
            if (service == null) {
                _state.value = _state.value.copy(
                    phase = BleConnectionPhase.ERROR,
                    statusText = "POTS Service UUID not found on device",
                    errorDetail = "Missing ${PotsPodBleConstants.SERVICE_UUID_STRING}"
                )
                return
            }

            val characteristic = service.getCharacteristic(PotsPodBleConstants.CHAR_UUID)
            if (characteristic == null) {
                _state.value = _state.value.copy(
                    phase = BleConnectionPhase.ERROR,
                    statusText = "Telemetry Characteristic UUID not found",
                    errorDetail = "Missing ${PotsPodBleConstants.CHAR_UUID_STRING}"
                )
                return
            }

            gatt.setCharacteristicNotification(characteristic, true)

            val cccd = characteristic.getDescriptor(PotsPodBleConstants.CCCD_UUID)
            if (cccd != null) {
                val props = characteristic.properties
                val enableValue = if (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0 ||
                    props and BluetoothGattCharacteristic.PROPERTY_INDICATE == 0
                ) {
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                } else {
                    BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                }
                val writeOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeDescriptor(cccd, enableValue) == android.bluetooth.BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = enableValue
                    @Suppress("DEPRECATION")
                    gatt.writeDescriptor(cccd)
                }
                if (writeOk) {
                    _state.value = _state.value.copy(
                        phase = BleConnectionPhase.SYNCING_BACKLOG,
                        statusText = "Connected (Syncing…)"
                    )
                }
            } else {
                _state.value = _state.value.copy(
                    phase = BleConnectionPhase.CONNECTED_LIVE,
                    statusText = "Connected (Listening…)"
                )
                runCatching { gatt.readRemoteRssi() }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (descriptor.uuid == PotsPodBleConstants.CCCD_UUID && status == BluetoothGatt.GATT_SUCCESS) {
                _state.value = _state.value.copy(
                    phase = BleConnectionPhase.SYNCING_BACKLOG,
                    statusText = "Connected (Syncing…)"
                )
                runCatching { gatt.readRemoteRssi() }
            }
        }

        override fun onReadRemoteRssi(gatt: BluetoothGatt, rssi: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                _state.value = _state.value.copy(rssi = rssi)
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (characteristic.uuid == PotsPodBleConstants.CHAR_UUID) {
                handleRawPacket(value)
            }
        }

        @Deprecated("Deprecated in Android 13, retained for API 24-32 compatibility")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                characteristic.uuid == PotsPodBleConstants.CHAR_UUID
            ) {
                @Suppress("DEPRECATION")
                val value = characteristic.value ?: return
                handleRawPacket(value)
            }
        }
    }

    internal fun handleRawPacket(bytes: ByteArray) {
        val raw = bytes.toString(Charsets.UTF_8).trim()
        if (raw.isEmpty()) return

        val recent = (_state.value.recentRawPackets + raw).takeLast(12)
        val parsed = parsePodNotification(raw)
        if (parsed == null) {
            _state.value = _state.value.copy(recentRawPackets = recent)
            return
        }

        val current = _state.value
        val newBacklog = if (parsed.isBacklog) current.backlogSyncedCount + 1 else current.backlogSyncedCount
        val newLive = if (!parsed.isBacklog) current.livePacketsCount + 1 else current.livePacketsCount

        _state.value = current.copy(
            phase = if (parsed.isBacklog) BleConnectionPhase.SYNCING_BACKLOG else BleConnectionPhase.CONNECTED_LIVE,
            statusText = if (parsed.isBacklog) {
                "Synced backlog ($newBacklog synced)"
            } else {
                "Connected Live"
            },
            backlogSyncedCount = newBacklog,
            livePacketsCount = newLive,
            lastPacketTimeMs = System.currentTimeMillis(),
            recentRawPackets = recent
        )

        _incomingPackets.tryEmit(parsed)
    }

    companion object {
        fun parsePodNotification(raw: String, nowMs: Long = System.currentTimeMillis()): ParsedPodPacket? {
            val parts = raw.split(",")
            if (parts.size < 16) return null
            val type = parts[0].trim()
            val isBacklog = when (type) {
                "B" -> true
                "L" -> false
                else -> return null
            }

            val ageSec = if (isBacklog) {
                parts[1].trim().toDoubleOrNull()?.toLong()?.coerceAtLeast(0L) ?: 0L
            } else {
                0L
            }

            val vals = parts.drop(2).map { it.trim().toDoubleOrNull() ?: 0.0 }
            if (vals.size < 14) return null

            val recordTs = nowMs - (ageSec * 1_000L)
            val timeLabel = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(recordTs))

            val entity = PotsLogEntity(
                ts = recordTs,
                time = timeLabel,
                isTriggerOnly = false,
                trigger = "",
                bpm = vals[0],
                hrv = vals[1],
                spo2 = vals[2],
                still = vals[3].toInt(),
                tempF = vals[4],
                posture = vals[5].toInt(),
                tiltDeg = vals[6],
                motion = vals[7],
                gyroDps = vals[8],
                respRate = vals[9],
                ax = vals[10],
                ay = vals[11],
                az = vals[12],
                bat = vals[13].toInt()
            )
            return ParsedPodPacket(
                isBacklog = isBacklog,
                entity = entity,
                rawPayload = raw
            )
        }
    }
}
