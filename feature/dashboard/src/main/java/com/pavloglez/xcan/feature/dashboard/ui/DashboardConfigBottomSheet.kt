package com.pavloglez.xcan.feature.dashboard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pavloglez.xcan.core.model.ObdSensor
import com.pavloglez.xcan.core.model.SensorScanStatus
import com.pavloglez.xcan.core.ui.R
import com.pavloglez.xcan.core.ui.components.bounceClick
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisHigh
import com.pavloglez.xcan.core.ui.theme.ChassisLow
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.GridGrayBright
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardConfigBottomSheet(
    allSensors: List<ObdSensor>,
    selectedPids: Set<String>,
    sensorScanStatus: SensorScanStatus,
    isConnected: Boolean,
    sheetState: SheetState,
    onToggleSensor: (String, Boolean) -> Unit,
    onRescan: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChassisLow,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                    .background(GridGrayBright)
            )
        },
        modifier = modifier
    ) {
        DashboardConfigSheetContent(
            allSensors = allSensors,
            selectedPids = selectedPids,
            sensorScanStatus = sensorScanStatus,
            isConnected = isConnected,
            onToggleSensor = onToggleSensor,
            onRescan = onRescan
        )
    }
}

@Composable
fun DashboardConfigSheetContent(
    allSensors: List<ObdSensor>,
    selectedPids: Set<String>,
    sensorScanStatus: SensorScanStatus,
    isConnected: Boolean,
    onToggleSensor: (String, Boolean) -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.sheet_title_dashboard_widgets),
                color = Chalk,
                style = TelemetryType.HeadlineMd
            )
            if (isConnected && sensorScanStatus != SensorScanStatus.SCANNING) {
                TextButton(onClick = onRescan) {
                    Text(
                        text = stringResource(R.string.btn_rescan_sensors),
                        color = Vermilion,
                        style = TelemetryType.LabelLg
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))

        val subtitleText = when {
            !isConnected -> stringResource(R.string.sheet_subtitle_scan_idle)
            sensorScanStatus == SensorScanStatus.SCANNING -> stringResource(R.string.sheet_subtitle_scanning)
            sensorScanStatus == SensorScanStatus.COMPLETED -> stringResource(
                R.string.sheet_subtitle_scan_complete,
                allSensors.size
            )
            sensorScanStatus == SensorScanStatus.FAILED -> stringResource(R.string.sheet_subtitle_scan_failed)
            else -> stringResource(R.string.sheet_subtitle_dashboard_widgets)
        }

        Text(
            text = subtitleText,
            color = SubGridText,
            style = TelemetryType.BodyMd
        )

        AnimatedVisibility(
            visible = sensorScanStatus == SensorScanStatus.SCANNING,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                color = Vermilion,
                trackColor = GridGray
            )
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(allSensors, key = { it.pid }) { sensor ->
                val isChecked = sensor.pid in selectedPids
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(XCanTokens.CornerSmall))
                        .background(if (isChecked) ChassisHigh else ChassisLowest)
                        .border(
                            XCanTokens.BorderHairline,
                            if (isChecked) Vermilion else GridGray,
                            RoundedCornerShape(XCanTokens.CornerSmall)
                        )
                        .bounceClick(
                            role = Role.Checkbox,
                            onClick = { onToggleSensor(sensor.pid, !isChecked) }
                        )
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isChecked,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = Vermilion,
                            uncheckedColor = SubGridText,
                            checkmarkColor = ChassisLowest
                        )
                    )
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(
                            text = "${sensor.displayName.uppercase()} [${sensor.pid}]",
                            color = Chalk,
                            style = TelemetryType.LabelLg
                        )
                        Text(
                            text = "PID ${sensor.pid} · UNIT: ${sensor.unit.uppercase()}",
                            color = SubGridText,
                            style = TelemetryType.LabelSm
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
