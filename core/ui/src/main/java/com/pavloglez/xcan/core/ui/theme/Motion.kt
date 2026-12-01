package com.pavloglez.xcan.core.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.PI
import kotlin.math.abs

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

/**
 * Translates Apple Fluid Interfaces (dampingRatio, responseSec) parameters into a Compose [SpringSpec].
 * Stiffness k = (2 * pi / responseSec)^2 assuming unit mass.
 */
fun <T> appleSpring(
    dampingRatio: Float,
    responseSec: Float,
    visibilityThreshold: T? = null
): SpringSpec<T> {
    val safeResponse = responseSec.coerceAtLeast(0.05f)
    val omega = (2.0 * PI) / safeResponse.toDouble()
    val stiffness = (omega * omega).toFloat()
    return spring(
        dampingRatio = dampingRatio,
        stiffness = stiffness,
        visibilityThreshold = visibilityThreshold
    )
}

object XCanSprings {
    /** Snappy critically-damped mechanical key press / release (damping = 1.0, response = 0.16s). */
    fun <T> keyPress(visibilityThreshold: T? = null): SpringSpec<T> =
        appleSpring(dampingRatio = 1.0f, responseSec = 0.16f, visibilityThreshold = visibilityThreshold)

    /** Default critically-damped UI transition (damping = 1.0, response = 0.32s). */
    fun <T> defaultUi(visibilityThreshold: T? = null): SpringSpec<T> =
        appleSpring(dampingRatio = 1.0f, responseSec = 0.32f, visibilityThreshold = visibilityThreshold)

    /** Momentum-carrying sheet / scrub settle (damping = 0.82, response = 0.30s). */
    fun <T> sheet(visibilityThreshold: T? = null): SpringSpec<T> =
        appleSpring(dampingRatio = 0.82f, responseSec = 0.30f, visibilityThreshold = visibilityThreshold)

    /** Apple quadrant rotation spec (damping = 0.80, response = 0.40s). */
    fun <T> dialRotation(visibilityThreshold: T? = null): SpringSpec<T> =
        appleSpring(dampingRatio = 0.80f, responseSec = 0.40f, visibilityThreshold = visibilityThreshold)

    /** Critically-damped gauge needle/arc interpolation between 4-15Hz OBD frames. */
    fun <T> gaugeSweep(visibilityThreshold: T? = null): SpringSpec<T> =
        appleSpring(dampingRatio = 1.0f, responseSec = 0.24f, visibilityThreshold = visibilityThreshold)
}

object XCanPhysics {
    /**
     * Apple Fluid Interfaces exponential momentum projection:
     * projectedOffset = (v / 1000) * d / (1 - d)
     */
    fun projectMomentum(
        initialVelocityPxPerSec: Float,
        decelerationRate: Float = 0.99f
    ): Float {
        val d = decelerationRate.coerceIn(0.80f, 0.9995f)
        return (initialVelocityPxPerSec / 1000f) * d / (1f - d)
    }

    /**
     * Progressive edge resistance past [0, dimension] boundaries.
     */
    fun rubberBand(
        overshoot: Float,
        dimension: Float,
        constant: Float = 0.55f
    ): Float {
        if (dimension <= 0f) return 0f
        return (overshoot * dimension * constant) / (dimension + constant * abs(overshoot))
    }
}
