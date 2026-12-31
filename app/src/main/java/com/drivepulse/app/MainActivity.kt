package com.drivepulse.app

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.drivepulse.app.data.local.DiagnosticsLog
import com.drivepulse.app.domain.BackupSerializer
import com.drivepulse.app.domain.CsvExporter
import com.drivepulse.app.domain.TripNameResolver
import com.drivepulse.app.service.DriveTrackerService
import com.drivepulse.app.ui.dashboard.BluetoothDeviceItem
import com.drivepulse.app.ui.dashboard.DashboardScreen
import com.drivepulse.app.ui.dashboard.DashboardViewModel
import com.drivepulse.app.ui.dashboard.JourneyDetailScreen
import com.drivepulse.app.ui.dashboard.SettingsScreen
import com.drivepulse.app.ui.dashboard.TripDetailScreen
import com.drivepulse.app.ui.theme.DrivePulseTheme
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: DashboardViewModel by viewModels {
        val app = application as DrivePulseApp
        DashboardViewModel.Factory(app.repository, app.preferences)
    }

    private var pairedDevices by mutableStateOf<List<BluetoothDeviceItem>>(emptyList())
    private var diagnosticsText by mutableStateOf("")
    private var isFetchingLocation by mutableStateOf(false)
    private var locationCancelToken: CancellationTokenSource? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshSystemReadiness()
        refreshPairedDevices()
    }

    private val csvSaveLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val tripsSnapshot = viewModel.uiState.value.allTrips
            lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    CsvExporter.writeCsvToUri(this@MainActivity, uri, tripsSnapshot)
                }
                Toast.makeText(
                    this@MainActivity,
                    if (ok) "Saved ${tripsSnapshot.size} trips to CSV" else "Could not save CSV file",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private val csvImportLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                val imported = withContext(Dispatchers.IO) {
                    CsvExporter.readCsvFromUri(this@MainActivity, uri)
                }
                if (imported.isNotEmpty()) {
                    viewModel.importTrips(imported)
                    Toast.makeText(
                        this@MainActivity,
                        "Imported ${imported.size} trips",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        "No valid DrivePulse trips found in CSV",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private val jsonBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                val backup = withContext(Dispatchers.IO) {
                    viewModel.buildFullBackup()
                }
                val ok = withContext(Dispatchers.IO) {
                    BackupSerializer.writeBackupToUri(this@MainActivity, uri, backup)
                }
                val placesPart = if (backup.savedPlaces.isNotEmpty()) {
                    ", ${backup.savedPlaces.size} places"
                } else {
                    ""
                }
                Toast.makeText(
                    this@MainActivity,
                    if (ok) {
                        "Backed up ${backup.trips.size} trips, ${backup.journeys.size} journeys$placesPart & ${backup.events.size} events"
                    } else {
                        "Could not save JSON backup"
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private val jsonRestoreLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                val backup = withContext(Dispatchers.IO) {
                    BackupSerializer.readBackupFromUri(this@MainActivity, uri)
                }
                if (backup == null) {
                    Toast.makeText(
                        this@MainActivity,
                        "Invalid DrivePulse JSON backup file",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@launch
                }
                viewModel.restoreFullBackup(backup) { result ->
                    val summary = buildString {
                        append("Restored ${result.tripsAdded} trips")
                        if (result.journeysAdded > 0) append(", ${result.journeysAdded} journeys")
                        if (result.savedPlacesAdded > 0) append(", ${result.savedPlacesAdded} places")
                        if (result.eventsAdded > 0) append(", ${result.eventsAdded} events")
                        if (result.tripsSkipped > 0) append(" (${result.tripsSkipped} duplicates skipped)")
                    }
                    Toast.makeText(this@MainActivity, summary, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        requestEssentialPermissions()
        handleTripDeepLink(intent)

        setContent {
            DrivePulseTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val selectedTrip = uiState.selectedTrip
                val selectedJourney = uiState.selectedJourney

                when {
                    selectedTrip != null -> {
                        TripDetailScreen(
                            trip = selectedTrip,
                            events = uiState.selectedTripEvents,
                            routeComparison = uiState.selectedTripRouteComparison,
                            onBack = { viewModel.closeTripDetail() },
                            onDelete = { viewModel.deleteTrip(selectedTrip) },
                            onUpdateTripNameAndNote = { name, note ->
                                viewModel.updateTripNameAndNote(selectedTrip.id, name, note)
                            },
                            onSavePlace = { name, lat, lng ->
                                viewModel.savePlace(name, lat, lng)
                                Toast.makeText(
                                    this@MainActivity,
                                    "Saved \"$name\" to Saved Places",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                    selectedJourney != null -> {
                        JourneyDetailScreen(
                            summary = selectedJourney,
                            onBack = { viewModel.closeJourneyDetail() },
                            onOpenLeg = { legId -> viewModel.openTripDetail(legId) },
                            onUngroup = { viewModel.ungroupJourney(selectedJourney.journey.id) }
                        )
                    }
                    uiState.isSettingsOpen -> {
                        SettingsScreen(
                            carConfig = uiState.pairedCarConfig,
                            readiness = uiState.readiness,
                            devices = pairedDevices,
                            savedPlaces = uiState.savedPlaces,
                            tripCount = uiState.totalTripsLogged,
                            diagnosticsText = diagnosticsText,
                            isFetchingLocation = isFetchingLocation,
                            onBack = { viewModel.closeSettings() },
                            onRefreshDevices = { refreshPairedDevices() },
                            onRefreshDiagnostics = { refreshDiagnostics() },
                            onSelectCar = { name, address ->
                                viewModel.selectPairedCar(name, address)
                            },
                            onToggleRequireAndroidAuto = { required ->
                                viewModel.setRequireAndroidAuto(required)
                            },
                            onToggleAutoMergeShortStops = { enabled ->
                                viewModel.setAutoMergeShortStops(enabled)
                            },
                            onTogglePostDriveSummary = { enabled ->
                                viewModel.setPostDriveSummaryEnabled(enabled)
                            },
                            onRequestSaveCurrentLocation = { label ->
                                saveCurrentLocationAsPlace(label)
                            },
                            onDeleteSavedPlace = { place ->
                                viewModel.deleteSavedPlace(place)
                                Toast.makeText(
                                    this@MainActivity,
                                    "Removed \"${place.name}\"",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onOpenLocationSettings = { openAppDetailsSettings() },
                            onOpenBatterySettings = { openBatterySettings() },
                            onExportJsonBackup = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                jsonBackupLauncher.launch("DrivePulse_Backup_$stamp.json")
                            },
                            onRestoreJsonBackup = {
                                jsonRestoreLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                            },
                            onExportCsv = {
                                csvSaveLauncher.launch(CsvExporter.defaultExportFileName())
                            },
                            onShareCsv = {
                                val ok = CsvExporter.exportAndShare(this, uiState.allTrips)
                                if (!ok) {
                                    Toast.makeText(this, "Could not share CSV", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onImportCsv = {
                                csvImportLauncher.launch(arrayOf("text/*", "application/csv", "*/*"))
                            },
                            onCopyDiagnostics = {
                                if (diagnosticsText.isNotBlank()) {
                                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("DrivePulse Diagnostics", diagnosticsText))
                                    Toast.makeText(this@MainActivity, "Diagnostics log copied", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onClearDiagnostics = {
                                DiagnosticsLog.clear(this@MainActivity)
                                refreshDiagnostics()
                                Toast.makeText(this@MainActivity, "Diagnostics log cleared", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                    else -> {
                        DashboardScreen(
                            uiState = uiState,
                            onSelectSummaryRange = { viewModel.selectSummaryRange(it) },
                            onSelectTab = { viewModel.selectTab(it) },
                            onOpenSettings = {
                                refreshPairedDevices()
                                refreshDiagnostics()
                                viewModel.openSettings()
                            },
                            onOpenTripDetail = { viewModel.openTripDetail(it) },
                            onOpenJourneyDetail = { viewModel.openJourneyDetail(it) },
                            onCreateJourneyFromTrips = { name, ids ->
                                viewModel.createJourneyFromTrips(name, ids)
                            },
                            onMergeTrips = { ids ->
                                val app = application as DrivePulseApp
                                viewModel.mergeTrips(
                                    tripIds = ids,
                                    resolveName = { first, last ->
                                        val savedPlaces = app.repository.getAllSavedPlaces()
                                        TripNameResolver.resolveTripName(
                                            context = applicationContext,
                                            startLat = first.startLat,
                                            startLng = first.startLng,
                                            endLat = last.endLat,
                                            endLng = last.endLng,
                                            startTimeMillis = first.startTimeMillis,
                                            savedPlaces = savedPlaces
                                        )
                                    },
                                    onComplete = { merged ->
                                        if (merged != null) {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Merged ${ids.size} trips into \"${merged.tripName}\"",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                )
                            },
                            onStartActiveJourney = { name -> viewModel.startActiveJourney(name) },
                            onFinishActiveJourney = { viewModel.finishActiveJourney() },
                            onOpenLocationSettings = { openAppDetailsSettings() },
                            onOpenBatterySettings = { openBatterySettings() },
                            onToggleLiveTracking = {
                                if (uiState.liveTelemetry.isTracking || uiState.liveTelemetry.awaitingAndroidAuto) {
                                    DriveTrackerService.stop(this)
                                } else {
                                    DriveTrackerService.start(this)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTripDeepLink(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshSystemReadiness()
        refreshPairedDevices()
        refreshDiagnostics()
    }

    override fun onDestroy() {
        locationCancelToken?.cancel()
        locationCancelToken = null
        super.onDestroy()
    }

    private fun handleTripDeepLink(intent: Intent?) {
        if (intent?.hasExtra(DriveTrackerService.EXTRA_TRIP_ID) != true) return
        val tripId = intent.getLongExtra(DriveTrackerService.EXTRA_TRIP_ID, -1L)
        intent.removeExtra(DriveTrackerService.EXTRA_TRIP_ID)
        if (tripId > 0L) {
            viewModel.openTripDetail(tripId)
        }
    }

    private fun saveCurrentLocationAsPlace(label: String) {
        val cleanLabel = label.trim()
        if (cleanLabel.isEmpty()) return

        val hasFine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            Toast.makeText(this, "Location permission required to save current place", Toast.LENGTH_SHORT).show()
            return
        }

        locationCancelToken?.cancel()
        val token = CancellationTokenSource()
        locationCancelToken = token
        isFetchingLocation = true

        val fusedClient = LocationServices.getFusedLocationProviderClient(this)
        val priority = if (hasFine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY

        fun finishWithLocation(lat: Double, lng: Double) {
            isFetchingLocation = false
            viewModel.savePlace(cleanLabel, lat, lng)
            Toast.makeText(this, "Saved \"$cleanLabel\" at current location", Toast.LENGTH_SHORT).show()
        }

        fun tryLastLocationFallback() {
            try {
                fusedClient.lastLocation
                    .addOnSuccessListener { last ->
                        if (last != null) {
                            finishWithLocation(last.latitude, last.longitude)
                        } else {
                            isFetchingLocation = false
                            Toast.makeText(this, "Could not get GPS fix. Try outdoors.", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .addOnFailureListener {
                        isFetchingLocation = false
                        Toast.makeText(this, "Could not fetch current location", Toast.LENGTH_SHORT).show()
                    }
            } catch (_: SecurityException) {
                isFetchingLocation = false
                Toast.makeText(this, "Location permission denied", Toast.LENGTH_SHORT).show()
            }
        }

        try {
            fusedClient.getCurrentLocation(priority, token.token)
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        finishWithLocation(loc.latitude, loc.longitude)
                    } else {
                        tryLastLocationFallback()
                    }
                }
                .addOnFailureListener {
                    tryLastLocationFallback()
                }
        } catch (_: SecurityException) {
            isFetchingLocation = false
            Toast.makeText(this, "Location permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshDiagnostics() {
        diagnosticsText = DiagnosticsLog.getDisplayText(this)
    }

    private fun refreshSystemReadiness() {
        val hasBackgroundLocation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        val isBatteryUnrestricted = powerManager.isIgnoringBatteryOptimizations(packageName)

        viewModel.updateReadiness(
            hasBackgroundLocation = hasBackgroundLocation,
            isBatteryUnrestricted = isBatteryUnrestricted
        )
    }

    private fun refreshPairedDevices() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pairedDevices = emptyList()
                return
            }
        }

        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val bonded = runCatching { btManager?.adapter?.bondedDevices }.getOrNull().orEmpty()
        pairedDevices = bonded
            .map { device ->
                BluetoothDeviceItem(
                    name = device.name?.takeIf { it.isNotBlank() } ?: "Unnamed Device",
                    address = device.address
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    private fun openAppDetailsSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        startActivity(intent)
    }

    private fun openBatterySettings() {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        runCatching { startActivity(intent) }.onFailure { openAppDetailsSettings() }
    }

    private fun requestEssentialPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            permissions += Manifest.permission.ACTIVITY_RECOGNITION
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions += Manifest.permission.BLUETOOTH_CONNECT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }
}
