package com.pavloglez.xcan.core.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Centralized design tokens for Telemetry Spec-01 (Retro Futuristic OBD2 Scanner).
 */
object XCanTokens {
    // --- Industrial Corner Radii ---
    val CornerMicro = 2.dp
    val CornerSmall = 4.dp
    val CornerMedium = 6.dp
    val CornerLarge = 8.dp
    val CornerPill = 999.dp

    // --- Chassis Borders & Mechanical Relief ---
    val BorderHairline = 1.dp
    val KeyLipHeight = 3.dp
    val KeyDepressOffset = 2.dp
    val ChamferCut = 8.dp

    // --- 4dp/8dp Micro-Grid Spacing ---
    val SpaceXs = 4.dp
    val SpaceSm = 8.dp
    val SpaceMd = 12.dp
    val SpaceLg = 16.dp
    val SpaceXl = 24.dp
    val GridGutter = 8.dp
    val ScreenMargin = 12.dp

    // --- Navigation Chrome ---
    val TopBarMetaHeight = 28.dp
    val TopBarMainHeight = 46.dp
    val NavBarHeight = 62.dp
    val NavLabelFontSize = 10.sp

    // --- Animation durations (ms, < 300ms per Emil Kowalski framework) ---
    const val DurationKeyPress = 110
    const val DurationFast = 180
    const val DurationStandard = 220
    const val StaggerDelay = 35
    const val StaggerOffsetPx = 16f
    const val BeaconPulseDuration = 700

    // --- Press feedback ---
    const val BouncePressedScale = 0.98f
    const val BouncePressedAlpha = 0.9f
    const val NavEnterScale = 0.97f

    // --- Gauge & Meter Geometry ---
    const val DialSweepAngle = 240f
    const val DialStartRotation = 150f
    const val GhostSegmentAlpha = 0.14f

    // --- Buttons & Dividers ---
    val ButtonHorizontalPadding = 16.dp
    val ButtonVerticalPadding = 10.dp
    const val ButtonDisabledAlpha = 0.4f
    const val DividerAlpha = 1f
    val DividerThickness = 1.dp
    val SubtitleFontSize = 11.sp
    const val GradientEndAlpha = 0.95f
}
