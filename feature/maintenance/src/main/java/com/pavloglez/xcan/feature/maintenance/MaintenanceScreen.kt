package com.pavloglez.xcan.feature.maintenance

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pavloglez.xcan.core.model.CarProfile
import com.pavloglez.xcan.core.model.MaintenanceLog
import com.pavloglez.xcan.core.model.ObdConstants
import com.pavloglez.xcan.core.model.ServiceSchedule
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.GhostReadout
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.SegmentedMeter
import com.pavloglez.xcan.core.ui.components.StatusPill
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.ChassisSurface
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanTheme
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.maintenance.presentation.MaintenanceIntent
import com.pavloglez.xcan.feature.maintenance.presentation.MaintenanceState
import com.pavloglez.xcan.feature.maintenance.presentation.MaintenanceViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MaintenanceRoute(
    viewModel: MaintenanceViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    MaintenanceScreen(
        state = state,
        onAddLog = { type, notes, mileage, dtc ->
            viewModel.onIntent(MaintenanceIntent.AddLog(type, notes, mileage, dtc))
        },
        onReadOdometer = { viewModel.onIntent(MaintenanceIntent.ReadOdometerFromCar) },
        onUpdateOdometer = { viewModel.onIntent(MaintenanceIntent.UpdateOdometer(it)) },
        onDismissManualOdometer = { viewModel.onIntent(MaintenanceIntent.DismissManualOdometerPrompt) },
        onCompleteSchedule = { id, title, mileage ->
            viewModel.onIntent(MaintenanceIntent.RecordServiceCompleted(id, title, mileage))
        }
    )
}

@Composable
fun MaintenanceScreen(
    state: MaintenanceState,
    onAddLog: (serviceType: String, notes: String, mileage: Int, relatedDtc: String?) -> Unit,
    modifier: Modifier = Modifier,
    onReadOdometer: () -> Unit = {},
    onUpdateOdometer: (Int) -> Unit = {},
    onDismissManualOdometer: () -> Unit = {},
    onCompleteSchedule: (String, String, Int) -> Unit = { _, _, _ -> }
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val distUnit = if (state.useMetric) "km" else "mi"
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ChassisSurface,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(XCanTokens.CornerSmall),
                containerColor = Vermilion,
                contentColor = ChassisLowest
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add Log"
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(ChassisSurface)
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = XCanTokens.ScreenMargin,
                vertical = XCanTokens.SpaceMd
            ),
            verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
        ) {
            // 1. ODOMETER & VEHICLE HEADER CHASSIS
            item(key = "odo_header") {
                val carTitle = state.activeCar?.let { "Maintenance - ${it.name}" } ?: "Maintenance Registry"
                val displayOdo = if (state.useMetric) {
                    state.odometerReading
                } else {
                    (state.odometerReading * ObdConstants.KMH_TO_MPH).toInt()
                }
                ChassisPanel(showCrosshairs = true, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = carTitle,
                            style = TelemetryType.HeadlineMd,
                            color = Chalk
                        )
                        ModuleHeader(
                            indexTag = "[PID 01A6]",
                            jpLabel = "距離計",
                            title = "ECU ODOMETER TELEMETRY",
                            trailingText = distUnit.uppercase()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            GhostReadout(
                                valueText = "$displayOdo",
                                unitText = distUnit.uppercase(),
                                ghostPattern = "888888",
                                valueStyle = TelemetryType.HeadlineXlMobile
                            )
                            TactileKey(
                                label = if (state.isReadingOdometer) "READING..." else "SYNC 01A6",
                                icon = Icons.Filled.Speed,
                                compact = true,
                                enabled = !state.isReadingOdometer,
                                onClick = onReadOdometer
                            )
                        }
                    }
                }
            }

            // 2. SERVICE INTERVAL SCHEDULES
            if (state.schedules.isNotEmpty()) {
                item(key = "schedules_header") {
                    Text("SCHEDULED INTERVAL MATRIX", style = TelemetryType.LabelMd, color = SubGridText)
                }
                items(state.schedules, key = { it.id }) { sched ->
                    ServiceScheduleChassisCard(
                        schedule = sched,
                        currentOdometerKm = state.odometerReading,
                        onComplete = { onCompleteSchedule(sched.id, sched.title, state.odometerReading) }
                    )
                }
            }

            // 3. MAINTENANCE HISTORY REGISTRY
            item(key = "logs_title") {
                ModuleHeader(
                    indexTag = "[LOGBOOK]",
                    title = "SERVICE HISTORY",
                    trailingText = "${state.logs.size} RECORDS"
                )
            }

            if (!state.isLoading && state.logs.isEmpty()) {
                item(key = "empty_maint") {
                    ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No logs found. Tap + to add.",
                            style = TelemetryType.BodyMd,
                            color = SubGridText
                        )
                    }
                }
            } else {
                items(state.logs, key = { it.id }) { log ->
                    ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = log.serviceType,
                                    style = TelemetryType.HeadlineMd,
                                    color = Chalk
                                )
                                StatusPill(
                                    label = dateFormat.format(Date(log.dateMs)).uppercase()
                                )
                            }
                            if (log.notes.isNotBlank()) {
                                Text(
                                    text = log.notes,
                                    style = TelemetryType.BodyMd,
                                    color = Chalk
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Mileage: ${log.mileage} $distUnit",
                                    style = TelemetryType.LabelMd,
                                    color = Amber
                                )
                                log.relatedDtc?.takeIf { it.isNotBlank() }?.let { dtc ->
                                    Text(
                                        text = "[DTC: $dtc]",
                                        style = TelemetryType.LabelSm,
                                        color = Vermilion
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(64.dp)) }
        }
    }

    if (showAddDialog) {
        AddMaintenanceLogDialog(
            unit = distUnit,
            onSave = { type, notes, mileage, dtc ->
                onAddLog(type, notes, mileage, dtc)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    if (state.promptManualOdometer) {
        ManualOdometerDialog(
            initialKm = state.odometerReading,
            onConfirm = onUpdateOdometer,
            onDismiss = onDismissManualOdometer
        )
    }
}

@Composable
private fun ServiceScheduleChassisCard(
    schedule: ServiceSchedule,
    currentOdometerKm: Int,
    onComplete: () -> Unit
) {
    val drivenKm = (currentOdometerKm - (schedule.lastServiceMileage ?: currentOdometerKm)).coerceAtLeast(0)
    val ratio = if (schedule.intervalKm > 0) drivenKm.toFloat() / schedule.intervalKm.toFloat() else 0f

    ChassisPanel(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(schedule.title.uppercase(), style = TelemetryType.HeadlineMd, color = Chalk)
                    Text(
                        text = "$drivenKm / ${schedule.intervalKm} KM SINCE LAST SERVICE",
                        style = TelemetryType.LabelSm,
                        color = SubGridText
                    )
                }
                TactileKey(
                    label = "DONE",
                    icon = Icons.Filled.Check,
                    compact = true,
                    variant = if (ratio >= 0.9f) TactileKeyVariant.VERMILION else TactileKeyVariant.CHARCOAL,
                    onClick = onComplete
                )
            }
            SegmentedMeter(
                fraction = ratio.coerceIn(0f, 1f),
                segments = 14,
                segmentHeight = 10.dp
            )
        }
    }
}

