package com.example.ble

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AlertSettings
import com.example.data.local.PotsDatabase
import com.example.data.local.PotsLogEntity
import com.example.data.local.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Connected-device Foreground Service that owns continuous Bluetooth LE scanning,
 * GATT telemetry ingestion for laurs_pots_pod, Room persistence, and local threshold alert
 * notifications even when the app UI is closed or the screen is off.
 */
class BleSyncForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var bleManager: PotsPodBleManager
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var db: PotsDatabase

    @Volatile
    private var currentSettings: AlertSettings = AlertSettings()

    // Rolling recent lying BPM samples for live Stand Jump ΔBPM threshold detection
    private val recentLyingBpms = ArrayDeque<Double>()
    private val lastAlertSentByType = ConcurrentHashMap<ThresholdAlertType, Long>()
    private var lastLiveEntity: PotsLogEntity? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ThresholdNotificationHelper.ensureChannels(this)
        db = PotsDatabase.getInstance(applicationContext)
        prefsRepo = UserPreferencesRepository(applicationContext)
        bleManager = PotsPodBleManager(applicationContext)

        observeSettings()
        observeBleState()
        observeIncomingPackets()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                bleManager.markServiceRunning(false)
                bleManager.disconnectAndStop()
                BleServiceStateHolder.updateBleState(bleManager.state.value)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_TEST_ALERT -> {
                val testEvent = ThresholdAlertEvent(
                    type = ThresholdAlertType.TEST_ALERT,
                    title = "PotsPod Threshold Alert Test",
                    detail = "Background notifications are active! Alerts trigger at ≥${currentSettings.highBpmThreshold} BPM, +${currentSettings.standJumpThreshold} BPM jump, ≤${currentSettings.lowSpo2Threshold}% SpO2, or ≤${currentSettings.lowBatteryThreshold}% battery."
                )
                BleServiceStateHolder.postAlert(testEvent)
                ThresholdNotificationHelper.dispatchThresholdNotification(this, testEvent)
                if (!bleManager.state.value.isBackgroundServiceRunning) {
                    stopSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_START_MONITOR, null -> {
                startForegroundCompat("Starting continuous BLE watch for ${PotsPodBleConstants.DEVICE_NAME}…")
                bleManager.markServiceRunning(true)
                serviceScope.launch {
                    val settings = prefsRepo.settingsFlow.first()
                    currentSettings = settings
                    bleManager.setContinuousScan(settings.continuousBackgroundScan || settings.autoReconnect)
                    bleManager.startContinuousScanAndConnect()
                }
            }
        }
        return START_STICKY
    }

    private fun observeSettings() {
        serviceScope.launch {
            prefsRepo.settingsFlow.collect { settings ->
                currentSettings = settings
                bleManager.setContinuousScan(settings.continuousBackgroundScan || settings.autoReconnect)
            }
        }
    }

    private fun observeBleState() {
        serviceScope.launch {
            bleManager.state.collect { st ->
                BleServiceStateHolder.updateBleState(st)
                if (st.isBackgroundServiceRunning) {
                    val summary = buildNotificationSummary(st, lastLiveEntity)
                    updateOngoingNotification(summary)
                }
            }
        }
    }

    private fun observeIncomingPackets() {
        serviceScope.launch {
            bleManager.incomingPackets.collect { packet ->
                db.potsLogDao().insertLog(packet.entity)

                if (!packet.isBacklog) {
                    lastLiveEntity = packet.entity
                    BleServiceStateHolder.emitLivePacket(packet.entity)
                    trackLyingBaseline(packet.entity)
                    evaluateThresholdsAndNotify(packet.entity)

                    val summary = buildNotificationSummary(bleManager.state.value, packet.entity)
                    updateOngoingNotification(summary)
                }
            }
        }
    }

    private fun trackLyingBaseline(log: PotsLogEntity) {
        if (log.posture == 0 && log.bpm > 35.0) {
            synchronized(recentLyingBpms) {
                recentLyingBpms.addLast(log.bpm)
                if (recentLyingBpms.size > 30) {
                    recentLyingBpms.removeFirst()
                }
            }
        }
    }

    private fun evaluateThresholdsAndNotify(log: PotsLogEntity) {
        val settings = currentSettings
        if (!settings.alertsEnabled) return

        val now = System.currentTimeMillis()
        val cooldownMs = (settings.alertCooldownSec.coerceAtLeast(15)) * 1_000L

        fun tryFire(type: ThresholdAlertType, title: String, detail: String) {
            val lastSent = lastAlertSentByType[type] ?: 0L
            if (now - lastSent < cooldownMs) return
            lastAlertSentByType[type] = now
            val event = ThresholdAlertEvent(
                type = type,
                title = title,
                detail = detail,
                timestampMs = now
            )
            BleServiceStateHolder.postAlert(event)
            ThresholdNotificationHelper.dispatchThresholdNotification(this, event)
        }

        // 1. High Heart Rate threshold
        if (log.bpm > 35.0 && log.bpm >= settings.highBpmThreshold) {
            tryFire(
                type = ThresholdAlertType.HIGH_HEART_RATE,
                title = "High Heart Rate: ${log.bpm.roundToInt()} BPM",
                detail = "Exceeded your ${settings.highBpmThreshold} BPM limit (${if (log.posture == 1) "Standing" else "Lying"} at ${log.tiltDeg.roundToInt()}°). Consider resting & hydrating."
            )
        }

        // 2. Orthostatic Stand Jump ΔBPM threshold
        if (log.posture == 1 && log.bpm > 35.0) {
            val lyingAvg = synchronized(recentLyingBpms) {
                if (recentLyingBpms.size >= 3) recentLyingBpms.average() else null
            }
            if (lyingAvg != null) {
                val delta = log.bpm - lyingAvg
                if (delta >= settings.standJumpThreshold) {
                    tryFire(
                        type = ThresholdAlertType.STAND_JUMP_DELTA,
                        title = "Stand Jump Alert: +${delta.roundToInt()} BPM",
                        detail = "Heart rate jumped from ${lyingAvg.roundToInt()} lying to ${log.bpm.roundToInt()} BPM standing (threshold +${settings.standJumpThreshold} BPM)."
                    )
                }
            }
        }

        // 3. Low Blood Oxygen (SpO2) threshold
        if (log.spo2 > 70.0 && log.spo2 <= settings.lowSpo2Threshold) {
            tryFire(
                type = ThresholdAlertType.LOW_SPO2,
                title = "Low SpO2 Alert: ${String.format(Locale.US, "%.1f%%", log.spo2)}",
                detail = "Blood oxygen dipped at or below your ${settings.lowSpo2Threshold}% threshold."
            )
        }

        // 4. Low Pod Battery threshold
        if (log.bat in 1..settings.lowBatteryThreshold) {
            tryFire(
                type = ThresholdAlertType.LOW_BATTERY,
                title = "Low Pod Battery: ${log.bat}%",
                detail = "Charge ${PotsPodBleConstants.DEVICE_NAME} soon to prevent missed overnight sleep & POTS logs."
            )
        }
    }

    private fun buildNotificationSummary(state: BlePodState, live: PotsLogEntity?): String {
        return when (state.phase) {
            BleConnectionPhase.CONNECTED_LIVE -> {
                if (live != null) {
                    val bpmStr = if (live.bpm > 0) "${live.bpm.roundToInt()} BPM" else "No Contact"
                    val spo2Str = if (live.spo2 > 70) "${String.format(Locale.US, "%.0f", live.spo2)}% SpO2" else "--%"
                    val posStr = if (live.posture == 1) "Stand" else "Lying"
                    "Live: $bpmStr • $spo2Str • $posStr • Bat ${live.bat}%"
                } else {
                    "Connected live to ${PotsPodBleConstants.DEVICE_NAME}"
                }
            }
            BleConnectionPhase.SYNCING_BACKLOG -> "Syncing pod backlog (${state.backlogSyncedCount} records)…"
            BleConnectionPhase.CONNECTING -> "Connecting to ${PotsPodBleConstants.DEVICE_NAME}…"
            BleConnectionPhase.SCANNING -> state.statusText
            else -> state.statusText
        }
    }

    private fun startForegroundCompat(summary: String) {
        val notification = buildOngoingNotification(summary)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateOngoingNotification(summary: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildOngoingNotification(summary))
    }

    private fun buildOngoingNotification(summary: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, BleSyncForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, ThresholdNotificationHelper.CHANNEL_BLE_FOREGROUND)
            .setContentTitle("${getString(R.string.app_name)} • Active Monitor")
            .setContentText(summary)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(0, "Stop Monitoring", stopPending)
            .build()
    }

    override fun onDestroy() {
        bleManager.markServiceRunning(false)
        bleManager.destroy()
        BleServiceStateHolder.updateBleState(bleManager.state.value)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 4102
        const val ACTION_START_MONITOR = "com.example.ble.ACTION_START_MONITOR"
        const val ACTION_STOP = "com.example.ble.ACTION_STOP"
        const val ACTION_TEST_ALERT = "com.example.ble.ACTION_TEST_ALERT"

        fun startMonitoring(context: Context) {
            val intent = Intent(context, BleSyncForegroundService::class.java).apply {
                action = ACTION_START_MONITOR
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stopMonitoring(context: Context) {
            val intent = Intent(context, BleSyncForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        fun triggerTestAlert(context: Context) {
            val intent = Intent(context, BleSyncForegroundService::class.java).apply {
                action = ACTION_TEST_ALERT
            }
            runCatching { context.startService(intent) }
        }
    }
}
