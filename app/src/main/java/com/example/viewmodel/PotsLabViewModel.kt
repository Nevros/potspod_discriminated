package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ble.BlePodState
import com.example.ble.BleServiceStateHolder
import com.example.ble.BleSyncForegroundService
import com.example.ble.ThresholdNotificationHelper
import com.example.data.csv.PotsCsvCodec
import com.example.data.local.AlertSettings
import com.example.data.local.PotsDatabase
import com.example.data.local.PotsLogEntity
import com.example.data.local.StandTestEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.PotsLabRepository
import com.example.data.weather.CurrentWeatherState
import com.example.data.weather.WeatherRepository
import com.example.widget.QuickTriggerWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class StandTestPhase {
    IDLE,
    LYING_BASELINE,
    READY_TO_STAND,
    STANDING_ACTIVE,
    COMPLETED
}

data class StandTestUiState(
    val phase: StandTestPhase = StandTestPhase.IDLE,
    val baselineDurationSec: Int = 180,
    val elapsedSec: Int = 0,
    val baselineSamples: List<Double> = emptyList(),
    val standingSamples: List<Double> = emptyList(),
    val baselineAvgBpm: Double? = null,
    val currentBpm: Double? = null,
    val currentDeltaBpm: Double? = null,
    val peakStandingBpm: Double? = null,
    val maxDeltaBpm: Double? = null,
    val min1Bpm: Double? = null,
    val min3Bpm: Double? = null,
    val min5Bpm: Double? = null,
    val min10Bpm: Double? = null,
    val sustained30PlusSec: Int = 0,
    val startedAtTs: Long = 0L
)

data class LiveAlertBanner(
    val title: String,
    val detail: String,
    val timestampMs: Long = System.currentTimeMillis()
)

class PotsLabViewModel(application: Application) : AndroidViewModel(application) {

    private val db = PotsDatabase.getInstance(application)
    private val weatherRepo = WeatherRepository(application)
    private val repository = PotsLabRepository(db.potsLogDao(), weatherRepo)
    private val prefsRepo = UserPreferencesRepository(application)

    private val _selectedRange = MutableStateFlow(TimeRange.ONE_HOUR)
    val selectedRange: StateFlow<TimeRange> = _selectedRange.asStateFlow()

    val bleState: StateFlow<BlePodState> = BleServiceStateHolder.bleState
    val weatherState: StateFlow<CurrentWeatherState> = weatherRepo.currentWeather

