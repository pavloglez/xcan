package com.pavloglez.xcan.core.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChalkSecondary
import com.pavloglez.xcan.core.ui.theme.ChassisHigh
import com.pavloglez.xcan.core.ui.theme.ChassisLow
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.ChassisSurface
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.PrimaryPeach
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import java.util.Locale

data class HwNavTab(
    val indexCode: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

/**
 * Two-tier Stitch Telemetry Spec-01 hardware header with 48dp cockpit touch targets.
 */
@Composable
fun HwTopBar(
    screenTitle: String,
    activeCarLabel: String,
    isConnected: Boolean,
    isRecording: Boolean,
    modifier: Modifier = Modifier,
    isVirtualSession: Boolean = false,
    protocolShort: String? = null,
    supplyVoltage: Float? = null,
    onCarSwitchClick: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null
) {
    val reducedMotion = rememberReducedMotion()
    val beaconAlpha = when {
        (isRecording || isVirtualSession) && !reducedMotion -> {
            val infinite = rememberInfiniteTransition(label = "statusBeacon")
            val a by infinite.animateFloat(
                initialValue = 1f,
                targetValue = 0.3f,
                animationSpec = infiniteRepeatable(
                    animation = tween(XCanTokens.BeaconPulseDuration),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "statusBeaconAlpha"
            )
            a
        }
        else -> 1f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ChassisLowest)
    ) {
        // Tier 1: Hardware telemetry status ribbon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = XCanTokens.ScreenMargin, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer { alpha = beaconAlpha }
                        .clip(CircleShape)
                        .background(
                            when {
                                isRecording -> Vermilion
                                isConnected && isVirtualSession -> Amber
                                isConnected -> RacingGreen
                                else -> SubGridText
                            }
                        )
                )
                Text(
                    text = when {
                        isRecording -> "[REC] EP-02 · XCAN-01"
                        isConnected && isVirtualSession -> "[SIM] EP-02 · XCAN-01"
                        else -> "[STBY] EP-02 · XCAN-01"
                    },
                    style = TelemetryType.LabelSm,
                    color = when {
                        isRecording -> Vermilion
                        isConnected && isVirtualSession -> Amber
                        else -> ChalkSecondary
                    }
                )
                Text(
                    text = "[+] ${(protocolShort ?: if (isConnected) "500K CAN" else "OFFLINE").uppercase()}",
                    style = TelemetryType.LabelSm,
                    color = SubGridText
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val voltageLabel = if (supplyVoltage != null) {
                    val status = if (supplyVoltage >= 11.8f) "OK" else "LOW"
                    String.format(Locale.US, "%.1fV [%s]", supplyVoltage, status)
                } else {
                    "--.-V [STBY]"
                }
                val voltageColor = when {
                    supplyVoltage == null -> SubGridText
                    supplyVoltage < 11.8f -> Amber
                    else -> RacingGreen
                }
                Text(
                    text = voltageLabel,
                    style = TelemetryType.LabelSm,
                    color = voltageColor
                )
                if (onCarSwitchClick != null) {
                    val carInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .testTag("hw_topbar_car_switcher")
                            .minimumInteractiveComponentSize()
                            .pressBounce(carInteraction)
                            .clickable(
                                interactionSource = carInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onCarSwitchClick
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                                .background(ChassisHigh)
                                .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsCar,
                                contentDescription = "Switch Vehicle",
                                tint = Chalk,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = GridGray, thickness = XCanTokens.BorderHairline)

        // Tier 2: Screen title + active vehicle chassis label
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ChassisSurface)
                .padding(horizontal = XCanTokens.ScreenMargin, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (onBackClick != null) {
                    val backInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .testTag("hw_topbar_back")
                            .minimumInteractiveComponentSize()
                            .pressBounce(backInteraction)
                            .clickable(
                                interactionSource = backInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onBackClick
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                                .background(ChassisHigh)
                                .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
                                .padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Chalk,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Text(
                    text = screenTitle.uppercase(),
                    style = TelemetryType.HeadlineMd,
                    color = Chalk,
                    maxLines = 1
                )
                Text(
                    text = "· ${activeCarLabel.uppercase()}",
                    style = TelemetryType.LabelMd,
                    color = SubGridText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = when {
                    isConnected && isVirtualSession -> "[ SIM 0x7DF ]"
                    isConnected -> "[ 0x7DF ]"
                    else -> "[ NO LINK ]"
                },
                style = TelemetryType.LabelSm,
                color = when {
                    isConnected && isVirtualSession -> Amber
                    isConnected -> PrimaryPeach
                    else -> SubGridText
                }
            )
        }

        HorizontalDivider(color = GridGray, thickness = XCanTokens.BorderHairline)
    }
}

/**
 * 4-slot boxed Stitch hardware navigation bar (`[01] DASH · [02] LOGS · [03] DTC · [04] CONF`)
 * with spring-sliding Vermilion indicator and Dynamic Type-safe height.
 */
@Composable
fun HwBottomNav(
    tabs: List<HwNavTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ChassisLowest)
    ) {
        HorizontalDivider(color = GridGray, thickness = XCanTokens.BorderHairline)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = XCanTokens.NavBarHeight)
        ) {
            val slotCount = tabs.size.coerceAtLeast(1)
            val slotWidth = maxWidth / slotCount
            val clampedSelected = selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * clampedSelected,
                animationSpec = if (reducedMotion) snap() else XCanSprings.defaultUi(visibilityThreshold = Dp.VisibilityThreshold),
                label = "navIndicatorOffset"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .heightIn(min = XCanTokens.NavBarHeight)
            ) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = index == selectedIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = XCanTokens.NavBarHeight)
                            .testTag(tab.testTag)
                            .background(if (isSelected) ChassisHigh else ChassisLow)
                            .pressBounce(interactionSource)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab
                            ) { onSelect(index) }
                    ) {
                        if (index < tabs.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(XCanTokens.BorderHairline)
                                    .fillMaxHeight()
                                    .align(Alignment.CenterEnd)
                                    .background(GridGray)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tab.indexCode,
                                style = TelemetryType.LabelSm,
                                color = if (isSelected) Vermilion else SubGridText
                            )
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (isSelected) PrimaryPeach else ChalkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tab.label.uppercase(),
                                style = TelemetryType.LabelMd,
                                color = if (isSelected) PrimaryPeach else SubGridText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (tabs.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .height(2.dp)
                        .align(Alignment.TopStart)
                        .background(Vermilion)
                )
            }
        }
    }
}

private val Dp.Companion.VisibilityThreshold: Dp
    get() = 0.5.dp
