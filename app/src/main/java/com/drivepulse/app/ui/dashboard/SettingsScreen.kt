package com.drivepulse.app.ui.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivepulse.app.data.local.PairedCarConfig
import com.drivepulse.app.data.local.SavedPlace
import com.drivepulse.app.ui.theme.ActionButtonBorder
import com.drivepulse.app.ui.theme.ActionButtonFill
import com.drivepulse.app.ui.theme.AmberWarning
import com.drivepulse.app.ui.theme.CoolSilver
import com.drivepulse.app.ui.theme.CoralMuted
import com.drivepulse.app.ui.theme.HairlineBorder
import com.drivepulse.app.ui.theme.IndigoSurface
import com.drivepulse.app.ui.theme.IndigoSurfaceElevated
import com.drivepulse.app.ui.theme.ObsidianBg
import com.drivepulse.app.ui.theme.SageMint
import com.drivepulse.app.ui.theme.SlateControlBorder
import com.drivepulse.app.ui.theme.SlateControlFill
import com.drivepulse.app.ui.theme.SwitchTrackActive
import com.drivepulse.app.ui.theme.TextMuted
import com.drivepulse.app.ui.theme.TextPrimary
import com.drivepulse.app.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    carConfig: PairedCarConfig,
    readiness: ReadinessStatus,
    devices: List<BluetoothDeviceItem>,
    savedPlaces: List<SavedPlace>,
    tripCount: Int,
    diagnosticsText: String,
    isFetchingLocation: Boolean,
    onBack: () -> Unit,
    onRefreshDevices: () -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onSelectCar: (String?, String?) -> Unit,
    onToggleRequireAndroidAuto: (Boolean) -> Unit,
    onToggleAutoMergeShortStops: (Boolean) -> Unit,
    onTogglePostDriveSummary: (Boolean) -> Unit,
    onRequestSaveCurrentLocation: (label: String) -> Unit,
    onDeleteSavedPlace: (SavedPlace) -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onRestoreJsonBackup: () -> Unit,
    onExportCsv: () -> Unit,
    onShareCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onCopyDiagnostics: () -> Unit,
    onClearDiagnostics: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showBluetoothSheet by remember { mutableStateOf(false) }
    var showSavedPlacesSheet by remember { mutableStateOf(false) }
    var showDiagnosticsSheet by remember { mutableStateOf(false) }
    var showAddPlaceDialog by remember { mutableStateOf(false) }
    var newPlaceName by remember { mutableStateOf("") }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBg)
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = "Settings",
                        color = TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Offline-first · local storage & triggers",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1) DATA & BACKUP
            item {
                TonalSectionCard(verticalSpacing = 10.dp) {
                    SectionMicroHeader(
                        icon = Icons.Rounded.Storage,
                        title = "Data & Backup"
                    )

                    // Primary: Full Backup (.json)
                    Button(
                        onClick = onExportJsonBackup,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SlateControlFill,
                            contentColor = TextPrimary
                        ),
                        border = BorderStroke(1.dp, SlateControlBorder),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Full Backup (.json)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }

                    // Secondary: Restore (.json)
                    OutlinedButton(
                        onClick = onRestoreJsonBackup,
                        border = BorderStroke(1.dp, ActionButtonBorder),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ActionButtonFill,
                            contentColor = TextPrimary
                        ),
                        contentPadding = PaddingValues(vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restore (.json)", fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    }

                    // Tertiary: Export / Share / Import CSV
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactDataButton(
                            icon = Icons.Rounded.Download,
                            label = "Export CSV",
                            enabled = tripCount > 0,
                            onClick = onExportCsv,
                            modifier = Modifier.weight(1f)
                        )
                        CompactDataButton(
                            icon = Icons.Rounded.Share,
                            label = "Share CSV",
                            enabled = tripCount > 0,
                            onClick = onShareCsv,
                            modifier = Modifier.weight(1f)
                        )
                        CompactDataButton(
                            icon = Icons.Rounded.Upload,
                            label = "Import CSV",
                            enabled = true,
                            onClick = onImportCsv,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 2) BACKGROUND READINESS
            item {
                TonalSectionCard(verticalSpacing = 10.dp) {
                    SectionMicroHeader(
                        icon = Icons.Rounded.Shield,
                        title = "Background Readiness"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReadinessPill(
                            ready = readiness.hasBackgroundLocation,
                            readyLabel = "All-Time Location",
                            fixLabel = "Fix Location",
                            onClick = onOpenLocationSettings,
                            modifier = Modifier.weight(1f)
                        )
                        ReadinessPill(
                            ready = readiness.isBatteryUnrestricted,
                            readyLabel = "Battery Unrestricted",
                            fixLabel = "Fix Battery",
                            onClick = onOpenBatterySettings,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3) AUTO-DRIVE & NOTIFICATIONS
            item {
                TonalSectionCard(verticalSpacing = 2.dp) {
                    SectionMicroHeader(
                        icon = Icons.Rounded.DirectionsCar,
                        title = "Auto-Drive & Notifications"
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    SettingsSwitchRow(
                        title = "Require Android Auto",
                        subtitle = "Works with wired USB & wireless Android Auto",
                        checked = carConfig.requireAndroidAuto,
                        onCheckedChange = onToggleRequireAndroidAuto
                    )
                    HorizontalDivider(color = HairlineBorder)
                    SettingsSwitchRow(
                        title = "Auto-merge short stops (≤10 min)",
                        subtitle = "Combines quick pit stops (skips round trips)",
                        checked = carConfig.autoMergeShortStops,
                        onCheckedChange = onToggleAutoMergeShortStops
                    )
                    HorizontalDivider(color = HairlineBorder)
                    SettingsSwitchRow(
                        title = "Post-Drive Summary Notification",
                        subtitle = "Shows score, distance & time after each drive",
                        checked = carConfig.postDriveSummaryEnabled,
                        onCheckedChange = onTogglePostDriveSummary
                    )
                    HorizontalDivider(color = HairlineBorder)
                    SettingsNavRow(
                        icon = Icons.Rounded.Bluetooth,
                        title = "Car Bluetooth",
                        value = carConfig.deviceName?.takeIf { it.isNotBlank() } ?: "Auto",
                        onClick = {
                            onRefreshDevices()
                            showBluetoothSheet = true
                        }
                    )
                }
            }

            // 4) PLACES & DIAGNOSTICS
            item {
                TonalSectionCard(verticalSpacing = 2.dp) {
                    SectionMicroHeader(
                        icon = Icons.Rounded.Place,
                        title = "Places & Diagnostics"
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    SettingsNavRow(
                        icon = Icons.Rounded.Place,
                        title = "Saved Places",
                        value = "${savedPlaces.size} saved",
                        onClick = { showSavedPlacesSheet = true }
                    )
                    HorizontalDivider(color = HairlineBorder)
                    SettingsNavRow(
                        icon = Icons.Rounded.BugReport,
                        title = "Diagnostics Log",
                        value = "Last 60 events",
                        onClick = {
                            onRefreshDiagnostics()
                            showDiagnosticsSheet = true
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Car Bluetooth picker modal
    if (showBluetoothSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBluetoothSheet = false },
            containerColor = IndigoSurface,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Car Bluetooth Trigger",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Pin your car's head unit so auto-tracking always matches reliably.",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(4.dp))

                PickerDeviceRow(
                    title = "Auto-detect any Car Bluetooth",
                    subtitle = "Default handsfree / car audio filter",
                    selected = carConfig.deviceAddress == null,
                    onClick = {
                        onSelectCar(null, null)
                        showBluetoothSheet = false
                    }
                )

                if (devices.isEmpty()) {
                    Text(
                        text = "No paired Bluetooth devices found (check Bluetooth & Nearby Devices permission).",
                        color = TextMuted,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    devices.forEach { device ->
                        PickerDeviceRow(
                            title = device.name,
                            subtitle = device.address,
                            selected = carConfig.deviceAddress.equals(device.address, ignoreCase = true),
                            onClick = {
                                onSelectCar(device.name, device.address)
                                showBluetoothSheet = false
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Saved Places modal sheet
    if (showSavedPlacesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSavedPlacesSheet = false },
            containerColor = IndigoSurface,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Saved Places",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Checked first (300 m radius) before Nominatim or offline Geocoder.",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                Button(
                    enabled = !isFetchingLocation,
                    onClick = {
                        newPlaceName = ""
                        showAddPlaceDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SlateControlFill,
                        contentColor = TextPrimary
                    ),
                    border = BorderStroke(1.dp, SlateControlBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isFetchingLocation) {
                        CircularProgressIndicator(
                            color = TextPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Getting GPS fix...", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("+ Save Current Location", fontWeight = FontWeight.SemiBold)
                    }
                }

                if (savedPlaces.isEmpty()) {
                    Text(
                        text = "No saved places yet. Add one here or from any trip's Edit dialog.",
                        color = TextMuted,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    savedPlaces.forEach { place ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(IndigoSurfaceElevated)
                                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Place,
                                contentDescription = null,
                                tint = CoolSilver,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = place.name,
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%.4f, %.4f · %.0f m radius",
                                        place.latitude,
                                        place.longitude,
                                        place.radiusMeters
                                    ),
                                    style = TabularStyle.copy(color = TextMuted, fontSize = 11.5.sp)
                                )
                            }
                            IconButton(onClick = { onDeleteSavedPlace(place) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete ${place.name}",
                                    tint = CoralMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Add Saved Place label dialog
    if (showAddPlaceDialog) {
        AlertDialog(
            onDismissRequest = { showAddPlaceDialog = false },
            containerColor = IndigoSurfaceElevated,
            titleContentColor = TextPrimary,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, tint = CoolSilver, modifier = Modifier.size(20.dp))
                    Text("Save Current Location", fontWeight = FontWeight.SemiBold)
                }
            },
            text = {
                OutlinedTextField(
                    value = newPlaceName,
                    onValueChange = { newPlaceName = it.replace("\n", " ").take(48) },
                    label = { Text("Place label", color = TextSecondary) },
                    placeholder = { Text("e.g., Chitilappilly, Office, Gym", color = TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = SlateControlBorder,
                        unfocusedBorderColor = HairlineBorder,
                        cursorColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = newPlaceName.isNotBlank(),
                    onClick = {
                        val label = newPlaceName.trim()
                        showAddPlaceDialog = false
                        onRequestSaveCurrentLocation(label)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SlateControlFill,
                        contentColor = TextPrimary
                    ),
                    border = BorderStroke(1.dp, SlateControlBorder),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPlaceDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    // Diagnostics Log modal sheet
    if (showDiagnosticsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDiagnosticsSheet = false },
            containerColor = IndigoSurface,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Diagnostics Log",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = diagnosticsText.isNotBlank(),
                            onClick = onCopyDiagnostics,
                            border = BorderStroke(1.dp, ActionButtonBorder),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Copy", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            enabled = diagnosticsText.isNotBlank(),
                            onClick = onClearDiagnostics,
                            border = BorderStroke(1.dp, HairlineBorder),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Clear", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 420.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(IndigoSurfaceElevated)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = diagnosticsText.ifBlank {
                            "No tracking events recorded yet. Recent Bluetooth, Android Auto, geocoding, and save events will appear here locally."
                        },
                        color = if (diagnosticsText.isNotBlank()) TextSecondary else TextMuted,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        fontFamily = if (diagnosticsText.isNotBlank()) FontFamily.Monospace else FontFamily.Default
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun CompactDataButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) ActionButtonFill else IndigoSurfaceElevated.copy(alpha = 0.5f))
            .border(1.dp, if (enabled) ActionButtonBorder else HairlineBorder, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) TextSecondary else TextMuted,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            color = if (enabled) TextPrimary else TextMuted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ReadinessPill(
    ready: Boolean,
    readyLabel: String,
    fixLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (ready) SageMint else AmberWarning
    Surface(
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (ready) readyLabel else fixLabel,
                color = accent,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = TextMuted, fontSize = 11.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = SwitchTrackActive,
                checkedBorderColor = SwitchTrackActive,
                uncheckedThumbColor = CoolSilver,
                uncheckedTrackColor = SlateControlFill,
                uncheckedBorderColor = SlateControlBorder
            )
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CoolSilver,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            color = TextSecondary,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun PickerDeviceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(if (selected) SlateControlFill else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) SlateControlBorder else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = TextMuted, fontSize = 11.5.sp)
        }
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) TextPrimary else TextMuted
        )
    }
}
