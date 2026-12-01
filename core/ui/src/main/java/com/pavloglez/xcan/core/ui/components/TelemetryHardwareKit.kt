package com.pavloglez.xcan.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.AmberRim
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChalkPlateDim
import com.pavloglez.xcan.core.ui.theme.ChalkSecondary
import com.pavloglez.xcan.core.ui.theme.ChassisContainer
import com.pavloglez.xcan.core.ui.theme.ChassisHigh
import com.pavloglez.xcan.core.ui.theme.ChassisLow
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.GhostSegment
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.GridGrayBright
import com.pavloglez.xcan.core.ui.theme.KeyLipDark
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.VermilionRim
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import kotlinx.coroutines.launch
import java.util.Locale

val LocalActiveCarName = compositionLocalOf<String?> { null }

/**
 * 45-degree MIL-SPEC chamfered corner shape from Telemetry Spec-01.
 */
class ChamferShape(
    private val cutSize: Dp = XCanTokens.ChamferCut,
    private val cutTopRight: Boolean = true,
    private val cutBottomLeft: Boolean = false
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val cut = with(density) { cutSize.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        val path = Path().apply {
            moveTo(0f, 0f)
            if (cutTopRight) {
                lineTo(size.width - cut, 0f)
                lineTo(size.width, cut)
            } else {
                lineTo(size.width, 0f)
            }
            lineTo(size.width, size.height)
            if (cutBottomLeft) {
                lineTo(cut, size.height)
                lineTo(0f, size.height - cut)
            } else {
                lineTo(0f, size.height)
            }
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Machined anodized graphite (or silkscreened Chalk) hardware chassis module.
 */
@Composable
fun ChassisPanel(
    modifier: Modifier = Modifier,
    inverted: Boolean = false,
    chamfered: Boolean = false,
    accentBorderColor: Color? = null,
    showCrosshairs: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(XCanTokens.SpaceMd),
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = if (inverted) Chalk else ChassisLow
    val borderColor = accentBorderColor ?: if (inverted) ChassisLowest else GridGray
    val shape: Shape = if (chamfered) ChamferShape() else RoundedCornerShape(XCanTokens.CornerSmall)
    val crossColor = if (inverted) ChassisLowest.copy(alpha = 0.35f) else SubGridText.copy(alpha = 0.45f)

    Surface(
        modifier = modifier,
        shape = shape,
        color = bgColor,
        contentColor = if (inverted) ChassisLowest else Chalk,
        border = BorderStroke(XCanTokens.BorderHairline, borderColor)
    ) {
        Box(
            modifier = Modifier
                .drawWithContent {
                    drawContent()
                    if (!inverted) {
                        drawLine(
                            color = Color.Black.copy(alpha = 0.65f),
                            start = Offset(0f, 1f),
                            end = Offset(size.width, 1f),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    if (showCrosshairs) {
                        val inset = 5.dp.toPx()
                        val arm = 3.dp.toPx()
                        val stroke = 1.dp.toPx()
                        val corners = listOf(
                            Offset(inset, inset),
                            Offset(size.width - inset, inset),
                            Offset(inset, size.height - inset),
                            Offset(size.width - inset, size.height - inset)
                        )
                        for (pt in corners) {
                            drawLine(crossColor, Offset(pt.x - arm, pt.y), Offset(pt.x + arm, pt.y), stroke)
                            drawLine(crossColor, Offset(pt.x, pt.y - arm), Offset(pt.x, pt.y + arm), stroke)
                        }
                    }
                }
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Hardware section title strip: `[01] ENGINE RPM` ... `REDLINE: 6,500`
 */
@Composable
fun ModuleHeader(
    title: String,
    modifier: Modifier = Modifier,
    indexTag: String? = null,
    trailingText: String? = null,
    trailingColor: Color = SubGridText,
    inverted: Boolean = false
) {
    val primaryText = if (inverted) ChassisLowest else Chalk
    val mutedText = if (inverted) ChassisHigh else SubGridText
    val tagColor = if (inverted) VermilionRim else Vermilion

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            if (indexTag != null) {
                Text(
                    text = indexTag.uppercase(),
                    style = TelemetryType.LabelMd,
                    color = tagColor
                )
            }
            Text(
                text = title.uppercase(),
                style = TelemetryType.LabelMd,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingText != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailingText.uppercase(),
                style = TelemetryType.LabelSm,
                color = if (trailingColor == SubGridText) mutedText else trailingColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Tabular LCD digital readout stacked above subtle `8888` ghost segments.
 */
@Composable
fun GhostReadout(
    valueText: String,
    modifier: Modifier = Modifier,
    unitText: String? = null,
    ghostPattern: String = "8888",
    valueStyle: TextStyle = TelemetryType.HeadlineXl,
    unitStyle: TextStyle = TelemetryType.LabelLg,
    valueColor: Color = Chalk,
    inverted: Boolean = false
) {
    val ghostColor = if (inverted) {
        ChassisLowest.copy(alpha = 0.08f)
    } else {
        GhostSegment
    }
    val unitColor = if (inverted) ChassisHigh else SubGridText

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(contentAlignment = Alignment.CenterEnd) {
            Text(
                text = ghostPattern,
                style = valueStyle,
                color = ghostColor,
                maxLines = 1,
                modifier = Modifier.semantics { contentDescription = "" }
            )
            Text(
                text = valueText,
                style = valueStyle,
                color = valueColor,
                maxLines = 1
            )
        }
        if (!unitText.isNullOrBlank()) {
            Text(
                text = unitText.uppercase(),
                style = unitStyle,
                color = unitColor,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}

/**
 * Discrete horizontal LED/LCD level meter with ghost backplate segments and safety zones.
 */
@Composable
fun SegmentedMeter(
    fraction: Float,
    modifier: Modifier = Modifier,
    segments: Int = 16,
    segmentHeight: Dp = 14.dp,
    warningStartFraction: Float = 0.68f,
    dangerStartFraction: Float = 0.85f,
    normalColor: Color = Chalk,
    warningColor: Color = Amber,
    dangerColor: Color = Vermilion,
    semanticsLabel: String? = null
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val litCount = (clamped * segments).toInt().let { count ->
        if (clamped > 0f && count == 0) 1 else count
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(segmentHeight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
                if (semanticsLabel != null) {
                    contentDescription = semanticsLabel
                }
            },
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (i in 0 until segments) {
            val segFraction = (i + 1).toFloat() / segments.toFloat()
            val zoneColor = when {
                segFraction > dangerStartFraction -> dangerColor
                segFraction > warningStartFraction -> warningColor
                else -> normalColor
            }
            val isLit = i < litCount
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(1.dp))
                    .background(
                        if (isLit) zoneColor else zoneColor.copy(alpha = XCanTokens.GhostSegmentAlpha)
                    )
            )
        }
    }
}

/**
 * Vertical discrete LED ladder meter for Engine Load / Throttle bars.
 */
@Composable
fun VerticalSegmentedLadder(
    fraction: Float,
    modifier: Modifier = Modifier,
    segments: Int = 9,
    width: Dp = 20.dp,
    height: Dp = 76.dp,
    semanticsLabel: String? = null
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val litCount = (clamped * segments).toInt().let { count ->
        if (clamped > 0f && count == 0) 1 else count
    }

    Column(
        modifier = modifier
            .width(width)
            .height(height)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
                if (semanticsLabel != null) {
                    contentDescription = semanticsLabel
                }
            },
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (row in (segments - 1) downTo 0) {
            val segFraction = (row + 1).toFloat() / segments.toFloat()
            val zoneColor = when {
                segFraction > 0.85f -> Vermilion
                segFraction > 0.65f -> Amber
                else -> Chalk
            }
            val isLit = row < litCount
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(1.dp))
                    .background(
                        if (isLit) zoneColor else zoneColor.copy(alpha = XCanTokens.GhostSegmentAlpha)
                    )
            )
        }
    }
}

enum class TactileKeyVariant {
    CHARCOAL,
    CHALK,
    VERMILION,
    AMBER
}

/**
 * Teenage Engineering (OP-1 / K.O. II) style mechanical pushbutton with hard stepped 3D lip
 * and velocity-continuous spring depression.
 */
@Composable
fun TactileKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    indexTag: String? = null,
    subLabel: String? = null,
    icon: ImageVector? = null,
    contentDescription: String? = null,
    variant: TactileKeyVariant = TactileKeyVariant.CHARCOAL,
    isActive: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
    testTag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()
    val haptics = rememberXCanHaptics()
    val density = LocalDensity.current

    var wasPressed by remember { mutableStateOf(false) }
    SideEffect {
        if (isPressed && !wasPressed && enabled) {
            haptics.tick()
        }
        wasPressed = isPressed
    }

    val depressPx = with(density) { XCanTokens.KeyDepressOffset.toPx() }
    val translationY by animateFloatAsState(
        targetValue = if ((isPressed || isActive) && !reducedMotion) depressPx else 0f,
        animationSpec = if (reducedMotion) snap() else XCanSprings.keyPress(),
        label = "keyDepress"
    )

    val (faceColor, textColor, borderColor, lipColor) = resolveKeyPalette(variant, isActive)
    val alpha = if (enabled) 1f else XCanTokens.ButtonDisabledAlpha
    val shape = RoundedCornerShape(XCanTokens.CornerSmall)

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer { this.alpha = alpha }
            .padding(bottom = XCanTokens.KeyLipHeight),
        propagateMinConstraints = true
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { this.translationY = with(density) { XCanTokens.KeyLipHeight.toPx() } }
                .clip(shape)
                .background(lipColor)
        )

        val faceMod = Modifier
            .let { if (testTag != null) it.testTag(testTag) else it }
            .let {
                if (contentDescription != null) {
                    it.semantics { this.contentDescription = contentDescription }
                } else {
                    it
                }
            }
            .graphicsLayer { this.translationY = translationY }
            .clip(shape)
            .background(faceColor)
            .border(XCanTokens.BorderHairline, borderColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 7.dp else 10.dp
            )

        KeyFaceContent(
            label = label,
            indexTag = indexTag,
            subLabel = subLabel,
            icon = icon,
            variant = variant,
            isActive = isActive,
            compact = compact,
            textColor = textColor,
            modifier = faceMod
        )
    }
}

/**
 * Deliberate press-and-hold mechanical hazard button (`1.2s` linear wipe, fast spring snap-back on release).
 */
@Composable
fun TactileHoldKey(
    label: String,
    onHoldComplete: () -> Unit,
    modifier: Modifier = Modifier,
    holdLabel: String = "HOLD TO CONFIRM",
    indexTag: String? = null,
    subLabel: String? = null,
    icon: ImageVector? = null,
    variant: TactileKeyVariant = TactileKeyVariant.VERMILION,
    holdDurationMs: Long = 1200L,
    enabled: Boolean = true,
    compact: Boolean = false,
    testTag: String? = null
) {
    val reducedMotion = rememberReducedMotion()
    val haptics = rememberXCanHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var isHolding by remember { mutableStateOf(false) }
    val holdProgress = remember { Animatable(0f) }

    val depressPx = with(density) { XCanTokens.KeyDepressOffset.toPx() }
    val translationY by animateFloatAsState(
        targetValue = if (isHolding && !reducedMotion) depressPx else 0f,
        animationSpec = if (reducedMotion) snap() else XCanSprings.keyPress(),
        label = "holdKeyDepress"
    )

    val (faceColor, textColor, borderColor, lipColor) = resolveKeyPalette(variant, isActive = false)
    val alpha = if (enabled) 1f else XCanTokens.ButtonDisabledAlpha
    val shape = RoundedCornerShape(XCanTokens.CornerSmall)
    val fillOverlayColor = if (variant == TactileKeyVariant.VERMILION) {
        Chalk.copy(alpha = 0.28f)
    } else {
        Vermilion.copy(alpha = 0.35f)
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer { this.alpha = alpha }
            .padding(bottom = XCanTokens.KeyLipHeight),
        propagateMinConstraints = true
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { this.translationY = with(density) { XCanTokens.KeyLipHeight.toPx() } }
                .clip(shape)
                .background(lipColor)
        )

        val faceMod = Modifier
            .let { if (testTag != null) it.testTag(testTag) else it }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!enabled) disabled()
                onClick(label = label) {
                    if (enabled) {
                        haptics.confirm()
                        onHoldComplete()
                        true
                    } else {
                        false
                    }
                }
            }
            .graphicsLayer { this.translationY = translationY }
            .clip(shape)
            .background(faceColor)
            .drawWithContent {
                drawContent()
                val progress = holdProgress.value
                if (progress > 0f) {
                    clipRect(right = size.width * progress) {
                        drawRect(color = fillOverlayColor)
                    }
                }
            }
            .border(XCanTokens.BorderHairline, borderColor, shape)
            .pointerInput(enabled, holdDurationMs) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isHolding = true
                    haptics.tick()
                    var completed = false
                    val holdJob = scope.launch {
                        holdProgress.snapTo(0f)
                        holdProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = holdDurationMs.toInt(),
                                easing = LinearEasing
                            )
                        )
                        completed = true
                        isHolding = false
                        haptics.confirm()
                        holdProgress.snapTo(0f)
                        onHoldComplete()
                    }
                    waitForUpOrCancellation()
                    if (!completed) {
                        holdJob.cancel()
                        isHolding = false
                        scope.launch {
                            holdProgress.animateTo(
                                targetValue = 0f,
                                animationSpec = XCanSprings.defaultUi()
                            )
                        }
                    }
                }
            }
            .padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 7.dp else 10.dp
            )

        KeyFaceContent(
            label = if (isHolding) holdLabel else label,
            indexTag = indexTag,
            subLabel = subLabel,
            icon = icon,
            variant = variant,
            isActive = false,
            compact = compact,
            textColor = textColor,
            modifier = faceMod
        )
    }
}