    val alertSettings: StateFlow<AlertSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AlertSettings())

    val standTestHistory: StateFlow<List<StandTestEntity>> = repository.standTests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val summary: StateFlow<DashboardSummary> = combine(
        repository.allLogs,
        _selectedRange
    ) { logs, range ->
        AnalyticsEngine.compute(logs, range)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    val activeAlert: StateFlow<LiveAlertBanner?> = BleServiceStateHolder.latestAlert
        .map { ev -> ev?.let { LiveAlertBanner(it.title, it.detail, it.timestampMs) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _standTest = MutableStateFlow(StandTestUiState())
    val standTest: StateFlow<StandTestUiState> = _standTest.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var standTestTickerJob: Job? = null
    private var weatherPollingJob: Job? = null

    init {
        observeLivePacketsFromService()
    }

    private fun observeLivePacketsFromService() {
        viewModelScope.launch {
            BleServiceStateHolder.livePackets.collect { entity ->
                feedStandTestSample(entity)
                // Backfill weather asynchronously if cached
                if (entity.pressure == null && weatherRepo.lookupForTimestamp(entity.ts) != null) {
                    repository.backfillMissingWeather()
                }
            }
        }
    }

    fun dismissAlertBanner() {
        BleServiceStateHolder.dismissAlert()
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun selectTimeRange(range: TimeRange) {
        _selectedRange.value = range
    }

    fun startBleConnect() {
        BleSyncForegroundService.startMonitoring(getApplication())
    }

    fun disconnectBle() {
        BleSyncForegroundService.stopMonitoring(getApplication())
    }

    fun sendTestThresholdNotification() {
        BleSyncForegroundService.triggerTestAlert(getApplication())
        _toastMessage.value = "Sent test threshold notification"
    }

    fun refreshWeather(hasLocationPermission: Boolean) {
        viewModelScope.launch {
            val ok = weatherRepo.fetchLocalWeather(hasLocationPermission)
            if (ok) {
                val backfilled = repository.backfillMissingWeather()
                if (backfilled > 0) {
                    _toastMessage.value = "Backfilled barometric weather on $backfilled logs"
                }
            }
        }
        startWeatherAutoPolling(hasLocationPermission)
    }

    private fun startWeatherAutoPolling(hasLocationPermission: Boolean) {
        if (!hasLocationPermission || weatherPollingJob?.isActive == true) return
        weatherPollingJob = viewModelScope.launch {
            while (isActive) {
                delay(15 * 60 * 1000L)
                val ok = weatherRepo.fetchLocalWeather(true)
                if (ok) repository.backfillMissingWeather()
            }
        }
    }

    fun addTriggerMarker(note: String) {
        val clean = note.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val latest = summary.value.latestSensor
            repository.insertTriggerMarker(
                note = clean,
                latestSensorBpm = latest?.bpm ?: 0.0,
                latestBattery = latest?.bat ?: 0
            )
            QuickTriggerWidgetProvider.refreshAllWidgets(getApplication(), clean)
            _toastMessage.value = "Marked trigger: $clean"
        }
    }

    fun deleteTriggerLog(id: Long) {
        viewModelScope.launch {
            repository.deleteLogById(id)
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            repository.clearAllLogs()
            QuickTriggerWidgetProvider.refreshAllWidgets(getApplication(), null)
            _toastMessage.value = "All on-device logs cleared"
        }
    }

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) {
                val logs = repository.getAllLogsSnapshot()
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    PotsCsvCodec.exportToStream(logs, out)
                }
                logs.size
            }
            _toastMessage.value = "Saved $count logs to CSV"
        }
    }

    suspend fun createShareableCsvFile(): File? = withContext(Dispatchers.IO) {
        val logs = repository.getAllLogsSnapshot()
        if (logs.isEmpty()) return@withContext null
        val dir = File(getApplication<Application>().cacheDir, "exports").apply { mkdirs() }
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val outFile = File(dir, "laurs_pots_full_log_$dateStr.csv")
        outFile.outputStream().use { out ->
            PotsCsvCodec.exportToStream(logs, out)
        }
        outFile
    }

    fun importCsvFromUri(uri: Uri) {
        viewModelScope.launch {
            val imported = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        PotsCsvCodec.importFromStream(input)
                    } ?: emptyList()
                }.getOrDefault(emptyList())
            }
            if (imported.isNotEmpty()) {
                val savedCount = repository.importLogs(imported)
                _selectedRange.value = TimeRange.ALL
                _toastMessage.value = "Loaded $savedCount historical points! Switched to All Logs."
            } else {
                _toastMessage.value = "No valid POTS log rows found in that CSV."
            }
        }
    }

    fun updateSettings(transform: (AlertSettings) -> AlertSettings) {
        viewModelScope.launch {
            prefsRepo.updateSettings(transform)
        }
    }

    // --- Guided Active Stand Test (NASA Lean / 10-Minute Orthostatic Test) ---

    fun setBaselineDurationMinutes(minutes: Int) {
        if (_standTest.value.phase != StandTestPhase.IDLE) return
        _standTest.value = _standTest.value.copy(baselineDurationSec = (minutes.coerceIn(1, 5)) * 60)
    }

    fun startStandTest() {
        standTestTickerJob?.cancel()
        val now = System.currentTimeMillis()
        val dur = _standTest.value.baselineDurationSec
        _standTest.value = StandTestUiState(
            phase = StandTestPhase.LYING_BASELINE,
            baselineDurationSec = dur,
            elapsedSec = 0,
            currentBpm = summary.value.latestSensor?.bpm?.takeIf { it > 35.0 },
            startedAtTs = now
        )
        addTriggerMarker("Stand Test: Lying Baseline")
        startStandTestTicker()
    }

    fun beginStandingPhaseNow() {
        val current = _standTest.value
        val fallbackBpm = summary.value.latestSensor?.bpm?.takeIf { it > 35.0 }
        val baselineAvg = current.baselineSamples.takeIf { it.isNotEmpty() }?.average() ?: fallbackBpm
        _standTest.value = current.copy(
            phase = StandTestPhase.STANDING_ACTIVE,
            elapsedSec = 0,
            baselineAvgBpm = baselineAvg
        )
        ThresholdNotificationHelper.triggerHaptic(getApplication())
        addTriggerMarker("Stand Test: Stood Up")
    }

    fun finishAndSaveStandTest(notes: String = "") {
        standTestTickerJob?.cancel()
        val st = _standTest.value
        val base = st.baselineAvgBpm ?: st.baselineSamples.takeIf { it.isNotEmpty() }?.average() ?: 0.0
        val peak = st.peakStandingBpm ?: st.standingSamples.maxOrNull() ?: 0.0
        val maxDelta = st.maxDeltaBpm ?: if (base > 0 && peak > 0) peak - base else 0.0
        val duration = st.elapsedSec

        _standTest.value = st.copy(phase = StandTestPhase.COMPLETED)

        if (base > 0.0 && peak > 0.0) {
            viewModelScope.launch {
                repository.saveStandTest(
                    StandTestEntity(
                        startedAtTs = st.startedAtTs.takeIf { it > 0 } ?: System.currentTimeMillis(),
                        baselineAvgBpm = base,
                        peakStandingBpm = peak,
                        maxDeltaBpm = maxDelta,
                        min1Bpm = st.min1Bpm,
                        min3Bpm = st.min3Bpm,
                        min5Bpm = st.min5Bpm,
                        min10Bpm = st.min10Bpm,
                        sustained30Plus = st.sustained30PlusSec >= 60 || maxDelta >= 30.0,
                        durationSec = duration,
                        notes = notes.trim()
                    )
                )
                _toastMessage.value = "Stand test saved to local history"
            }
        }
    }

    fun resetStandTest() {
        standTestTickerJob?.cancel()
        _standTest.value = StandTestUiState(baselineDurationSec = _standTest.value.baselineDurationSec)
    }

    fun deleteStandTest(id: Long) {
        viewModelScope.launch {
            repository.deleteStandTest(id)
        }
    }

    private fun startStandTestTicker() {
        standTestTickerJob?.cancel()
        standTestTickerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val st = _standTest.value
                when (st.phase) {
                    StandTestPhase.LYING_BASELINE -> {
                        val nextSec = st.elapsedSec + 1
                        if (nextSec >= st.baselineDurationSec) {
                            ThresholdNotificationHelper.triggerHaptic(getApplication())
                            _standTest.value = st.copy(
                                phase = StandTestPhase.READY_TO_STAND,
                                elapsedSec = nextSec,
                                baselineAvgBpm = st.baselineSamples.takeIf { it.isNotEmpty() }?.average()
                            )
                        } else {
                            _standTest.value = st.copy(elapsedSec = nextSec)
                        }
                    }

                    StandTestPhase.STANDING_ACTIVE -> {
                        val nextSec = st.elapsedSec + 1
                        val curBpm = st.currentBpm
                        val base = st.baselineAvgBpm
                        val delta = if (curBpm != null && base != null) curBpm - base else null
                        val sustainedSec = if (delta != null && delta >= 30.0) {
                            st.sustained30PlusSec + 1
                        } else {
                            st.sustained30PlusSec
                        }

                        _standTest.value = st.copy(
                            elapsedSec = nextSec,
                            currentDeltaBpm = delta,
                            sustained30PlusSec = sustainedSec,
                            min1Bpm = if (nextSec == 60 && curBpm != null) curBpm else st.min1Bpm,
                            min3Bpm = if (nextSec == 180 && curBpm != null) curBpm else st.min3Bpm,
                            min5Bpm = if (nextSec == 300 && curBpm != null) curBpm else st.min5Bpm,
                            min10Bpm = if (nextSec == 600 && curBpm != null) curBpm else st.min10Bpm
                        )
                        if (nextSec >= 600) {
                            ThresholdNotificationHelper.triggerHaptic(getApplication())
                            finishAndSaveStandTest("Completed full 10-minute stand test")
                            break
                        }
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun feedStandTestSample(log: PotsLogEntity) {
        if (log.bpm <= 35.0) return
        val st = _standTest.value
        when (st.phase) {
            StandTestPhase.LYING_BASELINE -> {
                val samples = st.baselineSamples + log.bpm
                _standTest.value = st.copy(
                    baselineSamples = samples,
                    baselineAvgBpm = samples.average(),
                    currentBpm = log.bpm
                )
            }
            StandTestPhase.READY_TO_STAND -> {
                _standTest.value = st.copy(currentBpm = log.bpm)
                if (log.posture == 1) {
                    beginStandingPhaseNow()
                }
            }
            StandTestPhase.STANDING_ACTIVE -> {
                val samples = st.standingSamples + log.bpm
                val base = st.baselineAvgBpm
                val delta = if (base != null) log.bpm - base else null
                val peak = maxOf(st.peakStandingBpm ?: 0.0, log.bpm)
                val maxDelta = if (delta != null) maxOf(st.maxDeltaBpm ?: Double.NEGATIVE_INFINITY, delta) else st.maxDeltaBpm
                _standTest.value = st.copy(
                    standingSamples = samples,
                    currentBpm = log.bpm,
                    currentDeltaBpm = delta,
                    peakStandingBpm = peak,
                    maxDeltaBpm = maxDelta
                )
            }
            else -> Unit
        }
    }
}