@Composable
private fun AddMaintenanceLogDialog(
    unit: String,
    onSave: (String, String, Int, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var serviceType by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var mileageText by remember { mutableStateOf("") }
    var relatedDtc by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        ChassisPanel(showCrosshairs = true, modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Add Maintenance Log",
                    style = TelemetryType.HeadlineMd,
                    color = Chalk
                )
                OutlinedTextField(
                    value = serviceType,
                    onValueChange = { serviceType = it },
                    label = { Text("Service Type") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mileageText,
                    onValueChange = { mileageText = it.filter(Char::isDigit) },
                    label = { Text("Mileage ($unit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = relatedDtc,
                    onValueChange = { relatedDtc = it.uppercase() },
                    label = { Text("Related DTC (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TactileKey(
                        label = "Save",
                        variant = TactileKeyVariant.VERMILION,
                        enabled = serviceType.isNotBlank() && mileageText.toIntOrNull() != null,
                        onClick = {
                            onSave(
                                serviceType.trim(),
                                notes.trim(),
                                mileageText.toIntOrNull() ?: 0,
                                relatedDtc.trim().ifBlank { null }
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TactileKey(
                        label = "Cancel",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualOdometerDialog(
    initialKm: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf(initialKm.toString()) }
    Dialog(onDismissRequest = onDismiss) {
        ChassisPanel(inverted = true, modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModuleHeader(
                    indexTag = "[01A6 UNSUPPORTED]",
                    title = "ENTER ODOMETER (KM)",
                    inverted = true
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.filter(Char::isDigit) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TactileKey(
                        label = "UPDATE",
                        variant = TactileKeyVariant.VERMILION,
                        enabled = input.toIntOrNull() != null,
                        onClick = { onConfirm(input.toIntOrNull() ?: initialKm) },
                        modifier = Modifier.weight(1f)
                    )
                    TactileKey(
                        label = "CANCEL",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MaintenanceScreenPreview() {
    XCanTheme {
        MaintenanceScreen(
            state = MaintenanceState(
                isLoading = false,
                useMetric = true,
                activeCar = CarProfile("1", "2018 Mazda 3", "Mazda", "3 2.5L", 2018, true, 94120),
                logs = listOf(
                    MaintenanceLog("1", "1", "Oil & Filter", 1700000000000L, 90000, 65.0, "0W-20 Synthetic", null)
                )
            ),
            onAddLog = { _, _, _, _ -> }
        )
    }
}
