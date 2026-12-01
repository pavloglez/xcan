package com.pavloglez.xcan.core.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisHigh
import com.pavloglez.xcan.core.ui.theme.ChassisLow
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.GridGrayBright
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.core.ui.theme.XCanTokens

data class ChassisVehicleItem(
    val id: String,
    val name: String,
    val year: Int,
    val make: String,
    val model: String,
    val odometerKm: Int
)

/**
 * Unified Zero-Glass vehicle garage sheet with drag-to-dismiss momentum and inline registration.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChassisVehicleSheet(
    vehicles: List<ChassisVehicleItem>,
    activeVehicleId: String?,
    onSelectVehicle: (ChassisVehicleItem) -> Unit,
    onAddVehicle: (make: String, model: String, year: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    startInAddMode: Boolean = false
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var addingMode by remember { mutableStateOf(startInAddMode || vehicles.isEmpty()) }
    var yearText by remember { mutableStateOf("2020") }
    var make by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }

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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ModuleHeader(
                indexTag = "[GARAGE]",
                title = if (addingMode) "REGISTER CHASSIS" else "SELECT ACTIVE CHASSIS",
                trailingText = "${vehicles.size} SAVED"
            )

            if (!subtitle.isNullOrBlank() && !addingMode) {
                Text(
                    text = subtitle.uppercase(),
                    style = TelemetryType.BodySm,
                    color = SubGridText
                )
            }

            AnimatedContent(
                targetState = addingMode,
                transitionSpec = {
                    fadeIn(XCanSprings.defaultUi()) togetherWith fadeOut(XCanSprings.defaultUi())
                },
                label = "garageSheetMode"
            ) { isAdding ->
                if (!isAdding) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(vehicles, key = { it.id }) { car ->
                                val selected = car.id == activeVehicleId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(XCanTokens.CornerSmall))
                                        .background(if (selected) ChassisHigh else ChassisLowest)
                                        .border(
                                            XCanTokens.BorderHairline,
                                            if (selected) Vermilion else GridGray,
                                            RoundedCornerShape(XCanTokens.CornerSmall)
                                        )
                                        .bounceClick(
                                            role = Role.Button,
                                            onClick = { onSelectVehicle(car) }
                                        )
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DirectionsCar,
                                            contentDescription = null,
                                            tint = if (selected) Vermilion else Chalk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = car.name.uppercase(),
                                                style = TelemetryType.LabelLg,
                                                color = Chalk
                                            )
                                            Text(
                                                text = "${car.year} · ${car.make.uppercase()} · ${car.odometerKm} KM",
                                                style = TelemetryType.LabelSm,
                                                color = SubGridText
                                            )
                                        }
                                    }
                                    if (selected) {
                                        Text(
                                            text = "[ACTIVE]",
                                            style = TelemetryType.LabelSm,
                                            color = Vermilion
                                        )
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TactileKey(
                                label = "NEW VEHICLE",
                                variant = TactileKeyVariant.VERMILION,
                                onClick = { addingMode = true },
                                modifier = Modifier.weight(1f)
                            )
                            TactileKey(
                                label = "CLOSE",
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = yearText,
                            onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                            label = { Text("MODEL YEAR", style = TelemetryType.LabelSm) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = make,
                            onValueChange = { make = it },
                            label = { Text("MAKE (E.G. MAZDA)", style = TelemetryType.LabelSm) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = model,
                            onValueChange = { model = it },
                            label = { Text("MODEL (E.G. 3 2.5L)", style = TelemetryType.LabelSm) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TactileKey(
                                label = "SAVE",
                                variant = TactileKeyVariant.VERMILION,
                                enabled = make.isNotBlank() && model.isNotBlank() && (yearText.toIntOrNull() != null),
                                onClick = {
                                    val yr = yearText.toIntOrNull() ?: 2020
                                    onAddVehicle(make.trim(), model.trim(), yr)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            TactileKey(
                                label = "CANCEL",
                                onClick = {
                                    if (vehicles.isNotEmpty() && !startInAddMode) {
                                        addingMode = false
                                    } else {
                                        onDismiss()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