@Composable
private fun KeyFaceContent(
    label: String,
    indexTag: String?,
    subLabel: String?,
    icon: ImageVector?,
    variant: TactileKeyVariant,
    isActive: Boolean,
    compact: Boolean,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (indexTag != null) {
            Text(
                text = indexTag.uppercase(),
                style = TelemetryType.LabelSm,
                color = if (variant == TactileKeyVariant.CHARCOAL && !isActive) SubGridText else textColor.copy(alpha = 0.75f),
                maxLines = 1
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                )
            }
            Text(
                text = label,
                style = if (compact) TelemetryType.LabelMd else TelemetryType.LabelLg,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (subLabel != null) {
            Text(
                text = subLabel.uppercase(),
                style = TelemetryType.LabelSm,
                color = textColor.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun resolveKeyPalette(
    variant: TactileKeyVariant,
    isActive: Boolean
): Quad<Color, Color, Color, Color> = when {
    variant == TactileKeyVariant.VERMILION -> Quad(Vermilion, ChassisLowest, VermilionRim, VermilionRim)
    variant == TactileKeyVariant.AMBER -> Quad(Amber, ChassisLowest, AmberRim, AmberRim)
    variant == TactileKeyVariant.CHALK || isActive -> Quad(
        if (isActive && variant == TactileKeyVariant.CHARCOAL) ChassisHigh else Chalk,
        if (isActive && variant == TactileKeyVariant.CHARCOAL) Vermilion else ChassisLowest,
        if (isActive && variant == TactileKeyVariant.CHARCOAL) Vermilion else ChalkPlateDim,
        KeyLipDark
    )
    else -> Quad(ChassisContainer, Chalk, GridGrayBright, KeyLipDark)
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/**
 * Rectangular boxed industrial status badge (`[ ACTIVE ]`, `[ P0300 : MISFIRE ]`).
 */
@Composable
fun StatusPill(
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    dotColor: Color? = null,
    pulsing: Boolean = false,
    accentColor: Color = GridGrayBright,
    containerColor: Color = ChassisLowest,
    textColor: Color = Chalk
) {
    val reducedMotion = rememberReducedMotion()
    val pulseAlpha = if (pulsing && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "statusPulse")
        val anim by infinite.animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(XCanTokens.BeaconPulseDuration),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dotAlpha"
        )
        anim
    } else {
        1f
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(XCanTokens.CornerMicro))
            .background(containerColor)
            .border(XCanTokens.BorderHairline, accentColor, RoundedCornerShape(XCanTokens.CornerMicro))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .graphicsLayer { alpha = pulseAlpha }
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Text(
            text = label,
            style = TelemetryType.LabelMd,
            color = textColor,
            maxLines = 1
        )
        if (value != null) {
            Text(
                text = value,
                style = TelemetryType.LabelMd,
                color = ChalkSecondary,
                maxLines = 1
            )
        }
    }
}

/**
 * Persistent OBD-II / CAN link status strip used at the bottom of telemetry & diagnostic screens.
 */
@Composable
fun LinkFooterStrip(
    isConnected: Boolean,
    modifier: Modifier = Modifier,
    protocolLabel: String? = null,
    supplyVoltage: Float? = null,
    latencyMs: Long? = null,
    trailingTag: String? = null
) {
    val dotColor = if (isConnected) RacingGreen else SubGridText
    val linkTitle = if (isConnected) {
        val proto = protocolLabel?.takeIf { it.isNotBlank() } ?: "CAN 500K"
        val volt = supplyVoltage?.let { String.format(Locale.US, " · %.1fV", it) }.orEmpty()
        "[OBD-II LIVE LINK: $proto$volt]"
    } else {
        "[OBD-II LINK: STANDBY / OFFLINE]"
    }
    val rightText = trailingTag ?: latencyMs?.let { "LATENCY: ${it}MS" } ?: if (isConnected) "[SYNCED]" else "[NO ADAPTER]"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(XCanTokens.CornerSmall))
            .background(ChassisLowest)
            .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerSmall))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = linkTitle.uppercase(),
                style = TelemetryType.LabelMd,
                color = if (isConnected) Chalk else SubGridText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = rightText.uppercase(),
            style = TelemetryType.LabelSm,
            color = if (isConnected) Vermilion else SubGridText,
            maxLines = 1
        )
    }
}
