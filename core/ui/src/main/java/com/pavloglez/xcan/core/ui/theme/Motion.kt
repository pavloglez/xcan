package com.pavloglez.xcan.core.ui.theme

import androidx.compose.animation.core.CubicBezierEasing

object XCanEasing {
    /** Strong ease-out for UI interactions (Emil Kowalski curve) */
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    /** Strong ease-in-out for on-screen movement */
    val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)

    /** Tactile sheet / drawer curve */
    val EaseDrawer = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
}

object XCanDuration {
    const val KeyPress = 110
    const val PressFeedback = 140
    const val Fast = 180
    const val Standard = 220
}
