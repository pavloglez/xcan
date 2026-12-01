package com.pavloglez.xcan.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanPhysics
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Retro-futuristic dot-matrix oscilloscope waveform display with calibration crosshairs
 * and optional 1:1 direct-manipulation scrub cursor + velocity momentum handoff.
 */
@Composable
fun OscilloscopeTrace(
    samples: List<Float>,
    modifier: Modifier = Modifier,
    height: Dp = 112.dp,
    minBound: Float? = null,
    maxBound: Float? = null,
    traceColor: Color = Vermilion,
    scrubFraction: Float? = null,
    onScrubChange: ((Float) -> Unit)? = null,
    topLeftOverlay: String? = null,
    bottomRightOverlay: String? = null,
    semanticsDescription: String? = null,
    testTag: String? = null
) {
    val haptics = rememberXCanHaptics()
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    val currentOnScrub by rememberUpdatedState(onScrubChange)
    val currentScrub by rememberUpdatedState(scrubFraction ?: 1f)
    val flingAnimatable = remember { Animatable(scrubFraction ?: 1f) }

    val interactiveModifier = if (onScrubChange != null && samples.isNotEmpty()) {
        Modifier.pointerInput(samples.size) {
            var flingJob: Job? = null
            var lastTickIdx = -1
            var lastTickMs = 0L

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                flingJob?.cancel()

                val padH = 8.dp.toPx()
                val plotW = (size.width - padH * 2f).coerceAtLeast(1f)
                val initialCursorX = padH + currentScrub.coerceIn(0f, 1f) * plotW
                val grabRadius = 24.dp.toPx()
                val grabOffset = if (abs(down.position.x - initialCursorX) <= grabRadius) {
                    down.position.x - initialCursorX
                } else {
                    0f
                }

                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                var isHorizontalScrub = false
                var totalDx = 0f
                var totalDy = 0f
                val slop = viewConfiguration.touchSlop
                var latestX = down.position.x

                fun dispatchAtX(pointerX: Float) {
                    val rawPx = pointerX - grabOffset - padH
                    val adjustedPx = when {
                        rawPx < 0f -> XCanPhysics.rubberBand(rawPx, plotW)
                        rawPx > plotW -> plotW + XCanPhysics.rubberBand(rawPx - plotW, plotW)
                        else -> rawPx
                    }
                    val nextFraction = (adjustedPx / plotW).coerceIn(0f, 1f)
                    val sampleIdx = ((samples.size - 1) * nextFraction).toInt().coerceIn(0, samples.lastIndex)
                    val now = System.currentTimeMillis()
                    if (sampleIdx != lastTickIdx && now - lastTickMs >= 28L) {
                        lastTickIdx = sampleIdx
                        lastTickMs = now
                        haptics.segmentTick()
                    }
                    currentOnScrub?.invoke(nextFraction)
                }

                var pointerId = down.id
                var released = false
                var cancelledVertical = false

                while (!released && !cancelledVertical) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: event.changes.firstOrNull()
                    if (change == null || !change.pressed) {
                        released = true
                        break
                    }
                    pointerId = change.id
                    latestX = change.position.x
                    velocityTracker.addPosition(change.uptimeMillis, change.position)

                    val delta = change.positionChange()
                    totalDx += delta.x
                    totalDy += delta.y

                    if (!isHorizontalScrub) {
                        if (abs(totalDy) > slop && abs(totalDy) > abs(totalDx)) {
                            cancelledVertical = true
                            break
                        }
                        if (abs(totalDx) > slop) {
                            isHorizontalScrub = true
                            haptics.tick()
                        }
                    }

                    if (isHorizontalScrub) {
                        change.consume()
                        dispatchAtX(latestX)
                    }
                }

                if (!cancelledVertical) {
                    if (!isHorizontalScrub) {
                        // Direct tap-to-seek on waveform
                        haptics.tick()
                        val tapFraction = ((latestX - padH) / plotW).coerceIn(0f, 1f)
                        currentOnScrub?.invoke(tapFraction)
                    } else if (!reducedMotion) {
                        val vx = velocityTracker.calculateVelocity().x
                        if (abs(vx) > 90f) {
                            val startFraction = currentScrub.coerceIn(0f, 1f)
                            val projectedPx = (startFraction * plotW) + XCanPhysics.projectMomentum(vx, decelerationRate = 0.985f)
                            val targetFraction = (projectedPx / plotW).coerceIn(0f, 1f)
                            val initialNormVelocity = vx / plotW
                            flingJob = scope.launch {
                                flingAnimatable.snapTo(startFraction)
                                flingAnimatable.animateTo(
                                    targetValue = targetFraction,
                                    animationSpec = XCanSprings.sheet(),
                                    initialVelocity = initialNormVelocity
                                ) {
                                    currentOnScrub?.invoke(value.coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    val desc = semanticsDescription ?: "Oscilloscope waveform, ${samples.size} samples"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .semantics {
                contentDescription = desc
                if (scrubFraction != null && samples.isNotEmpty()) {
                    val idx = ((samples.size - 1) * scrubFraction.coerceIn(0f, 1f)).toInt().coerceIn(0, samples.lastIndex)
                    stateDescription = "Sample ${idx + 1} of ${samples.size}, value ${samples[idx]}"
                }
            }
            .clip(RoundedCornerShape(XCanTokens.CornerMicro))
            .background(ChassisLowest)
            .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
            .then(interactiveModifier)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val padH = 8.dp.toPx()
            val padV = 12.dp.toPx()
            val plotW = (w - padH * 2f).coerceAtLeast(1f)
            val plotH = (h - padV * 2f).coerceAtLeast(1f)

            // 1. Calibration dot-matrix & hairline grid
            val cols = 8
            val rows = 4
            for (c in 0..cols) {
                val x = padH + (plotW * c / cols)
                drawLine(
                    color = GridGray.copy(alpha = 0.4f),
                    start = Offset(x, padV),
                    end = Offset(x, h - padV),
                    strokeWidth = 1f
                )
            }
            for (r in 0..rows) {
                val y = padV + (plotH * r / rows)
                drawLine(
                    color = GridGray.copy(alpha = 0.4f),
                    start = Offset(padH, y),
                    end = Offset(w - padH, y),
                    strokeWidth = 1f,
                    pathEffect = if (r == rows / 2) {
                        PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                    } else {
                        null
                    }
                )
            }

            if (samples.isEmpty()) return@Canvas

            val computedMin = minBound ?: (samples.minOrNull() ?: 0f)
            val computedMax = maxBound ?: (samples.maxOrNull() ?: 1f)
            val span = (computedMax - computedMin).let { if (it < 0.001f) 1f else it }

            fun xAt(index: Int): Float {
                return if (samples.size == 1) {
                    padH + plotW / 2f
                } else {
                    padH + (index.toFloat() / (samples.size - 1).toFloat()) * plotW
                }
            }

            fun yAt(value: Float): Float {
                val norm = ((value - computedMin) / span).coerceIn(0f, 1f)
                return (h - padV) - (norm * plotH)
            }

            // 2. Stepped / polyline phosphor trace
            val tracePath = Path()
            val fillPath = Path()
            samples.forEachIndexed { idx, v ->
                val px = xAt(idx)
                val py = yAt(v)
                if (idx == 0) {
                    tracePath.moveTo(px, py)
                    fillPath.moveTo(px, h - padV)
                    fillPath.lineTo(px, py)
                } else {
                    tracePath.lineTo(px, py)
                    fillPath.lineTo(px, py)
                }
                if (idx == samples.lastIndex) {
                    fillPath.lineTo(px, h - padV)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                color = traceColor.copy(alpha = 0.12f)
            )
            drawPath(
                path = tracePath,
                color = traceColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Square,
                    join = StrokeJoin.Miter
                )
            )

            // 3. Optional interactive scrub cursor
            if (scrubFraction != null && samples.isNotEmpty()) {
                val clampedScrub = scrubFraction.coerceIn(0f, 1f)
                val idx = ((samples.size - 1) * clampedScrub).toInt().coerceIn(0, samples.lastIndex)
                val cx = padH + clampedScrub * plotW
                val cy = yAt(samples[idx])
                drawLine(
                    color = Chalk,
                    start = Offset(cx, 0f),
                    end = Offset(cx, h),
                    strokeWidth = 1.5.dp.toPx()
                )
                drawCircle(
                    color = ChassisLowest,
                    radius = 5.5.dp.toPx(),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = traceColor,
                    radius = 3.5.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
        }

        if (!topLeftOverlay.isNullOrBlank()) {
            Text(
                text = topLeftOverlay.uppercase(),
                style = TelemetryType.LabelSm,
                color = SubGridText,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
        if (!bottomRightOverlay.isNullOrBlank()) {
            Text(
                text = bottomRightOverlay.uppercase(),
                style = TelemetryType.LabelSm,
                color = traceColor,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Calibrated circular wireframe dial (`[02] VEHICLE SPEED`) with knurled tick divisions
 * and critically-damped frame interpolation.
 */
@Composable
fun WireframeSpeedDial(
    value: Float?,
    maxValue: Float,
    unit: String,
    modifier: Modifier = Modifier,
    dialSize: Dp = 128.dp
) {
    val reducedMotion = rememberReducedMotion()
    val rawFraction = if (value != null && maxValue > 0f) (value / maxValue).coerceIn(0f, 1f) else 0f
    val fraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = if (reducedMotion) snap() else XCanSprings.gaugeSweep(),
        label = "wireframeDialSweep"
    )
    val displayValue = value?.toInt()?.toString() ?: "--"

    Box(
        modifier = modifier
            .size(dialSize)
            .semantics(mergeDescendants = true) {
                stateDescription = "$displayValue ${unit.uppercase()}"
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 4.dp.toPx()
            val radius = (size.minDimension / 2f) - strokePx * 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val startAngle = XCanTokens.DialStartRotation
            val sweepAngle = XCanTokens.DialSweepAngle

            val tickCount = 24
            for (i in 0..tickCount) {
                val t = i.toFloat() / tickCount.toFloat()
                val deg = startAngle + sweepAngle * t
                val rad = Math.toRadians(deg.toDouble())
                val isMajor = i % 4 == 0
                val innerR = radius - if (isMajor) 7.dp.toPx() else 4.dp.toPx()
                val outerR = radius
                val tickColor = when {
                    t <= fraction && t > 0.85f -> Vermilion
                    t <= fraction && t > 0.7f -> Amber
                    t <= fraction && value != null -> Chalk
                    else -> GridGray
                }
                drawLine(
                    color = tickColor,
                    start = Offset(
                        center.x + (innerR * cos(rad)).toFloat(),
                        center.y + (innerR * sin(rad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (outerR * cos(rad)).toFloat(),
                        center.y + (outerR * sin(rad)).toFloat()
                    ),
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx()
                )
            }

            val arcTopLeft = Offset(center.x - (radius - 10.dp.toPx()), center.y - (radius - 10.dp.toPx()))
            val arcSize = Size((radius - 10.dp.toPx()) * 2f, (radius - 10.dp.toPx()) * 2f)
            drawArc(
                color = GridGray.copy(alpha = 0.5f),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Butt)
            )
            if (value != null && fraction > 0f) {
                drawArc(
                    color = if (fraction > 0.85f) Vermilion else Chalk,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle * fraction,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Butt)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            GhostReadout(
                valueText = displayValue,
                ghostPattern = "888",
                valueStyle = TelemetryType.HeadlineXlMobile,
                valueColor = if (value != null) Chalk else SubGridText
            )
            Text(
                text = unit.uppercase(),
                style = TelemetryType.LabelSm,
                color = SubGridText
            )
        }
    }
}
