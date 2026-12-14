package com.example

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ble.BleConnectionPhase
import com.example.ble.BlePodState
import com.example.ble.ThresholdNotificationHelper
import com.example.ui.components.PodSettingsSheet
import com.example.ui.components.TriggerModalSheet
import com.example.ui.screens.ChartsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.StandTestScreen
import com.example.ui.theme.ActiveRangeCyan
import com.example.ui.theme.BatteryMint
import com.example.ui.theme.CardiacCoral
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PotsPodLabTheme
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SoftSlateText
import com.example.ui.theme.SurfaceStroke
import com.example.ui.theme.TriggerGold
import com.example.viewmodel.PotsLabViewModel
import com.example.widget.QuickTriggerWidgetProvider
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LabTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Live Lab", Icons.Rounded.Dashboard),
    CHARTS("7 Charts", Icons.AutoMirrored.Rounded.ShowChart),
    STAND_TEST("Stand Test", Icons.Rounded.AccessibilityNew),
    INSIGHTS("Insights", Icons.Rounded.Insights)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PotsPodLabTheme {
                PotsLabAppShell()
            }
        }
    }
}

@Composable
private fun PotsLabAppShell(
    viewModel: PotsLabViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val bleState by viewModel.bleState.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val weather by viewModel.weatherState.collectAsStateWithLifecycle()
    val selectedRange by viewModel.selectedRange.collectAsStateWithLifecycle()
    val settings by viewModel.alertSettings.collectAsStateWithLifecycle()
    val standTest by viewModel.standTest.collectAsStateWithLifecycle()
    val standHistory by viewModel.standTestHistory.collectAsStateWithLifecycle()
    val activeAlert by viewModel.activeAlert.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(LabTab.DASHBOARD) }
    var showTriggerSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var hasNotificationPerm by remember {
        mutableStateOf(ThresholdNotificationHelper.hasNotificationPermission(context))
    }

    // Back button returns to Live Lab from secondary tabs
    BackHandler(enabled = currentTab != LabTab.DASHBOARD) {
        currentTab = LabTab.DASHBOARD
    }

    // Toast / Snackbar messages
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    // Runtime BLE + Notification Permissions Launcher
    val blePermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasNotificationPerm = ThresholdNotificationHelper.hasNotificationPermission(context)
        val requiredOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            results[Manifest.permission.BLUETOOTH_SCAN] == true &&
                results[Manifest.permission.BLUETOOTH_CONNECT] == true
        } else {
            results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        }
        if (requiredOk) {
            viewModel.startBleConnect()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Bluetooth permission is needed to connect to laurs_pots_pod.")
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPerm = granted || ThresholdNotificationHelper.hasNotificationPermission(context)
        if (hasNotificationPerm) {
            scope.launch {
                snackbarHostState.showSnackbar("Threshold alert notifications enabled.")
            }
        }
    }

    // Location Permission Launcher (for Open-Meteo Barometric Weather)
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshWeather(hasLocationPermission = granted)
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar("Location denied — local barometric weather stays paused.")
            }
        }
    }

    // Check location on launch without nagging if not granted yet
    LaunchedEffect(Unit) {
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCoarse) {
            viewModel.refreshWeather(hasLocationPermission = true)
        }
    }

    // SAF Save CSV Launcher (Zero storage permissions needed!)
    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsvToUri(uri)
        }
    }

    // SAF Load CSV Launcher (Zero storage permissions needed!)
    val loadCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCsvFromUri(uri)
        }
    }

    fun requestBleConnect() {
        val hasRequiredBle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
        val needsNotifPrompt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ThresholdNotificationHelper.hasNotificationPermission(context)

        if (hasRequiredBle && !needsNotifPrompt) {
            viewModel.startBleConnect()
        } else {
            blePermissionLauncher.launch(blePermissions)
        }
    }

    fun requestWeatherRefresh() {
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCoarse) {
            viewModel.refreshWeather(true)
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    fun pinQuickTriggerWidget() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = AppWidgetManager.getInstance(context)
            val provider = ComponentName(context, QuickTriggerWidgetProvider::class.java)
            if (manager.isRequestPinAppWidgetSupported) {
                manager.requestPinAppWidget(provider, null, null)
                scope.launch {
                    snackbarHostState.showSnackbar("Confirm on your home screen to pin PotsPod Quick Triggers.")
                }
                return
            }
        }
        scope.launch {
            snackbarHostState.showSnackbar("Long-press your home screen → Widgets → PotsPod Quick Triggers.")
        }
    }

    fun shareCsv() {
        scope.launch {
            val file = viewModel.createShareableCsvFile()
            if (file == null) {
                snackbarHostState.showSnackbar("No logs available to share yet.")
                return@launch
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Laur's POTS & Sleep Lab Log")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share POTS Telemetry CSV"))
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                LabTopCommandBar(
                    bleState = bleState,
                    onConnectToggle = {
                        if (!bleState.isBackgroundServiceRunning &&
                            (bleState.phase == BleConnectionPhase.DISCONNECTED || bleState.phase == BleConnectionPhase.ERROR)
                        ) {
                            requestBleConnect()
                        } else {
                            viewModel.disconnectBle()
                        }
                    },
                    onOpenTrigger = { showTriggerSheet = true },
                    onOpenSettings = {
                        hasNotificationPerm = ThresholdNotificationHelper.hasNotificationPermission(context)
                        showSettingsSheet = true
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MidnightSurface) {
                        LabTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MidnightSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LabTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        LabTab.DASHBOARD -> DashboardScreen(
                            bleState = bleState,
                            summary = summary,
                            weather = weather,
                            selectedRange = selectedRange,
                            activeAlert = activeAlert,
                            onSelectRange = viewModel::selectTimeRange,
                            onOpenTriggerModal = { showTriggerSheet = true },
                            onDeleteTrigger = viewModel::deleteTriggerLog,
                            onSaveCsv = {
                                val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                saveCsvLauncher.launch("laurs_pots_full_log_$dateStr.csv")
                            },
                            onLoadCsv = {
                                loadCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                            },
                            onShareCsv = { shareCsv() },
                            onClearLogsRequest = { showClearDialog = true },
                            onRefreshWeather = { requestWeatherRefresh() },
                            onDismissAlert = viewModel::dismissAlertBanner,
                            onOpenChartsTab = { currentTab = LabTab.CHARTS }
                        )

                        LabTab.CHARTS -> ChartsScreen(
                            summary = summary,
                            selectedRange = selectedRange,
                            onSelectRange = viewModel::selectTimeRange
                        )

                        LabTab.STAND_TEST -> StandTestScreen(
                            bleState = bleState,
                            standTest = standTest,
                            history = standHistory,
                            onSetBaselineMinutes = viewModel::setBaselineDurationMinutes,
                            onStartTest = viewModel::startStandTest,
                            onStandUpNow = viewModel::beginStandingPhaseNow,
                            onFinishAndSave = { viewModel.finishAndSaveStandTest() },
                            onReset = viewModel::resetStandTest,
                            onDeleteHistory = viewModel::deleteStandTest,
                            onConnectPod = { requestBleConnect() }
                        )

                        LabTab.INSIGHTS -> InsightsScreen(
                            summary = summary,
                            weather = weather,
                            selectedRange = selectedRange,
                            onSelectRange = viewModel::selectTimeRange
                        )
                    }
                }
            }
        }
    }

    if (showTriggerSheet) {
        TriggerModalSheet(
            onDismiss = { showTriggerSheet = false },
            onSaveTrigger = viewModel::addTriggerMarker
        )
    }

    if (showSettingsSheet) {
        PodSettingsSheet(
            bleState = bleState,
            settings = settings,
            hasNotificationPermission = hasNotificationPerm,
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onSendTestNotification = {
                viewModel.sendTestThresholdNotification()
            },
            onPinQuickTriggerWidget = {
                showSettingsSheet = false
                pinQuickTriggerWidget()
            },
            onUpdateSettings = viewModel::updateSettings,
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MidnightSurface,
            title = { Text("Clear On-Device Logs?") },
            text = {
                Text(
                    "This deletes all ${summary.totalSavedCount} saved telemetry records from this phone. Tap Save CSV first if you want a backup."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllLogs()
                        showClearDialog = false
                    },
                    modifier = Modifier.testTag("confirm_clear_logs_button")
                ) {
                    Text("Clear All", color = CardiacCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun LabTopCommandBar(
    bleState: BlePodState,
    onConnectToggle: () -> Unit,
    onOpenTrigger: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val statusDotColor = when (bleState.phase) {
        BleConnectionPhase.CONNECTED_LIVE -> BatteryMint
        BleConnectionPhase.SYNCING_BACKLOG, BleConnectionPhase.SCANNING, BleConnectionPhase.CONNECTING -> ActiveRangeCyan
        BleConnectionPhase.ERROR -> CardiacCoral
        BleConnectionPhase.DISCONNECTED -> SoftSlateText
    }
    val isActive = bleState.isBackgroundServiceRunning ||
        (bleState.phase != BleConnectionPhase.DISCONNECTED && bleState.phase != BleConnectionPhase.ERROR)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MidnightSurface)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.lab_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = bleState.statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSlateText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onConnectToggle,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isActive) ElevatedSurface else PrimaryBlue,
                        contentColor = if (isActive) BatteryMint else Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("ble_connect_button")
                ) {
                    val icon = when (bleState.phase) {
                        BleConnectionPhase.CONNECTED_LIVE, BleConnectionPhase.SYNCING_BACKLOG -> Icons.Rounded.BluetoothConnected
                        BleConnectionPhase.SCANNING, BleConnectionPhase.CONNECTING -> Icons.Rounded.BluetoothSearching
                        else -> Icons.Rounded.Bluetooth
                    }
                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isActive) "Stop" else "Connect",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onOpenTrigger,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TriggerGold,
                        contentColor = Color(0xFF0F172A)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("header_add_trigger_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Trigger", style = MaterialTheme.typography.labelLarge)
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElevatedSurface)
                        .border(1.dp, SurfaceStroke, RoundedCornerShape(10.dp))
                        .testTag("pod_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = SoftSlateText,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
